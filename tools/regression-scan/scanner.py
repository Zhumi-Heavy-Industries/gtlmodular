#!/usr/bin/env python3
"""gtlmodular 历史缺陷回归扫描器。

设计对标教材图 4-7：
  输入采集(source/json/gradle) -> 规则解析(rules.json) -> 检测框架(通用 check + custom)
  -> 分析引擎(severity + baseline diff) -> 报告沉淀(latest.json/md + 历史快照)
"""
from __future__ import annotations

import argparse
import fnmatch
import hashlib
import json
import os
import re
import shutil
import sys
import tempfile
from dataclasses import asdict, dataclass
from datetime import datetime
from pathlib import Path
from typing import Callable, Iterable

ALLOWED_SUFFIXES = {".java", ".json", ".gradle", ".js", ".mcmeta", ".toml"}
EXCLUDED_DIRS = {
    ".git", ".gradle", "build", "out", "dist", "libs", "deps-src",
    "run", "run-test", "run-test-nac", "runServer", "node_modules",
    ".idea", ".vscode", "_selftest",
}
SEVERITY_ORDER = {"blocker": 0, "warn": 1, "info": 2}


@dataclass
class FileData:
    path: str                 # 相对 root 的 posix 路径
    text: str                 # 用于匹配的文本（Java 已去注释）
    raw: str                  # 原始文本

    @property
    def lines(self) -> list[str]:
        return self.text.splitlines()


@dataclass
class Finding:
    rule_id: str
    severity: str
    title: str
    file: str
    line: int
    message: str
    evidence: str
    fix: str
    fingerprint: str


def strip_java_comments(src: str) -> str:
    """去掉 Java 注释但保留行号与字符串内容，避免注释里的历史案例造成误报。"""
    out: list[str] = []
    i, n = 0, len(src)
    state = "code"
    quote = ""
    while i < n:
        c = src[i]
        nxt = src[i + 1] if i + 1 < n else ""
        if state == "code":
            if c == "/" and nxt == "/":
                state = "line"
                out.extend([" ", " "])
                i += 2
                continue
            if c == "/" and nxt == "*":
                state = "block"
                out.extend([" ", " "])
                i += 2
                continue
            if c in ('"', "'"):
                state = "string"
                quote = c
                out.append(c)
                i += 1
                continue
            out.append(c)
            i += 1
            continue
        if state == "line":
            if c == "\n":
                out.append("\n")
                state = "code"
            else:
                out.append(" ")
            i += 1
            continue
        if state == "block":
            if c == "*" and nxt == "/":
                out.extend([" ", " "])
                i += 2
                state = "code"
                continue
            out.append("\n" if c == "\n" else " ")
            i += 1
            continue
        # string / char literal
        out.append(c)
        if c == "\\" and i + 1 < n:
            out.append(src[i + 1])
            i += 2
            continue
        if c == quote:
            state = "code"
            quote = ""
        i += 1
    return "".join(out)


def load_files(root: Path) -> dict[str, FileData]:
    files: dict[str, FileData] = {}
    for p in root.rglob("*"):
        if not p.is_file() or p.suffix.lower() not in ALLOWED_SUFFIXES:
            continue
        parts = set(p.relative_to(root).parts[:-1])
        if parts & EXCLUDED_DIRS:
            continue
        rel = p.relative_to(root).as_posix()
        try:
            raw = p.read_text(encoding="utf-8", errors="replace")
        except OSError:
            continue
        text = strip_java_comments(raw) if p.suffix.lower() == ".java" else raw
        files[rel] = FileData(path=rel, text=text, raw=raw)
    return files


def glob_to_regex(pattern: str) -> re.Pattern[str]:
    out, i = [], 0
    while i < len(pattern):
        if pattern.startswith("**/", i):
            out.append("(?:.*/)?")
            i += 3
        elif pattern.startswith("**", i):
            out.append(".*")
            i += 2
        elif pattern[i] == "*":
            out.append("[^/]*")
            i += 1
        elif pattern[i] == "?":
            out.append("[^/]")
            i += 1
        else:
            out.append(re.escape(pattern[i]))
            i += 1
    return re.compile("^" + "".join(out) + "$")


