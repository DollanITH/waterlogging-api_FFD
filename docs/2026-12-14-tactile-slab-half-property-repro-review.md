# 盲道台阶非标准 BlockSlab 状态兼容复核与实现（2026-12-14）

## 背景

Waterlogged 的流体几何代码需要读取 `BlockSlab.HALF`，而第三方单层台阶可能用另一个名为 `half` 的属性保存自身状态。两者取值类型不同，原版属性查找会抛出 `IllegalArgumentException`。兼容目标是在保留宿主原有 `IBlockState` 属性的同时，避免 Waterlogged 自己的几何查询因缺少原版属性崩溃，并继续尝试为该单层台阶添加共享含水标记。

## 实现

- `WaterloggedPlantFluid.getFluidCavityMask` 优先从原版状态映射读取 `BlockSlab.HALF`；原版属性缺失时，读取状态容器内名为 `half` 的属性，从 `IStringSerializable` 或枚举名称判断 top/bottom；无法识别时按 bottom slab 回退。此过程不修改宿主状态。
- 流体侧面与面形状查询先调用第三方方块原有实现；仅在单层 `BlockSlab` 缺少原版 `HALF` 且调用抛出标准 `Cannot get property` 异常时，按半砖朝向回退。其他异常继续抛出。
- 通用属性注入继续覆盖非双层 `BlockSlab`。它保留已有属性并追加共享 `waterlogged` 属性；扩展渲染状态也复制宿主状态中的已列出属性。
- README 增加了接口/自有基类、属性注入、适配器、自定义渲染、区块持久化和配置项说明。
- 模组版本提升到 `0.1.5-beta`。`@Mod` 注解使用固定版本字面值，因为 Blossom 没有替换注解中的版本占位符；生成的 `mcmod.info` 仍从 `gradle.properties` 读取版本。

## 生命周期检查

盲道台阶兼容部分只调整状态几何，不改流体生命周期。源码检查确认，`setContainedFluid` 先设置含水宿主，再记录流体等级状态和流体类型；区块保存/加载会成对恢复这些记录及宿主状态。桶收集、流体耗尽和破坏宿主仍通过既有清理路径移除配对记录。客户端渲染扩展保留宿主属性，不创建或持久化流体。

## 验证

- `gradlew.bat test --tests dev.dollanith.waterlogged.common.block.WaterloggedSlabCompatibilityTest --offline --no-daemon --console=plain`：通过，4 项回归用例覆盖属性保留、上下半空腔、侧面 solidity 和 face shape fallback。
- `gradlew.bat build --offline --no-daemon --console=plain`：`BUILD SUCCESSFUL`；包含测试、jar 和 remapJar 任务。
- 发布 jar：`build/libs/waterlogged-0.1.5-beta.jar`。
- 在新建的 `build/compat-isolated-client-2` 游戏目录启动了开发客户端，FML 加载了 13 个模组。进入新世界时，服务器在 FutureMC 的 BeeNestGenerator 世界生成路径因 Java 25 缺少 `sun.reflect.Reflection` 崩溃；没有进入目标方块验证流程。该崩溃报告由本次隔离运行生成，不是用户提供或用户客户端中的报告。

## 客户端含水标记偶尔变干（2026-12-14）

### 报告与源码判断

聊天截图报告：含水方块有时显示 `waterlogged=false`，对方块右击后恢复；触发条件和复现步骤未知。该现象没有在游戏内复现，不能仅凭截图确认其触发路径。

源码中确认了一个能产生相同表象的客户端同步缺口：区块/方块调色板状态更新经过 `ChunkMixin` 时，客户端也会按宿主变干规则删除本地的含水侧记录；同时 `FFDStoredFluidStates.get` 会因为客户端当前调色板是干态而拒绝该记录。若 vanilla 调色板和 Waterlogged 侧状态包乱序到达，客户端会丢失服务端已经同步的含水显示状态，直到后续状态更新再次同步。

### 修复

- 仅服务端根据方块状态变化自动清除含水侧记录；客户端等待服务端的侧记录移除/区块替换包，不把可能过期的调色板状态当成含水消失的权威信号。
- 服务端仍拒绝与干态宿主冲突的残留记录，避免 stale record 让已干宿主复湿。
- 客户端读取已同步的侧记录时，允许 vanilla 调色板暂时显示干态；客户端只消费服务端同步数据，不创建区块记录或写入持久化数据。玩家破坏方块时，流体替换和持久化仍由服务端执行。

### 地面水坑靠楼梯的角被抬高

用户截图确认固定静水贴图无效，已撤回强制静水和缓存修改。原版 BlockFluidRenderer 通过 BlockFluidRendererMixin 调用共享的 getFluidHeight。旧逻辑把四个采样格上方的含水楼梯视为完整水柱，直接返回 1.0，造成斜对角水面升高。

现在上层含水宿主需要下方同列有水且底部对应象限开放，才能抬高该角。正放楼梯和下半砖的底板会阻断采样。含水模型的顶面隐藏也检查上层底部，流向计算跳过完全封闭的水平面。

本轮离线 remapJar 构建成功，耗时 26 秒。此前测试和客户端记录均早于本轮修改。尚未实机对照水坑四角和保存重载流程。

### 生命周期复核与验证

- 服务端含水放置路径先写入 wet host，再写入 `FFDStoredFluidStates` 中的流体状态/等级和 `FFDFluidloggedData` 中的流体类型；`FFDStoredFluidStates.put` 同步维护类型表。区块加载延后到方块调色板建立后恢复 host 和两类记录。
- 扩散流尽、桶收集、海绵吸收和破坏宿主最终通过配对清理路径移除等级/状态记录和类型记录；普通原版水作为已存在的流体状态保存，不在重载时重建额外水方块。
- 最新 `gradlew.bat build --offline --no-daemon --console=plain`：`BUILD SUCCESSFUL`。10 项测试通过（4 项 slab 兼容、2 项客户端同步策略、4 项水面高度角落判定），0 failures/errors；`remapJar` 产物为 `build/libs/waterlogged-0.1.5-beta.jar`，JAR 内 `mcmod.info` 版本为 `0.1.5-beta`。
- 修复后重新启动 `runClient`，开发客户端进入了游戏世界；随后中断运行会话。未执行“放水、保存退出、重载、检查 F3、破坏宿主、空桶收集”的完整流程：截图没有提供触发条件或目标模组/世界，当前运行环境无法确认对方报告中的具体方块。没有搜索或读取用户客户端目录或用户的崩溃报告。
