# Waterlogged 通用含水属性默认状态修复

日期 2026-12-17

## 现象与根因

用户截图中的树叶显示紫黑棋盘缺失贴图。用户提出新增 `waterlogged` 属性影响 blockstate 映射，这个方向成立。对照 Cleanroom 客户端日志后，Waterlogged 的 Mixin 已加载，树叶模型没有模型加载错误。该次启动记录的模型与贴图错误集中在 Extra Utilities 2。

进一步检查 1.12.2 类字节码确认，`PropertyBool` 的枚举顺序为 `true`、`false`。`BlockStateContainer.getBaseState()` 返回有效状态列表的第一项，笛卡尔积也以每个属性的首个值生成首项。Waterlogged 把通用属性追加到树叶等方块后，原版构造器只重设自身已有属性，通用属性仍保持 `true`。因此普通树叶会被读成含水状态，进入含水模型与半透明渲染路径。

## 修改内容

- `BlockStateContainerMixin` 在 `getBaseState()` 返回时，将通用含水属性的 `true` 基态修正为 `false`。
- 已显式保存的含水状态仍可为 `true`，修改没有触碰流体记录、区块存储、破坏或空桶路径。
- 增加回归测试，覆盖 `true` 基态转为干态以及干态保持不变。

## 验证结果

- `gradlew.bat test --offline --no-daemon --console=plain --gradle-user-home E:\mdk\waterlogged\.gradle` 成功。12 项测试通过，失败和错误均为 0。
- `gradlew.bat jar --rerun-tasks --offline --no-daemon --console=plain --gradle-user-home E:\mdk\waterlogged\.gradle` 成功，主模块和 API 均重新编译并重映射。
- 新 JAR 为 `waterlogged-0.1.5-beta.jar`，SHA-256 为 `6288C3DDE43B94597F2A71F3CCBC4BF7B84FB24D3E1DB016D72873DBF7370CD3`。
- JAR 清单包含 `MixinConfigs`、`FMLCorePlugin`、`FMLCorePluginContainsFMLMod`。
- 新 JAR 已复制到 `E:\mdk\Depths-Update\depths-update\run\client\mods\waterlogged-0.1.5-beta.jar`。旧 JAR 保存在 `build\libs\waterlogged-0.1.5-beta-before-default-waterlogged-state-fix.jar`。
- 本次 Gradle 命令只使用 `E:\mdk\waterlogged\.gradle`，没有使用 `C:\.gradle`。

## 尚未验证

本次没有重新启动游戏，因此树叶外观和 Cleanroom 实际应用新注入仍待新一轮客户端验证。按仓库要求，放置水、保存退出、重载后检查 F3、破坏宿主、空桶收集及服务端和客户端日志的完整生命周期也未在本轮实测。编译和单元测试不能替代这些游戏内结果。

## 2026-12-17 后续运行核对

- Depths 测试目录中的 `waterlogged-0.1.5-beta.jar` 与 `build/libs` 中的 JAR 哈希一致，SHA-256 为 `A98BE60DB7136743E8260942494E24DE410290595453247F4D0E3558F09D8FB1`。
- 02:51 这次 Cleanroom 0.6.11-alpha 启动中，CleanMix 准备了 `waterlogged.mixin.json`，并应用了 `BlockStateContainerMixin`、`BlockRendererDispatcherMixin`、`StateMapperMixin` 和 `BlockModelShapesMixin`。日志仍提示配置请求的 Mixin 兼容级别 `JAVA_17` 高于该运行时声明的 `JAVA_13` 上限。启动继续完成，22 个模组加载成功并进入单人世界。
- 用户截图中的目标状态为 `minecraft:oak_stairs[...,waterlogged=false]`，紫黑棋盘仍然出现。这确认截图中被瞄准的楼梯当前是干态，但默认状态修复没有消除当前渲染异常。
- 同次启动报告的方块模型错误集中在 Extra Utilities 2，包括缺失的 `chunkloader`、`screen`、`playerchest` 模型定义和 `textures/potions/purging.png`。这些记录没有指向截图中的原版橡木楼梯。
- 测试配置为 `waterloggingMode=ENABLED`。当前 Waterlogged 会为受支持方块登记渲染模型，并在模型烘焙阶段包装其模型。干态 quad 路径会转交原模型。结合 Kirino GL 同时加载，下一步应隔离检查 Waterlogged 模型包装与渲染器的交互。
- 单独看这批 Cleanroom 启动日志，无法定位加载器差异的根因。Outlands `LaunchHandler` 出现在模型资源异常的调用栈中只能说明它位于启动链上。Waterlogged 的 coremod/Mixin 入口已经启动，相关 Mixin 也成功应用。`JAVA_17` 与 `JAVA_13` 警告需要作为运行环境兼容风险保留。
- 本轮为只读审查，没有改 Java 代码，也没有编译。水的放置、保存退出、重载、破坏和空桶收集生命周期仍未验证。

核对记录来自 [CleanMix 日志](E:/mdk/Depths-Update/depths-update/run/client/logs/cleanmix.log)、[客户端日志](E:/mdk/Depths-Update/depths-update/run/client/logs/latest.log) 和用户提供的 2026-12-17 客户端截图。
## 2026-12-17 加载器对照结论修订