def scoped_files(rule: dict, files: dict[str, FileData]) -> list[FileData]:
    scope = rule.get("scope") or {}
    exact = scope.get("files")
    if exact:
        return [files[p] for p in exact if p in files]
    patterns = scope.get("globs")
    if patterns:
        regexes = [glob_to_regex(p) for p in patterns]
        return [f for f in files.values() if any(r.match(f.path) for r in regexes)]
    return list(files.values())


def line_of(text: str, pos: int) -> int:
    return text.count("\n", 0, pos) + 1


def matches(text: str, pattern: str) -> list[re.Match[str]]:
    return list(re.finditer(pattern, text, re.MULTILINE))


def make_finding(rule: dict, file: str, line: int, message: str, severity: str | None = None) -> Finding:
    sev = severity or rule.get("severity", "warn")
    fingerprint_src = f"{rule['id']}|{file}|{line}|{message}"
    return Finding(
        rule_id=rule["id"],
        severity=sev,
        title=rule["title"],
        file=file,
        line=line,
        message=message,
        evidence=rule.get("evidence", ""),
        fix=rule.get("fix", ""),
        fingerprint=hashlib.sha1(fingerprint_src.encode("utf-8")).hexdigest()[:16],
    )


def custom_mixin_purity(rule: dict, files: dict[str, FileData], add: Callable[..., None]) -> None:
    cfg_path = "src/main/resources/gtlmodular.mixins.json"
    cfg = files.get(cfg_path)
    if cfg is None:
        add(rule, cfg_path, 1, "缺少 gtlmodular.mixins.json，无法核对 mixin 登记")
        return
    try:
        data = json.loads(cfg.raw)
    except json.JSONDecodeError as exc:
        add(rule, cfg_path, 1, f"mixin 配置不是合法 JSON：{exc}")
        return
    declared: set[str] = set()
    for key in ("mixins", "client", "server"):
        for entry in data.get(key) or []:
            if isinstance(entry, str):
                declared.add(entry.rsplit(".", 1)[-1])
    plugin = data.get("plugin")
    if isinstance(plugin, str):
        declared.add(plugin.rsplit(".", 1)[-1])
    for f in files.values():
        if not f.path.startswith("src/main/java/com/gtlmodular/mixin/") or not f.path.endswith(".java"):
            continue
        if f.path.endswith("package-info.java"):
            continue
        simple = Path(f.path).stem
        if simple not in declared and "@Mixin" not in f.text:
            add(rule, f.path, 1, f"{simple} 既不是 @Mixin 类，也未作为 plugin 登记（普通类会触发 IllegalClassLoadError）")
        elif simple not in declared:
            if any(mark in f.raw for mark in ("当前状态：未登记", "临时安全诊断", "临时绕过")):
                continue
            add(rule, f.path, 1, f"@Mixin 类 {simple} 未登记到 mixin 配置，实际不会生效", "warn")


def custom_recipe_dual_source(rule: dict, files: dict[str, FileData], add: Callable[..., None]) -> None:
    prefix = "src/main/resources/data/gtlmodular/recipes/"
    json_ids: dict[str, tuple[str, int]] = {}
    for f in files.values():
        if not f.path.startswith(prefix) or not f.path.endswith(".json"):
            continue
        rel = f.path[len(prefix):-5]
        candidates = {rel}
        if "/" not in rel:
            candidates.add(rel)
        for key in candidates:
            json_ids.setdefault(key, (f.path, 1))
    java_pattern = re.compile(r'\.(?:recipeBuilder|installSimple)\(\s*"([^"]+)"')
    for f in files.values():
        if not f.path.endswith(".java"):
            continue
        for m in java_pattern.finditer(f.text):
            literal = m.group(1)
            short = literal.rsplit(":", 1)[-1]
            hit = json_ids.get(literal) or json_ids.get(short)
            if hit:
                add(rule, f.path, line_of(f.text, m.start()),
                    f"recipe id '{literal}' 同时出现在 Java 注册与数据包 JSON（{hit[0]}）")


