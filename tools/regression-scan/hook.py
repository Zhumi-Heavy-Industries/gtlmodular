#!/usr/bin/env python3
"""PostToolUse hook: 编辑 gtlmodular 源码后自动运行历史缺陷回归扫描。"""
from __future__ import annotations

import json
import os
import subprocess
import sys
from datetime import datetime
from pathlib import Path

SCANNER = Path(os.environ.get(
    "GTL_SCAN_SCRIPT",
    "D:/gtlmodular-worktrees/regression-engine/tools/regression-scan/scanner.py",
))
HOME = Path(os.environ.get(
    "GTL_SCAN_HOME",
    "D:/gtlmodular-regression-data",
))
LOG = HOME / "hook.log"

OK = {"continue": True}


def log(msg: str) -> None:
    try:
        LOG.parent.mkdir(parents=True, exist_ok=True)
        with LOG.open("a", encoding="utf-8") as fh:
            fh.write(f"{datetime.now().isoformat(timespec='seconds')} {msg}\n")
    except OSError:
        pass


def reply(context: str | None = None) -> int:
    out = dict(OK)
    if context:
        out["hookSpecificOutput"] = {
            "hookEventName": "PostToolUse",
            "additionalContext": context,
        }
    print(json.dumps(out, ensure_ascii=False))
    return 0


def find_repo_root(path: Path) -> Path | None:
    cur = path if path.is_dir() else path.parent
    for _ in range(12):
        if (cur / ".git").exists():
            return cur
        if cur.parent == cur:
            break
        cur = cur.parent
    return None


def relevant_rel(root: Path, path: Path) -> str | None:
    try:
        rel = path.resolve().relative_to(root.resolve()).as_posix()
    except ValueError:
        return None
    if rel.startswith("src/") or rel in {"build.gradle", "settings.gradle", "gradle.properties"}:
        return rel
    return None


def extract_paths(payload: dict) -> list[Path]:
    ti = payload.get("tool_input") or {}
    candidates = []
    for key in ("file_path", "filePath", "path", "notebook_path"):
        if ti.get(key):
            candidates.append(ti[key])
    value = ti.get("file_paths") or ti.get("paths")
    if isinstance(value, list):
        candidates.extend(str(x) for x in value if x)
    out = []
    for item in candidates:
        try:
            out.append(Path(item).expanduser().resolve())
        except (OSError, TypeError):
            continue
    return out


def main() -> int:
    try:
        payload = json.loads(sys.stdin.read() or "{}")
    except json.JSONDecodeError:
        return reply()
    if payload.get("hook_event_name") != "PostToolUse":
        return reply()

    paths = extract_paths(payload)
    if not paths:
        return reply()

    checked: set[Path] = set()
    for path in paths:
        repo = find_repo_root(path)
        if repo is None or repo in checked:
            continue
        if relevant_rel(repo, path) is None:
            continue
        checked.add(repo)

    if not checked:
        return reply()
    if not SCANNER.exists():
        log(f"SKIP scanner missing: {SCANNER}")
        return reply("回归扫描器不存在，本次未扫描：" + str(SCANNER))

    contexts = []
    for repo in sorted(checked):
        cmd = [
            sys.executable, str(SCANNER),
            "--root", str(repo),
            "--baseline", str(HOME / "baseline.json"),
            "--report-dir", str(HOME / "reports"),
            "--hook",
        ]
        try:
            proc = subprocess.run(cmd, capture_output=True, text=True, encoding="utf-8", timeout=55)
        except subprocess.TimeoutExpired:
            log(f"TIMEOUT {repo}")
            contexts.append(f"[{repo.name}] 回归扫描超时，请手动运行扫描器。")
            continue
        try:
            result = json.loads(proc.stdout)
        except json.JSONDecodeError:
            log(f"BAD_OUTPUT {repo}: {proc.stdout[:300]!r} / {proc.stderr[:300]!r}")
            contexts.append(f"[{repo.name}] 回归扫描输出异常，请手动运行扫描器。")
            continue
        log(f"SCAN {repo} status={result.get('status')} new={result.get('new')} "
            f"blocker={result.get('blocker')} warn={result.get('warn')}")
        if result.get("status") == "findings":
            top = result.get("findings") or []
            lines = [
                f"[{repo.name}] 编辑后回归扫描发现 {result.get('new')} 条新增问题"
                f"（blocker {result.get('blocker')} / warn {result.get('warn')}）："
            ]
            for f in top[:8]:
                lines.append(f"- {f['severity']} {f['rule_id']} {f['file']}:{f['line']} {f['message']}")
            lines.append(f"报告：{result.get('report')}")
            if result.get("blocker"):
                lines.append("必须先修复 blocker，再继续交付。")
            contexts.append("\n".join(lines))

    return reply("\n\n".join(contexts) if contexts else None)


if __name__ == "__main__":
    sys.exit(main())
