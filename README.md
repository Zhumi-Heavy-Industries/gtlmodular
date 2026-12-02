# GTL Modular

GTL Modular 是面向 Forge 1.20.1 和 GregTech CEu Modern 的 GTL 附属模组。它提供多方块机器、纳米芯片组装模块、ME 样板总成、线程仓和结构施工终端等一系列妙妙工具。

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
