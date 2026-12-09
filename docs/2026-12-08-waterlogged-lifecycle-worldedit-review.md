# 含水模组生命周期与 WorldEdit 适配审查

日期：2026-12-08

## 审查结论

源码审查发现了含水状态写入重入、额外宿主取水、流体源形成、WorldEdit 写入时序和 schematic 文件侧状态保存方面的缺口，并已在 Waterlogged 仓库做了对应的最小修复。`compileJava` 已通过。

按用户要求，本次没有启动客户端。因此，放水、保存退出、重载、F3、破坏宿主、空桶收集，以及 WorldEdit 命令的游戏内验收均未完成；编译结果不代表运行验收通过。

## Waterlogged 生命周期修复

- `setContainedFluid` 现在通过内部状态写入路径设置 wet host，避免再次进入 `World#setBlockState` 拦截器并被当作普通方块写入拒绝。水桶放水和流体源形成共用该入口，宿主状态、具体流体状态、流体类型及刻度更新在同一服务端路径写入。
- 对配置的额外宿主，空桶取水和流尽现在可以在保留宿主方块的同时清除 `FFDStoredFluidStates` 与 `FFDFluidloggedData`。会通知邻居；普通带 `waterlogged` 属性的宿主仍执行原有干态转换。
- `Chunk#setBlockState` 直接写入时，如果它用有效水源替换成可含水宿主，现在也会保存源状态、写入 wet host，并同步流体类型。这覆盖 WorldEdit `//set` 等绕过 `World#setBlockState` 的批量写入。

主记录与类型表仍由服务端主线程按顺序更新；Minecraft 方块状态和两张 side-state 表之间不是可抵御进程中断的跨结构事务。本次修复把关键路径收敛到统一入口并避免正常流程留下单边记录，不能据此声称具备 crash-atomic 保证。

涉及文件：[WaterloggedBlockApi.java](../src/main/java/dev/dollanith/waterlogged/api/WaterloggedBlockApi.java)、[WaterloggedBucketHandler.java](../src/main/java/dev/dollanith/waterlogged/common/WaterloggedBucketHandler.java)、[WaterloggedPlantFluid.java](../src/main/java/dev/dollanith/waterlogged/common/block/WaterloggedPlantFluid.java)、[FFDStoredFluidStates.java](../src/main/java/dev/dollanith/waterlogged/common/fluid/FFDStoredFluidStates.java)。

## WorldEdit 覆盖范围

| 功能 | 当前代码覆盖 | 边界 |
| --- | --- | --- |
| `//copy` / `//cut` | `ExtentBlockCopy` 捕获源位置的 host、流体状态和类型，并附到内存 clipboard。 | 尚未在新客户端执行命令验证。 |
| `//paste` / `//stack` | 根据实际写入方式，在直接写入返回后或队列落地时恢复复制记录。 | 2026-12-09 的日志证实此前实现失败；新修复尚未经过游戏内验收。 |
| `//schematic save/load`，MCEdit `.schematic` | 新增可选 `WaterloggedContainedFluids` 根 NBT 列表，保存相对坐标、流体注册名、流体方块注册名和 metadata；加载时恢复到 clipboard。第三方忽略该字段仍可读取普通方块。 | 只实现 MCEdit `.schematic`；未验证 DollanFuture 等其他 transformer 的运行顺序。 |
| Sponge `.schem` | 未实现含水 side-state 扩展。 | 当前 Waterlogged writer/reader 注入的是 MCEdit 格式类。DollanFuture 的 Sponge 转换会构造新的 legacy NBT 根，并未复制任意 Waterlogged 扩展字段，因此不能宣称 `.schem` 保存含水状态。 |
| `//set` | 直接以水源覆盖可含水宿主时保留水；覆盖为空气或水等不同目标时按写入结果清理旧记录。工作区已有 `/waterlogged fill` 命令可按坐标范围显式填充 host 与流体。 | WorldEdit `BaseBlock` 只有方块 ID 与 4-bit metadata，`//set` pattern 本身不能指定独立流体。现有 fill 命令不是 WorldEdit 选区版 `//set`。 |

相关改动位于 [WaterloggedWorldEditBridge.java](../src/main/java/dev/dollanith/waterlogged/core/WaterloggedWorldEditBridge.java)、[WaterloggedWorldEditTransformer.java](../src/main/java/dev/dollanith/waterlogged/core/WaterloggedWorldEditTransformer.java) 和 [WaterloggedLoadingPlugin.java](../src/main/java/dev/dollanith/waterlogged/WaterloggedLoadingPlugin.java)。

