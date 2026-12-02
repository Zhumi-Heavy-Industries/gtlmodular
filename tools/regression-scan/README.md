# gtlmodular 回归缺陷扫描引擎

把教材图 4-7 的「输入采集 → 解析/检测 → 分析引擎 → 报告沉淀」思路搬到模组开发：

```
源码 / JSON / Gradle  →  rules.json 规则解析  →  通用 check + custom check
                     →  severity + baseline diff  →  latest.json / latest.md
```

## 1. 为什么要有它

`D:/gtlmodular/AGENTS.md` 里的硬规则和 `_错误史与经验_summary.md` 里的每次事故，过去主要靠人记住。这个扫描器把它们变成**可重复执行的负样本规则**：每条规则都必须在人为构造的错误样本上先 `FAIL`（`--self-test`），才允许用于真实仓库。

首版覆盖 15 条历史缺陷，其中 blocker 9 条、warn 6 条。重点包括：

- mixin 包污染（`IllegalClassLoadError` 崩服）
- 同一配方 Java + JSON 双来源（JEI 双页 / 注册只成功一半）
- `RecipeManager.byType` 反射字段单映射名
- 合并配方双前缀、`tickOutputs` 丢失、`accurateParallel` 丢失
- 账本冷启动 null 误判、看门狗用全机进度和误报
- Jade 产物 id 被 `split(":")` 拆坏
- 空闲轮换放宽到所有 ME 样板仓
- `changeEnergy` 返回值丢弃、共享 `recipe.data` 写污染、`Long.MIN_VALUE` 未守卫

## 2. 常用命令

```bash
PY="python"
SCAN="D:/gtlmodular-worktrees/regression-engine/tools/regression-scan/scanner.py"

# 验证规则确实能抓到历史缺陷（9 条负样本）
python "$SCAN" --self-test

# 全量扫描某个 D 盘 worktree
python "$SCAN" --root "D:/gtlmodular-worktrees/regression-engine" --all

# 把当前命中记为可接受基线（只屏蔽“已经知道且暂时不改”的项）
python "$SCAN" --root "<worktree>" --write-baseline

# 平时直接跑：只报告相对基线新增的缺陷
python "$SCAN" --root "<worktree>"
```

默认报告目录：`D:/gtlmodular-regression-data/reports/`（`latest.md` / `latest.json` + 时间戳快照）。
默认基线文件：`D:/gtlmodular-regression-data/baseline.json`。
默认钩子日志：`D:/gtlmodular-regression-data/hook.log`。
可用 `GTL_SCAN_HOME` 覆盖。

退出码：`0` = 无新增 blocker；`2` = 有新增 blocker。warn 不会中断流程。

## 3. 编辑后自动扫描

已在用户级 WorkBuddy Hook 中注册 `PostToolUse`：

- 触发工具：`Edit|Write|write_to_file|replace_in_file|NotebookEdit`
- 仅当编辑路径位于 `gtlmodular` 仓库/worktree 的 `src/` 或 `build.gradle` 时运行
- 从编辑文件路径自动定位 worktree 根目录（向上找 `.git`）
- 以 `--hook` 模式运行，只把**新增**命中通过 `additionalContext` 回灌给 agent
- 扫描器本体与钩子脚本都在 `D:/gtlmodular-worktrees/regression-engine/tools/regression-scan/`
- 报告、基线、钩子日志都在 `D:/gtlmodular-regression-data/`
- C 盘只保留 WorkBuddy 自身读取钩子的那一条注册项，不放脚本或数据

如果某次编辑没有被钩子捕获（例如通过脚本批量改写），手动跑一次上面的全量命令即可。

## 4. 规则文件结构

`rules.json` 顶层是 `version` + `rules[]`。单条规则：

```json
{
  "id": "H04",
  "title": "合并配方必须写回 first.id",
  "severity": "blocker",
  "scope": {"files": ["src/main/java/.../RecipeMerger.java"]},
  "check": {
    "type": "required",
    "when": "buildRawRecipe\\(\\)",
    "patterns": ["merged\\.id\\s*=\\s*first\\.id"]
  },
  "evidence": "...",
  "fix": "..."
}
```

支持的 `type`：

| type | 含义 |
|---|---|
| `required` | 命中 `when` 时，每个 `patterns` 正则必须存在 |
| `forbidden` | 文件里不得出现任一 `patterns` 正则 |
| `count_at_least` | 某正则出现次数不得少于 `min` |
| `order` | `before` 必须出现在 `after` 之前 |
| `custom` | 调用 `scanner.py` 内置的名字，例如 `mixin_purity`、`tick_outputs_merge` |

Java 源码在匹配前会去掉注释但保留行号，避免注释里的历史案例造成误报；需要读注释的规则（如 mixin 临时停用标记）用 `raw` 文本。

## 5. 添加新规则的正确姿势

1. 先写一条**负样本**（故意还原当时的错误代码），确认扫描器命中。
2. 再写一条**正样本**（当前正确代码），确认不命中。
3. 把事故来源写进 `evidence`，把修复动作写进 `fix`。
4. 重新生成基线，避免老问题在每次编辑后反复提醒。

`--self-test` 目前覆盖 9 条代表性负样本；新增 blocker 时建议同步加进 self-test。

## 6. 当前已知限制

- 这是静态规则引擎，不能替代游戏内验证。电压钳制是否真把并行压成 1、ME 推料速率、Jade 实际渲染等仍需实机日志/截图。
- `forbidden` 正则只能抓字面量/结构特征；如果修复方案换了写法，需要同步更新规则。
- 基线是“暂时接受现状”的清单，不是白名单豁免；每次修复老问题后应重新生成基线并清理报告。
