# GTL Modular

GTL Modular 是面向 Forge 1.20.1 和 GregTech CEu Modern 的 GTL 附属模组。它提供多方块机器、纳米芯片组装模块、ME 样板总成、线程仓和结构施工终端等一系列妙妙工具。

## 项目作者

- **王小爱**：项目共同作者、现任维护者，负责机器和配方设计，持续改进跨配方引擎。
- **[Amireux](https://github.com/MaribelHearm)**：项目共同作者，提出本项目的独立跨配方并发方案，主导早期整体重构，将 NAC 的调度逻辑抽成[通用批次引擎](https://github.com/Zhumi-Heavy-Industries/gtlmodular/commit/eb351bff4c076a527ca7d07ccf7b2ed5c37f5550)，并建立[自动化测试体系](https://github.com/Zhumi-Heavy-Industries/gtlmodular/commit/c931286e2fc07351ab72e69a54130925adbae568)。

感谢所有参与开发和修复问题的 [代码贡献者](https://github.com/Zhumi-Heavy-Industries/gtlmodular/graphs/contributors)。

## 跨配方引擎

GTL Additions 从 GTL Modular `0.3.562` 移植了跨配方线程引擎。移植的 21 个文件及其修改说明见 [GTL Additions 第三方声明](https://github.com/AaAdoniSsS/GTLAdditions/blob/279a11ac5c338d9f90355f351503493b32326335/THIRD_PARTY_NOTICES.md)。

## 构建

安装 JDK 21 进行模组编译。ForgeGradle 初始化 Minecraft 1.20.1 映射时可能还需要完整的 JDK 17。将兼容的模组 JAR 放入 `libs/`。

```sh
./gradlew spotlessApply
./gradlew build
```

## 资源

部分资源需要使用 datagen。 备齐兼容的整合包运行依赖后，可用 `./gradlew runData` 执行 Forge 与 GTCEu 的数据生成流程。

## 资产与许可

- [GTO 派生资产与许可](docs/NOTICE_第三方素材_GTO.md)
- [GTNH 派生资产与许可](docs/NOTICE_第三方素材_GT5U.md)
- [许可证全文](docs/licenses/)

第三方声明和许可证随 JAR 打包到 `META-INF/`。再分发时请保留这些文件。
