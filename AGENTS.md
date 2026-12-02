# GTL Modular

Forge 1.20.1 模组，基于 GTCEu Modern 和 GTLCore。项目包含多方块机器、ME 部件和配方。

## 构建

使用 JDK 21 和 Gradle Wrapper。将兼容的整合包依赖放入 `libs/`，也可通过 `-PmodLibsDir=/path/to/mods` 指向只包含开发依赖的目录。运行 `./gradlew build`，产物位于 `build/libs/`。

运行 `./gradlew spotlessApply` 格式化。数据生成、验证和文案规范见项目技能。

## 结构

- `common/data` 注册方块、物品、机器、材料和配方。
- `common/machine` 实现机器、样板总成和线程引擎。
- `client` 实现界面、模型和渲染，`network` 处理封包，`mixin` 存放混入。
- `src/main/resources` 存放运行时资源，`docs` 保存资产来源与许可。游戏设计和中间文档放在本地 `dev-docs/`。

改代码前阅读 [编码规范](.agents/skills/gtlmodular-coding/SKILL.md)。改 Tooltip、语言文件或机器界面时，再阅读 [游戏文案](.agents/skills/gtlmodular-ui/SKILL.md)。
