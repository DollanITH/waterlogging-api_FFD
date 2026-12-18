# Cleanroom 构件发布修正

## 修改内容

- `cleanroomPublicationJar` 现在重新写入 `MixinConfigs`、`FMLCorePlugin` 和
  `FMLCorePluginContainsFMLMod`，避免 `zipTree` 丢失 Forge 的入口元数据。
- `WaterloggedMod` 的运行时版本同步为 `0.1.6-beta`。
- Cleanroom publication 现在包含 `waterlogged-cleanroom-0.1.6-beta-sources.jar`。

## 验证

- 使用 `GRADLE_USER_HOME=E:\mdk\waterlogged\.gradle` 执行
  `cleanroomPublicationJar --offline --no-daemon --console=plain`，构建成功。
- 使用同一 Gradle 用户目录执行
  `publishCleanroomPublicationToPagesRepository --offline --no-daemon --console=plain`，发布成功。
- Pages 暂存目录为 `build/cleanroom/gh-pages/dev/dollanith/waterlogged-cleanroom/0.1.6-beta/`，已检查主 JAR、源码 JAR、POM 和校验文件。
- 主 JAR Manifest 已包含三个 Forge 入口属性。未启动 Outlands 客户端，游戏内行为仍需单独验证。