def custom_srg_field_fallback(rule: dict, files: dict[str, FileData], add: Callable[..., None]) -> None:
    direct = re.compile(r'RecipeManager\.class\.getDeclaredField\(\s*"((?:f_44007_|recipes))"\s*\)')
    variable = re.compile(r'RecipeManager\.class\.getDeclaredField\(\s*([A-Za-z_$][\w.$]*)\s*\)')
    for f in files.values():
        if not f.path.endswith(".java"):
            continue
        for m in direct.finditer(f.text):
            add(rule, f.path, line_of(f.text, m.start()),
                f"RecipeManager.getDeclaredField(\"{m.group(1)}\") 只有单一映射名，生产/开发环境会二选一失败")
        if variable.search(f.text):
            has_both = "f_44007_" in f.text and '"recipes"' in f.text
            if not has_both and "BY_TYPE_FIELD_NAMES" not in f.text:
                add(rule, f.path, 1, "反射取 RecipeManager.byType 但未声明 f_44007_ / recipes 双名回退")


def custom_tick_outputs_merge(rule: dict, files: dict[str, FileData], add: Callable[..., None]) -> None:
    merger = files.get("src/main/java/com/gtlmodular/common/machine/engine/RecipeMerger.java")
    if merger is not None and re.search(r"merged\.tickOutputs\.clear\s*\(\s*\)", merger.text):
        if not re.search(r"mergeContents\s*\(\s*merged\.tickOutputs", merger.text):
            add(rule, merger.path, line_of(merger.text, merger.text.index("clear")),
                "tickOutputs 被 clear() 但没有 mergeContents 回填，合并配方会丢每 tick 产物")
    jade = files.get("src/main/java/com/gtlmodular/common/machine/nanochip/NanochipRecipeOutputs.java")
    if jade is not None and "getOutputContents" in jade.text:
        if "getTickOutputContents" not in jade.text:
            add(rule, jade.path, 1, "产物收集器只读 outputs，未读 getTickOutputContents，Jade 会少显示产物")


def custom_ledger_cold_start(rule: dict, files: dict[str, FileData], add: Callable[..., None]) -> None:
    f = files.get("src/main/java/com/gtlmodular/common/machine/engine/BatchLedger.java")
    if f is None:
        return
    m = re.search(r"canSkip\s*\([^)]*\)\s*\{([\s\S]*?)\n\s*\}", f.text)
    if not m:
        add(rule, f.path, 1, "找不到 BatchLedger.canSkip 方法体，规则需更新")
        return
    body = m.group(1)
    null_idx = body.find("getActiveRecipeHandle")
    if null_idx >= 0 and "return false" not in body[null_idx:null_idx + 400]:
        add(rule, f.path, line_of(f.text, m.start(1) + null_idx),
            "getActiveRecipeHandle 为 null 时没有立即 return false，冷启动会被误判为 0 份跳过")


def custom_jade_output_parse(rule: dict, files: dict[str, FileData], add: Callable[..., None]) -> None:
    risky = re.compile(r'\.split\(\s*":"\s*\)')
    for f in files.values():
        if not f.path.endswith(".java"):
            continue
        if not any(key in f.text for key in ("OutputView", "encodedOutputs", "encodedOutput", "item:")):
            continue
        for m in risky.finditer(f.text):
            add(rule, f.path, line_of(f.text, m.start()),
                "产物 id 编码使用无限制 split(\":\")，namespace:path 会被拆坏；应使用 split(\":\", 2)")


def custom_unguarded_min_value(rule: dict, files: dict[str, FileData], add: Callable[..., None]) -> None:
    # 必须遵守 rules.json 的 scope；否则 engine/** 规则会扫到 nanochip/ae 等目录产生误报。
    for f in scoped_files(rule, files):
        if not f.path.endswith(".java") or "Long.MIN_VALUE" not in f.text:
            continue
        guards = len(re.findall(r"==\s*Long\.MIN_VALUE|Long\.MIN_VALUE\s*==", f.text))
        if guards > 0:
            # 已有显式哨兵判据；首打溢出路径已被保护
            continue
        for m in re.finditer(r"now\s*-\s*[A-Za-z_$][\w$]*", f.text):
            add(rule, f.path, line_of(f.text, m.start()),
                "时间差使用 Long.MIN_VALUE 哨兵但未先判等，首打会因溢出被跳过")


CUSTOM_CHECKS: dict[str, Callable[[dict, dict[str, FileData], Callable[..., None]], None]] = {
    "mixin_purity": custom_mixin_purity,
    "recipe_dual_source": custom_recipe_dual_source,
    "srg_field_fallback": custom_srg_field_fallback,
    "tick_outputs_merge": custom_tick_outputs_merge,
    "ledger_cold_start": custom_ledger_cold_start,
    "jade_output_parse": custom_jade_output_parse,
    "unguarded_min_value": custom_unguarded_min_value,
}


