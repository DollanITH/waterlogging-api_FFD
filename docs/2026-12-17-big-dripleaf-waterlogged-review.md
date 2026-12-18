# 大型垂滴叶含水接入审查

日期 2026-12-17

## 范围与结论

本次审查 Waterlogged 当前源码、已有的 0.1.5-beta JAR、Depths Update 中大型垂滴叶与茎的当前代码，以及用户提供的启动日志和客户端崩溃报告。按用户要求修改 Cleanroom 元数据入口并打包 JAR，又根据模型崩溃加入空 quad 防护。没有运行测试或再次启动客户端。

较早的运行日志来自增加标准清单属性之前，显示 Cleanroom 0.6.11-alpha 加载了 Waterlogged 与 Fluidlogged API 3.2.0，但没有发现 Waterlogged 的 Mixin/coremod 入口。随后提供的 01:38 崩溃报告显示 `Waterlogged Coremod` 已加载，原版石台阶状态出现 `waterlogged=false`，证明 coremod 入口和通用属性注入已生效。该崩溃来自未加载 Fluidlogged API 的 22 模组实例，故障位于模型网格化阶段。

大型垂滴叶含水接入仍需确定 Fluidlogged API 的状态归属，再让叶片与茎获得一致的含水状态、渲染与流体生命周期。Cleanroom 入口清单属性已写入新 JAR，崩溃报告证实 coremod 与通用属性注入已启动。空 quad 防护已打包，效果尚未重新进游戏验证。

## 已确认的问题

### Cleanroom 加载了模组本体，Waterlogged 钩子没有启动证据

Waterlogged 的构建配置选择 Outlands Unimined loader `2026.11.14`。`WaterloggedLoadingPlugin` 的静态初始化直接调用 Outlands 的 `TransformerDelegate.registerExplicitTransformer`。该插件类本身没有隔离 Foundation 缺失时的路径。

已有的 `waterlogged-0.1.5-beta.jar` 将 coremod 和 Mixin 配置写在 `mcmod.info` 的 `jar` 区域。它的清单没有 `FMLCorePlugin` 或 `MixinConfigs` 项，JAR 也不包含 `top.outlands.foundation` 类。

用户提供的 `latest.log` 显示 Cleanroom 0.6.11-alpha 启动，Waterlogged 和 Fluidlogged API 均进入 23 个模组的列表。Foundation 0.19.11 也被注入运行时，因此这份日志没有显示因 Foundation 缺失导致 Waterlogged 崩溃。FML 生命周期记录显示 Waterlogged 完成了 PreInitialization、Initialization 与 PostInitialization。

`cleanmix.log` 的配置准备记录只列出 Fugue、JourneyMap、Depths Update、JEID 配置，共准备 166 个 Mixin，没有 `waterlogged.mixin.json`。审计记录没有 Waterlogged 的 `APPLY` 项。`debug.log` 也没有 `WaterloggedLoadingPlugin`、Waterlogged 配置名或其 WorldEdit transformer 注册标记。FML 的已加载 coremod 清单没有 Waterlogged 插件。因此这份运行里没有证据表明 Waterlogged 的 `BlockStateContainerMixin`、`WorldMixin` 等功能钩子或 Outlands WorldEdit transformer 被启动。

