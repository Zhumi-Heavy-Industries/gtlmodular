# 第三方声明 · 跨配方线程引擎（MIT License）

本模组 `com.gtlmodular.common.machine.upstream_engine` 包下的并发/跨配方线程引擎代码，
其著作权归 GTLModular 作者所有，按 **MIT License** 分发。

## 来源

- 原始实现：GTLModular `gto-rewrite-511` 分支，版本 `0.3.562`（MIT）
- 上游采纳与优化：GTLAdditions `version-3.3-fix15`，由上游压缩重构为 `com.gtladd.gtladditions.engine`
  （`BatchScheduler` / `MultiModeRecipeLogic` / `IThreadBatchLogic` / `BatchDiagnostics`），
  见上游 `THIRD_PARTY_NOTICES.md`
- 本模组于 2026-12-04 从 GTLAdditions `3.3-fix15` 重新引入其压缩重构后的 4 个 Java 类，
  改包名至 `com.gtlmodular.common.machine.upstream_engine`，并对"配方候选搜索"一处做了适配
  （上游的料池账本搜索替换为本工程的 `BatchFinder` / GTCEu 标准 lookup，见源码内
  `【GTLModular 适配】` 注释）。

## 许可原文

MIT License

Copyright (c) the GTLModular authors

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.

---

本模组其余部分自 2026-12-04 起按 **GPL-3.0-or-later** 分发；本节 MIT 声明仅适用于上述引擎代码。