## 2026-12-09：复制与 stack 的写入时序修复

用户提供的最新日志显示，源世界和剪贴板中的含水记录均已捕获，但 `//stack` 与 `//paste` 都在目标仍为 `minecraft:air` 时输出 `deferred copy target cannot be waterlogged`。先前报告将 `ExtentBlockCopy` 返回视为目标已落地是错误的：WorldEdit 的 `MultiStageReorder` 可以先缓存写入，再在 flush 时调用 `ForgeWorld#setBlock`。

桥接代码现在区分同步写入与缓存写入：同步写入返回后恢复流体；缓存写入保留目标记录，等 `ForgeWorld` 的成功写入钩子执行后再恢复。失败或未落地的记录会清理，防止以后错误应用到相同坐标。原有 clipboard 和 MCEdit schematic 数据格式未改动。

本轮 `gradlew.bat compileJava --console=plain` 成功。遵照先不启动客户端的要求，尚未验证 `//stack`、`//copy`、`//paste`、schematic 的游戏内行为，也未验证放水、存档重进和收水的完整生命周期；需要新的实机日志才能确认修复效果。

## DollanFuture 只读兼容评估

只读检查了 `DollanITH/DollanFuture` 的 `master`，当时 HEAD 为 `43e5c40e54395ff5cf4783d231d0a9bd3e3d0349`（2026-12-05）。没有修改该仓库。

- 海带、海草和高海草由 `AquaticPlantBlock` 自己管理：放置时占用水方块，破坏或失去支撑时再写回水；`AquaticPlantWaterView` 是水面渲染视图，不是持久化流体状态。审查到的代码没有实现 Waterlogged adapter，也没有把植物的水保存进 Waterlogged 两张 side-state 表。不能因为它呈现水面就认定已与 Waterlogged 持久化兼容。
- DollanFuture 的 `WorldEditSchematic` 与 `StructureTransformer` 处理注册名、扩展方块 ID 和 Sponge 到 legacy schematic 的转换，不处理 Waterlogged 流体状态。其 `ModCompatibility.md` 也将 `waterlogged` 标为由后续独立模组处理。
- MCEdit `.schematic` 路径会原地改写已有 NBT 根，或在无 ID 变更时继续使用原始输入；Waterlogged 添加的未知根字段可以保留。Sponge `.schem` 转换路径会新建 legacy 根，且没有复制该字段；这也是当前不承诺 Sponge 含水往返的原因。
- DollanFuture 的 WorldEdit transformer 已经增强 `SchematicWriter` 和 `SchematicReader`，使用对应方法的本地变量 10 和 4。Waterlogged 的新注入按相同 WorldEdit 6.1.11 方法结构定位并添加独立调用；二者能否在实际加载顺序下共存仍需客户端日志和保存/加载实测确认。
- `AquaticBucketDestroyMixin` 覆盖的是把装有水的桶倒入水生植物；植物破坏恢复水的路径也存在。审查未找到植物作为 Waterlogged 含水宿主供空桶收集的实现。