日志位于 `E:\mdk\Depths-Update\depths-update\run\client\logs\`。`latest.log` 第 6 至 8 行记录 Cleanroom 版本，第 132 至 150 行列出 coremod，第 217 行显示 Foundation 注入，第 634 行确认 23 个模组加载完成，第 682 行显示 Waterlogged 与 Fluidlogged API 的版本。`cleanmix.log` 第 8 至 20 行是本次配置准备清单。`debug.log` 第 11689 至 11752 行记录 Waterlogged 的 PreInitialization，第 1751 行记录 Fluidlogged API 转换 `World.setBlockState`。

启动日志中“Mixin config does not reside in a jar file”及缺少 refmap 的警告指向 `depthsupdate.default.mixin.json` 和 `depthsupdate.mod.mixin.json`。CleanMix 审计随后记录了 Depths Update 的 Mixin 应用。这些警告不能用来判断 Waterlogged 的配置状态。该启动日志对应旧 JAR。后续崩溃报告来自添加标准清单属性后的 JAR，已证明 Waterlogged coremod 和通用属性注入生效。

### 客户端模型空 quad 崩溃

`crash-2026-12-17_01.38.03-client.txt` 报告 `ForgeBlockModelRenderer.render` 调用 `BakedQuad.pipe` 时对象为空。被渲染方块是 `minecraft:stone_slab[half=bottom,variant=stone,waterlogged=false]`。报告列出的 coremod 包含 Waterlogged，模组表没有 Fluidlogged API。

`WaterloggedPlantBakedModel` 的干态路径会原样转发底层模型返回的 quad 列表。报告不能确定哪个底层模型生成了 null quad。现已在模型包装器入口过滤底层模型和含水模型列表中的 null 项，并按模型类、状态和面方向最多警告一次。此修改针对崩溃中的无效 quad 输入，尚未证实原始生产者，也尚未重新运行验证。

### AUTO 让位不等于完整互操作

`WaterloggedConfig` 默认在 `AUTO` 模式下通过 `Loader.isModLoaded("fluidlogged_api")` 关闭 Waterlogged 的含水功能。较早的启动日志确认该实例加载了 Fluidlogged API 3.2.0，但没有给出 `waterloggingMode` 的最终配置值。后续崩溃报告对应的 22 模组实例未加载 Fluidlogged API，不能用它验证两套流体系统共存。

Mixin 配置仍然是 `required`，没有按 Fluidlogged API 安装状态整体关闭。现有 `FFDFluidloggedApiAccess` 仅反射读取 `FluidloggedUtils.getFluidState`，在当前源码中没有调用点，也没有向 Fluidlogged API 写入或同步宿主状态的适配层。直接把模式切到 `ENABLED` 会让两套流体逻辑同时参与区块和流体状态处理，现有源码没有提供互斥或迁移保障。

这份日志确认了目标版本号，但没有核实其写入 API。其 coremod 清单列出 Fluidlogged API transformer，`debug.log` 记录它转换了 `World.setBlockState`、`World.neighborChanged` 等 Waterlogged 关注的路径，证明 Fluidlogged API 在这次运行中确实参与了流体相关字节码处理。

### 两个垂滴叶方块尚未成为 Waterlogged 原生宿主

Depths Update 中的 `BlockBigDripleaf` 和 `BlockBigDripleafStem` 都直接继承 `Block`，没有自带 `waterlogged` 属性。其注册名分别是 `depthsupdate:big_dripleaf` 与 `depthsupdate:big_dripleaf_stem`。只支持叶片会遗漏茎，反之亦然。

Waterlogged 的额外宿主列表可以按注册名识别无属性方块，并用侧表记录含水状态。这种路径不会为宿主状态添加 `waterlogged=true`。因此 `getActualState` 无法把它显示为该属性，F3 也不会呈现通用含水属性。

客户端模型注册当前扫描带有通用含水属性的方块，并对已登记方块或显式登记模型做烘焙包装。额外宿主列表不会自动登记模型。仅添加两个注册名，不能证明水面会出现在垂滴叶模型上，也不能证明叶片的碰撞箱和倾斜状态会正确参与水面裁切。

Waterlogged API 提供了 `registerUniversalWaterloggableBlock`，并要求在目标方块实例构造前注册类。Depths Update 的 `PlantRegistry` 以静态字段构造叶片和茎，因此调用时机必须早于这两个字段初始化。另一条路径是在 Waterlogged 的状态容器注入逻辑中按目标类名显式支持它们。两条路径都要先解决 Waterlogged 在目标加载器和流体配置下确实启用的问题。

### 扩散等级没有沿全部写入路径保留

Waterlogged 的成对记录路径是存在的。`FFDStoredFluidStates.set` 保存流体方块状态并在写入过程中更新 `FFDFluidloggedData` 类型表，`remove` 会清除两者。区块保存和加载也分别处理 `FFDContainedStates` 与 `FFDFluidloggedFluids`。普通水作为记录保存，重载时不会额外在世界中创建一个水方块。

但 Waterlogged 自身的 `placeFlow` 在流体进入含水宿主时只把 `Fluid` 传给 `setContainedFluid`。该方法用 `sourceState(fluid)` 写入状态，所以调用方的扩散等级不会被保存。两张表虽然都会更新，等级表写入的仍是源状态。`WorldMixin` 对额外宿主的普通水写入还有单独的限制。该路径需要按“源水放入”和“扩散水进入”分别审查，并满足仓库要求的等级、类型与宿主状态同步。

### 垂滴叶状态转换需要专门验证

大型垂滴叶生长会在当前位置把叶片替换成茎，并在上方新增叶片。Waterlogged 启用时，服务端 `World#setBlockState` 路径在旧宿主和新宿主都被识别为额外宿主时，存在保留当前位置流体记录的分支。该行为依赖两个注册名都已配置，并依赖状态写入经过当前的拦截路径。