def evaluate_rule(rule: dict, files: dict[str, FileData]) -> list[Finding]:
    findings: list[Finding] = []
    add = lambda r, file, line, msg, sev=None: findings.append(make_finding(r, file, line, msg, sev))
    check = rule.get("check") or {}
    ctype = check.get("type")

    if ctype == "custom":
        fn = CUSTOM_CHECKS.get(check.get("name", ""))
        if fn is None:
            add(rule, "<rules.json>", 1, f"未知 custom check：{check.get('name')}")
        else:
            fn(rule, files, add)
        return findings

    targets = scoped_files(rule, files)
    when = check.get("when")
    patterns = check.get("patterns") or []

    if ctype == "required":
        for f in targets:
            if when and not matches(f.text, when):
                continue
            for pattern in patterns:
                if not matches(f.text, pattern):
                    add(rule, f.path, 1, f"缺少必需结构：{pattern}")
        return findings

    if ctype == "forbidden":
        for f in targets:
            if when and not matches(f.text, when):
                continue
            for pattern in patterns:
                for m in matches(f.text, pattern):
                    add(rule, f.path, line_of(f.text, m.start()), f"出现已复发缺陷特征：{pattern}")
        return findings

    if ctype == "count_at_least":
        pattern = check.get("pattern", "")
        minimum = int(check.get("min", 1))
        for f in targets:
            if when and not matches(f.text, when):
                continue
            count = len(matches(f.text, pattern))
            if count < minimum:
                add(rule, f.path, 1, f"{pattern} 仅出现 {count} 次，要求至少 {minimum} 次")
        return findings

    if ctype == "order":
        before, after = check.get("before", ""), check.get("after", "")
        for f in targets:
            b = matches(f.text, before)
            a = matches(f.text, after)
            if not b or not a or b[0].start() > a[0].start():
                add(rule, f.path, 1, f"要求 {before} 出现在 {after} 之前")
        return findings

    add(rule, "<rules.json>", 1, f"未知 check type：{ctype}")
    return findings


def scan(root: Path, rules_path: Path) -> tuple[list[Finding], dict]:
    with rules_path.open("r", encoding="utf-8") as fh:
        spec = json.load(fh)
    files = load_files(root)
    findings: list[Finding] = []
    for rule in spec.get("rules", []):
        if rule.get("enabled", True):
            findings.extend(evaluate_rule(rule, files))
    findings.sort(key=lambda x: (SEVERITY_ORDER.get(x.severity, 9), x.file, x.line, x.rule_id))
    return findings, spec


def dedupe(findings: Iterable[Finding]) -> list[Finding]:
    seen: set[str] = set()
    out: list[Finding] = []
    for f in findings:
        if f.fingerprint in seen:
            continue
        seen.add(f.fingerprint)
        out.append(f)
    return out


def write_reports(findings: list[Finding], report_dir: Path, root: Path, spec: dict) -> dict:
    report_dir.mkdir(parents=True, exist_ok=True)
    now = datetime.now()
    stamp = now.strftime("%Y%m%d-%H%M%S")
    payload = {
        "generated_at": now.isoformat(timespec="seconds"),
        "root": str(root),
        "rules_version": spec.get("version"),
        "counts": {
            "total": len(findings),
            "blocker": sum(1 for f in findings if f.severity == "blocker"),
            "warn": sum(1 for f in findings if f.severity == "warn"),
        },
        "findings": [asdict(f) for f in findings],
    }
    snapshot = report_dir / f"scan-{stamp}.json"
    latest = report_dir / "latest.json"
    text = json.dumps(payload, ensure_ascii=False, indent=2)
    snapshot.write_text(text, encoding="utf-8")
    latest.write_text(text, encoding="utf-8")

    lines = [
        f"# gtlmodular 回归缺陷扫描报告",
        "",
        f"- 时间：{payload['generated_at']}",
        f"- 根目录：`{root}`",
        f"- 规则版本：{spec.get('version')}",
        f"- 结果：**{payload['counts']['blocker']} blocker / {payload['counts']['warn']} warn / {payload['counts']['total']} total**",
        "",
        "| 级别 | 规则 | 文件 | 行 | 说明 |",
        "|---|---|---|---:|---|",
    ]
    for f in findings:
        msg = f.message.replace("|", "\\|")
        lines.append(f"| {f.severity} | {f.rule_id} | `{f.file}` | {f.line} | {msg} |")
    if not findings:
        lines.append("| - | - | - | - | 未发现命中 |")
    lines += ["", "## 证据与修复建议", ""]
    for f in findings:
        lines += [f"### {f.rule_id} · {f.title}", "", f"- 证据：{f.evidence}", f"- 修复：{f.fix}", ""]
    (report_dir / "latest.md").write_text("\n".join(lines), encoding="utf-8")
    return payload