- 用户补充了 Outlands 加载器环境的实际对照，Waterlogged 在该环境没有出现 Cleanroom 测试中的紫黑棋盘渲染问题。该对照使 Cleanroom 特有的兼容路径成为当前首要嫌疑。我之前仅凭 Cleanroom 成功进世界和 Mixin 已应用，低估了运行时渲染兼容问题的可能性。
- 本仓库留存的 Outlands 客户端日志日期为 2026-12-14，加载 Outlands 2026.11.14、CleanMix 0.7.4、Actinium 和 FutureMC，共 15 个模组。它与 2026-12-17 的 Cleanroom/CleanMix 0.7.2、Kirino GL 测试组合不同，因此不能作为相同模组条件下的控制组，也不能推翻用户观察。
- 两份不同日期日志都记录了 `JAVA_17` 高于 `JAVA_13` 的 Mixin 兼容级别提示，因此该警告不能单独解释 Cleanroom 与 Outlands 的渲染差异。Outlands 历史日志也有模板墙、石板和 FutureMC 方块的模型加载错误，但没有本次截图对应的同条件视觉记录。
- 当前结论为 Cleanroom 兼容性问题是优先调查方向，具体落点尚未确认。需继续区分 Cleanroom 自身的加载与模型烘焙流程、CleanMix 版本差异、Kirino GL 渲染路径，以及它们与 Waterlogged 全局模型包装的交互。
- 本次只是修订审查结论，没有改 Java 代码、编译或自行启动客户端。完整含水水生命周期仍未验证。

Outlands 历史日志位于 [latest.log](E:/mdk/waterlogged/sources/run/client/logs/latest.log) 和 [cleanmix.log](E:/mdk/waterlogged/sources/run/client/logs/cleanmix.log)。Cleanroom 对照记录见上一节链接。
## 2026-12-17 DollanCustomized Outlands 客户端对照

| 项目 | DollanCustomized 对照 | Depths Cleanroom 对照 |
|---|---|---|
| 加载器与渲染器 | Outlands 0.13.2，日志报告 `vanilla-gl` | Cleanroom 0.6.11-alpha，加载 Kirino GL epoch-1.a2 |
| Mixin | Mixin 0.8.7。Waterlogged 状态容器、状态映射、模型形状和渲染器 Mixin 均有应用记录 | CleanMix 0.7.2。相同 Waterlogged 相关 Mixin 有应用记录 |
| Waterlogged 配置 | `AUTO`。模组列表中没有 Fluidlogged API，Waterlogged 功能实际启用 | `ENABLED` |
| 客户端模组数 | 40 | 22 |
| Waterlogged 文件 | 12 月 16 日生成的 `remapped_dev` JAR，SHA-256 `986E6E3CEBC7AF14F1CDA641C443C3BC04891FEBC0EF9A3EF877DA168A31BE0D` | 12 月 17 日生成并安装的 release JAR，SHA-256 `A98BE60DB7136743E8260942494E24DE410290595453247F4D0E3558F09D8FB1` |

用户实测 Outlands 中 `waterlogged=false` 显示宿主原模型，`true` 显示含水模型，并且没有 Cleanroom 截图中的大量紫黑块。Outlands `debug.log` 也记录了 `BlockStateContainerMixin`、`StateMapperMixin`、`BlockModelShapesMixin`、`BlockRendererDispatcherMixin`、`BlockFluidRendererMixin` 和 `RenderChunkMixin` 的应用。其日志没有 waterlogged 变体缺失或 Waterlogged 模型异常。该客户端仍有 DollanCustomized、FutureMC 模型加载错误和一条 `minecraft:textures/.png` 缺失记录，这些和 Waterlogged 没有直接关联。

两次测试的 Waterlogged 构件并非同一代码快照。Outlands 的 JAR 缺少 `BlockStateContainerDefaults.class`，其 `BlockStateContainerMixin.class` 为 1579 字节，Cleanroom 当前 JAR 中对应类为 2635 字节。`WaterloggedPlantBakedModel.class` 也从 Outlands 构件的 30511 字节变为当前构件的 32935 字节。当前源码的差异包含默认含水属性转为 `false` 的注入，以及空 quad 过滤逻辑。因此，当前对照证明了 Outlands 上旧构件的实际模型映射正常，也指出 Cleanroom 测试同时使用了更新的 Waterlogged 代码。

结合两组日志，渲染后端也不同。Cleanroom 运行加载 Kirino GL，Outlands 日志选择 `vanilla-gl`。所以现有证据把故障范围收窄到 Cleanroom 测试组合，当前候选包括较新的 Waterlogged 修改、Kirino GL 对包装模型的处理和 Cleanroom/CleanMix 渲染链。仅凭这两份不同配置、不同 JAR 的运行记录，尚不能把故障唯一归到加载器自身。

下一次对照应让两边使用同一 SHA-256 的 Waterlogged JAR，并保持配置和模型相关模组一致。这样才能区分最新 Waterlogged 改动与 Cleanroom/Kirino 渲染路径。这里仅记录现有运行证据，没有启动客户端、编译或改 Java 代码。

对照日志为 [DollanCustomized latest.log](E:/mdk/DollanCustomized/run/client/logs/latest.log)、[DollanCustomized debug.log](E:/mdk/DollanCustomized/run/client/logs/debug.log)、[Depths Cleanroom latest.log](E:/mdk/Depths-Update/depths-update/run/client/logs/latest.log) 和 [Depths Cleanroom cleanmix.log](E:/mdk/Depths-Update/depths-update/run/client/logs/cleanmix.log)。