参考：[DollanFuture AquaticPlantBlock.java](https://github.com/DollanITH/DollanFuture/blob/43e5c40e54395ff5cf4783d231d0a9bd3e3d0349/src/main/java/com/dollan/future/AquaticPlantBlock.java)、[WorldEditSchematic.java](https://github.com/DollanITH/DollanFuture/blob/43e5c40e54395ff5cf4783d231d0a9bd3e3d0349/src/main/java/com/dollan/future/WorldEditSchematic.java)、[StructureTransformer.java](https://github.com/DollanITH/DollanFuture/blob/43e5c40e54395ff5cf4783d231d0a9bd3e3d0349/src/main/java/com/dollan/future/core/StructureTransformer.java)、[ModCompatibility.md](https://github.com/DollanITH/DollanFuture/blob/43e5c40e54395ff5cf4783d231d0a9bd3e3d0349/docs/ModCompatibility.md)。

## 验证状态

- `gradlew.bat compileJava --console=plain`：通过，`BUILD SUCCESSFUL`。
- `git diff --check`：通过。
- 客户端、游戏内生命周期和 WorldEdit 命令：依用户要求未启动、未执行。

下一次允许运行客户端时，按仓库要求一次完成放水、保存退出、重载检查 F3、破坏宿主、空桶收集，并检查服务端/客户端日志；另需验证 MCEdit schematic 保存/加载及与 DollanFuture 同时加载时的 transformer 日志。Sponge `.schem` side-state 与选区版 `//set` fluid pattern 仍是本次代码范围之外的能力。

## 后续静态审查补充与修复

对当前未提交差异继续审查后，发现并修复以下问题：

1. **MCEdit `.schematic` 加载 side-state 参数契约。** `SchematicReader.read` 的局部变量 4 是 `schematicTag.getValue()` 返回的 `Map<String, Tag>`，transformer 将该 Map 传给 `readSchematic`。桥接方法现在直接读取 Map，并兼容传入 `CompoundTag` 的调用形式。
2. **批量命令的范围计算溢出。** `CommandWaterloggedFill` 现在先把每轴跨度转为 `long`，在乘法前按上限逐步检查；循环计数也改用 `long`，避免 `Integer.MAX_VALUE` 端点回绕。
3. **API 发布工作流的强制部署设置。** 恢复 `force: true` 并补充注释：`gh-pages` 是独立产物分支，action 在临时目录初始化发布提交，普通 push 可能因 non-fast-forward 失败。

`gradlew.bat compileJava --console=plain` 与 `git diff --check` 均通过；没有运行测试或客户端。MCEdit `.schematic` 的真实读写、WorldEdit 与 DollanFuture transformer 共存、含水存档生命周期仍需要客户端验证；Sponge `.schem` side-state 仍未实现。因此当前是编译通过但待实机验收的差异，不能标记为实机验收完成。

### 用户提供的客户端日志

检查 `run/client/logs/latest.log`（2026-12-08 22:53 的日志）后，确认该次客户端**未能启动至游戏初始化**，不能作为功能验收：

- 主失败为 `NoClassDefFoundError: net/minecraft/block/properties/PropertyBool`，底层 `LinkageError` 明确指出同名类已由 `app` 加载，随后 `LaunchClassLoader` 又尝试加载，属于开发启动 classpath/classloader 冲突。当前日志不足以指出具体是哪一条启动参数或依赖把 Minecraft 类提前放进 app classloader。
- 运行 JVM 是 Java 25；`debug.log` 显示多个 Waterlogged mixin 类为 class version 69，而当前 Mixin 0.8.7 配置只支持到 Java 17 的 class version 61。需要统一运行/编译字节码与 Mixin 支持范围；该兼容告警与上面的类加载器异常是两个独立问题。
- Mixin 配置从开发目录加载时报告“不在 jar 中”以及空 refmap 警告；随后日志仍开始应用 mixin，因此现有证据不足以将其定为此次启动失败的根因。
- 日志显示只在 `run/client/mods` 搜索可选模组目录，没有 WorldEdit 类加载或 transformer 命中记录；这次日志没有验证 WorldEdit 适配。

该日志由用户提供，本次没有启动客户端。根据 Outlands 的运行环境要求，Java 25 仍作为 Gradle/runtime toolchain；主模块、API 与测试字节码目标改为 Java 17，以匹配 Mixin 0.8.7 支持的 class version。`compileJava` 通过，主模块 Mixin 类和 API 类均检查为 major version 61。日志里的 `PropertyBool` 错误本身是双 classloader 冲突；Java 字节码版本修正后是否消除此冲突仍需客户端复验。若仍出现，应检查开发启动 classpath 中哪个来源提前加载 Minecraft 类，不能把版本修正当作已证实的完整修复。

### 第二份客户端日志与 classloader 隔离修正

用户于 2026-12-09 提供的新 `latest.log` 仍在 `BlockGrass` 初始化时出现相同的 `PropertyBool` loader constraint violation。此次没有再出现 Java 25 class version 69 的 Mixin 警告，说明字节码目标调整消除了版本不匹配，但没有解决重复加载本身。

静态检查 `runClient --dry-run` 的启动 classpath 时发现，`api project(':api')` 会把独立 API 开发 jar 放进 Foundation bootstrap 的主进程 classpath；而日志显示 Foundation 的 `LaunchClassLoader` 也负责加载 Minecraft 类。现已将 API 依赖改为 `compileOnly`，并新增 `stageApiForClientRun`，在 `preRunClient` 前将 API 开发 jar 放入 `run/client/mods`，使它作为游戏模组类路径加载，不再作为 bootstrap classpath 条目。dry-run 确认 API jar 已从主进程 classpath 消失；暂存文件为 `run/client/mods/waterlogged-api-dev.jar`。这项调整是针对日志证据的隔离修正，仍须下一份启动日志确认 PropertyBool 冲突是否消失。

另将 `WaterloggedMixinConfigPlugin.getRefMapperConfig()` 的空字符串改为 `null`。原返回值对应日志中的 `Invalid REFMAP JSON in :`；Mixins API 对 `null` 的约定是使用默认 refmap 处理。

`compileJava`、API 暂存任务与 `runClient --dry-run` 均通过；dry-run 没有启动客户端。未完成启动和游戏内验证，不能宣称 PropertyBool 问题已经最终解决。

### 第三份客户端日志与 API 类可见性修正

用户于 2026-12-09 03:27 提供的日志显示，错误已从 `PropertyBool` loader constraint violation 变为 `NoClassDefFoundError: dev/xy177/waterlogged/api/WaterloggedApi`，发生在 `WaterloggedBlockApi.<clinit>`。这表明独立 API jar 虽被放进 `run/client/mods`，但没有作为可供该加载器使用的库加入类路径。

现改为将 API 项目整个 `build/classes/java/main` 输出目录暂存到 Foundation 日志已确认会加载的 Waterlogged `build/classes/java/main` 目录；暂存逻辑不依赖具体包名前缀。独立 API jar 继续留在 Foundation bootstrap classpath 之外，旧的 `run/client/mods/waterlogged-api-dev.jar` 暂存文件已移除。`stageApiClassesForClientRun` 和 `compileJava` 通过，`WaterloggedApi.class` 已出现在主 mod 类目录且为 major version 61；`runClient --dry-run` 确认 bootstrap classpath 不含 API jar，且暂存任务位于预启动任务之前。

本次仍未启动客户端。新错误的直接缺类路径已补齐，是否恢复启动并且不再触发 `PropertyBool` 冲突，要由下一份实际启动日志确认。后续包名与发布坐标迁移见本报告末尾。

## Package namespace and Maven publication migration

The project namespace and published coordinates have moved to `dev.dollanith`; mod authors are listed as `DollanITH` first, with `xy177` retained for original implementation credit. `LICENSE_FFD` and links to the original Farmers-Future-Delight repository remain unchanged. The WorldEdit dependency group `dev.xy177.worldedit` also remains unchanged because it identifies an external artifact, not Waterlogged's package.

The Pages workflow now stages both `dev.dollanith:waterlogged` (remapped main mod jar and sources) and `dev.dollanith.waterlogged:waterlogged-api` (API jar and sources) into the same Maven repository. `publishAllPublicationsToPagesRepository :api:publishAllPublicationsToPagesRepository` completed locally, and both coordinates have POM, jar, and sources jar artifacts in `build/gh-pages`. The workflow config now publishes both; actual GitHub Pages deployment was not run.

## Default waterlogged state and WorldEdit verifier failures

The user-provided client log reports blocks appearing as `waterlogged=true` immediately after placement, and repeated `VerifyError: Expecting a stackmap frame at branch target 214` from WorldEdit's `ForgeWorld.setBlock`.

In Minecraft 1.12.2, vanilla `PropertyBool.getAllowedValues()` lists `true` before `false`, while `BlockStateContainer.getBaseState()` returns the first state combination. The injected universal property therefore made eligible block defaults wet. `WaterloggedApi.UNIVERSAL_WATERLOGGED` now uses a `PropertyBool` subclass whose iteration order is `false`, then `true`, keeping default states dry. The `ItemBlock` hook still wets a block only when the target position contains a permitted source fluid.

The WorldEdit transformer had added an `IFEQ` branch to `ForgeWorld.setBlock` while only recomputing max stack size, leaving the injected branch without a stackmap frame. It now saves the return boolean, calls a boolean-aware bridge overload with no injected branch, and restores the return value.

`compileJava` and both local Pages Maven publications passed after these changes; the refreshed main mod artifact embeds the dry-default API implementation. No client was started, so dry placement and the transformed `ForgeWorld.setBlock` path still need runtime confirmation.