def load_baseline(path: Path) -> set[str]:
    if not path.exists():
        return set()
    try:
        data = json.loads(path.read_text(encoding="utf-8"))
        return set(data.get("fingerprints") or [])
    except (OSError, json.JSONDecodeError):
        return set()


def write_baseline(path: Path, findings: list[Finding]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps({
        "generated_at": datetime.now().isoformat(timespec="seconds"),
        "fingerprints": sorted(f.fingerprint for f in findings),
    }, ensure_ascii=False, indent=2), encoding="utf-8")


def self_test(rules_path: Path) -> int:
    cases = [
        ("H04", {"src/main/java/com/gtlmodular/common/machine/engine/RecipeMerger.java":
                 "class RecipeMerger { void merge() { GTRecipe merged = b.buildRawRecipe(); } }"}),
        ("H05", {"src/main/java/com/gtlmodular/common/machine/engine/RecipeMerger.java":
                 "class RecipeMerger { void merge() { merged.tickOutputs.clear(); } }"}),
        ("H07", {"src/main/java/com/gtlmodular/common/machine/engine/BatchLedger.java":
                 "class BatchLedger { boolean canSkip(M m, R r) { Object h = getActiveRecipeHandle(r); return true; } }"}),
        ("H08", {"src/main/java/com/gtlmodular/common/machine/engine/BatchWatchdog.java":
                 "class BatchWatchdog { long lastProgressSum = progressSum(engine); }"}),
        ("H09", {"src/main/java/com/gtlmodular/client/jade/BadJade.java":
                 "class BadJade { String[] bits = encodedOutputs.split(\":\"); String id = bits[1]; }"}),
        ("W06", {"src/main/java/com/gtlmodular/common/machine/engine/BadTime.java":
                 "class BadTime { long last = Long.MIN_VALUE; boolean ok() { return now - last >= 5; } }"}),
    ]
    failures: list[str] = []
    with tempfile.TemporaryDirectory(prefix="gtl-scan-selftest-") as td:
        root = Path(td)
        for expected, files in cases:
            case_root = root / expected
            case_root.mkdir()
            for rel, content in files.items():
                p = case_root / rel
                p.parent.mkdir(parents=True, exist_ok=True)
                p.write_text(content, encoding="utf-8")
            found, _ = scan(case_root, rules_path)
            if not any(f.rule_id == expected for f in found):
                failures.append(f"{expected}: 负样本未命中")
        # H01 负样本：mixin 包里放普通类
        mixin_root = root / "H01"
        mixin_root.mkdir()
        (mixin_root / "src/main/resources").mkdir(parents=True)
        (mixin_root / "src/main/resources/gtlmodular.mixins.json").write_text('{"mixins":[],"client":[]}', encoding="utf-8")
        p = mixin_root / "src/main/java/com/gtlmodular/mixin/OrderBridge.java"
        p.parent.mkdir(parents=True)
        p.write_text("class OrderBridge {}", encoding="utf-8")
        found, _ = scan(mixin_root, rules_path)
        if not any(f.rule_id == "H01" for f in found):
            failures.append("H01: 负样本未命中")
        # H03 负样本：单一 SRG 字段
        srg_root = root / "H03"
        srg_root.mkdir()
        p = srg_root / "src/main/java/com/gtlmodular/common/data/BadMirror.java"
        p.parent.mkdir(parents=True)
        p.write_text("class BadMirror { void x() throws Exception { RecipeManager.class.getDeclaredField(\"f_44007_\"); } }", encoding="utf-8")
        found, _ = scan(srg_root, rules_path)
        if not any(f.rule_id == "H03" for f in found):
            failures.append("H03: 负样本未命中")
        # H02 负样本：Java + JSON 双来源
        dual_root = root / "H02"
        dual_root.mkdir()
        p = dual_root / "src/main/java/com/gtlmodular/common/data/DualRecipes.java"
        p.parent.mkdir(parents=True)
        p.write_text('class DualRecipes { void x() { b.recipeBuilder("test_dual"); } }', encoding="utf-8")
        p = dual_root / "src/main/resources/data/gtlmodular/recipes/test_dual.json"
        p.parent.mkdir(parents=True)
        p.write_text("{}", encoding="utf-8")
        found, _ = scan(dual_root, rules_path)
        if not any(f.rule_id == "H02" for f in found):
            failures.append("H02: 负样本未命中")
        # W06 作用域回归：engine/** 规则不得扫到 engine 之外的 Long.MIN_VALUE 时间差
        scope_root = root / "W06_SCOPE"
        scope_root.mkdir()
        outside = scope_root / "src/main/java/com/gtlmodular/common/ae/Outside.java"
        outside.parent.mkdir(parents=True)
        outside.write_text(
            "class Outside { long last = Long.MIN_VALUE; boolean ok(long now) { return now - last >= 5; } }",
            encoding="utf-8",
        )
        found, _ = scan(scope_root, rules_path)
        if any(f.rule_id == "W06" for f in found):
            failures.append("W06: engine 外文件误命中（scope 未生效）")
    if failures:
        print("SELFTEST FAIL")
        for line in failures:
            print(" -", line)
        return 1
    print(f"SELFTEST PASS: {len(cases) + 4} 条历史缺陷负样本均命中 FAIL（含 1 条作用域回归）")
    return 0