骨粉、手持垂滴叶扩展、倾斜状态更新、邻居变化导致方块移除，以及区块重载都尚未与含水状态一起做游戏内验证。新增的上方叶片也不应被误认为自动继承了下方位置的流体。

## Waterlogged 侧修改与后续工作

1. **已修改并打包，运行待验。** `build.gradle` 为主 JAR 与 shadow JAR 写入标准清单属性 `MixinConfigs`、`FMLCorePlugin` 和 `FMLCorePluginContainsFMLMod`。Cleanroom 0.6.11-alpha 的 `CleanroomModDiscoverer` 源码按这些清单属性发现 Mixin 配置和 coremod。修改保留了原有 `mcmod.info` 元数据。`gradlew.bat jar --rerun-tasks --no-daemon --console=plain --gradle-user-home E:\mdk\waterlogged\.gradle` 成功，主模块与 API 的 Java 编译、JAR 打包及重映射任务全部执行。编译器提示部分输入使用或覆盖了已过时 API，未阻止构建。生成文件为 `build/libs/waterlogged-0.1.5-beta.jar`，SHA-256 为 `BABDFC13DADA113326FA2A4802E7A327DE7F52CD8C0522ABEE3F16421BCA0899`。检查 JAR 确认包含三个清单属性、原有 `mcmod.info` 声明、Mixin 配置、refmap、`WaterloggedLoadingPlugin.class`、`WorldMixin.class`、模型包装器和运行 API 类。崩溃报告证实入口和通用属性注入已生效。空 quad 防护的游戏内效果仍待验证。Outlands `TransformerDelegate` 在没有 Foundation 的环境中的可选加载仍待处理。
2. 明确 Fluidlogged API 与 Waterlogged 的唯一状态权威。若由 Fluidlogged API 管理，Waterlogged 需要针对目标版本实现受支持的读写适配，并避免同一位置同时写入两套独立记录。若由 Waterlogged 管理，则目标实例应验证移除或禁用 Fluidlogged API 后的独占运行。仅切换到 `ENABLED` 不足以解决冲突。
3. 在同一策略下把 `depthsupdate:big_dripleaf` 和 `depthsupdate:big_dripleaf_stem` 都注册为宿主。若需要 F3 中可见的 `waterlogged` 状态，应采用可在状态容器创建前生效的通用属性支持。若采用额外宿主侧表方案，还需补齐模型登记及可接受的状态显示方式。
4. 修正扩散写入接口，使流入宿主时保留实际流体状态等级，并同步更新 `FFDStoredFluidStates` 与 `FFDFluidloggedData`。流尽、空桶收集、破坏、邻居更新和宿主替换都要在同一服务端生命周期中清理两份记录。
5. 重启 Cleanroom 验证空 quad 防护是否避免石台阶模型崩溃，并检查是否出现 `Waterlogged` 的空 quad 警告。之后再针对两类垂滴叶方块验证完整序列。测试放置水、流动进入、倾斜、手持物品扩展、骨粉生长、保存退出、重载后检查 F3、破坏并用空桶收集，同时检查服务端和客户端日志。还需观察叶片转成茎时该位置的含水状态是否保留，以及上方新叶是否保持干态。

## 本次验证边界

- 已检查 Waterlogged 源码、已有 JAR 元数据、配置默认值、目标叶片与茎源码、现有相关单元测试、用户提供的启动日志与崩溃报告，以及 Cleanroom 0.6.11-alpha 的 `CleanroomModDiscoverer` 源码。
- 静态修改 `build.gradle`，为 `jar` 与 `shadowJar` 添加 Cleanroom 读取的标准清单属性。`git diff --check` 通过。
- 没有发现针对额外宿主、Fluidlogged API 共存或大型垂滴叶的自动化生命周期测试。
- 最后一次 `jar --rerun-tasks` 构建成功，主模块/API Java 编译、JAR 打包与 remap 均实际执行。没有运行测试或在空 quad 防护之后重新启动客户端。崩溃报告证实 Waterlogged coremod 及通用属性注入运行，并记录了石台阶渲染时的空 quad 异常。防护效果、F3 含水显示、模型水面、碰撞与倾斜行为，以及水的放置、流动、保存重载、破坏和空桶收集均未验证。本次检索到的 Cleanroom 源码版本为 0.6.11-alpha，0.6.13-alpha 未在本地缓存中核实。
- 开始审查前的 Git 状态为分支干净，另有未跟踪的 `logs/` 目录。本次保留该目录，没有检查或清理其中内容。