def main(argv: list[str] | None = None) -> int:
    default_home = Path(os.environ.get("GTL_SCAN_HOME", "D:/gtlmodular-regression-data"))
    parser = argparse.ArgumentParser(description="gtlmodular 历史缺陷回归扫描器")
    parser.add_argument("--root", type=Path, help="待扫描的项目根目录")
    parser.add_argument("--rules", type=Path, default=Path(__file__).with_name("rules.json"))
    parser.add_argument("--baseline", type=Path, default=default_home / "baseline.json")
    parser.add_argument("--report-dir", type=Path, default=default_home / "reports")
    parser.add_argument("--write-baseline", action="store_true", help="把当前结果记为可接受基线")
    parser.add_argument("--hook", action="store_true", help="输出适合 PostToolUse hook 消费的 JSON")
    parser.add_argument("--all", action="store_true", help="hook 模式也输出全部命中，而非只输出新增")
    parser.add_argument("--self-test", action="store_true", help="用历史缺陷负样本验证每条规则确实会 FAIL")
    args = parser.parse_args(argv)

    if args.self_test:
        return self_test(args.rules)
    if args.root is None:
        parser.error("需要 --root，或使用 --self-test")

    root = args.root.resolve()
    findings, spec = scan(root, args.rules.resolve())
    findings = dedupe(findings)

    if args.write_baseline:
        write_baseline(args.baseline.resolve(), findings)
        print(json.dumps({"status": "baseline-written", "count": len(findings), "baseline": str(args.baseline)}, ensure_ascii=False))
        return 0

    baseline = load_baseline(args.baseline.resolve())
    new = [f for f in findings if f.fingerprint not in baseline]
    payload = write_reports(new if not args.all else findings, args.report_dir.resolve(), root, spec)
    blockers = sum(1 for f in new if f.severity == "blocker")
    warns = sum(1 for f in new if f.severity == "warn")
    summary = {
        "status": "findings" if new else "ok",
        "new": len(new),
        "blocker": blockers,
        "warn": warns,
        "total_scanned_findings": len(findings),
        "report": str(args.report_dir.resolve() / "latest.md"),
        "findings": [asdict(f) for f in new[:30]],
    }
    if args.hook:
        print(json.dumps(summary, ensure_ascii=False))
    else:
        print(f"[gtl-regression] {root}")
        print(f"[gtl-regression] 新增 {len(new)} 条（blocker {blockers} / warn {warns}），全库命中 {len(findings)} 条")
        for f in new[:30]:
            print(f"  {f.severity:<7} {f.rule_id} {f.file}:{f.line}  {f.message}")
        print(f"[gtl-regression] 报告：{summary['report']}")
    return 2 if blockers else 0


if __name__ == "__main__":
    sys.exit(main())
