# 空桶回收后的邻方块流体刷新

日期 2026-12-18

## 交付内容

空桶从含水宿主回收流体后，宿主会先切换到干态，再原子清除 `FFDStoredFluidStates` 和 `FFDFluidloggedData`。两份记录清除后才发送邻居更新，并刷新周围客户端渲染区域。

`WaterloggedBlockApi.refreshAdjacentFluidUpdates` 现在会遍历六个方向。

- 普通水、熔岩和已注册的 Forge 流体方块会安排对应的流体 tick。
- 相邻位置若是另一个含水宿主，则从其独立流体记录取得流体并安排宿主 tick。这样不会因为宿主方块本身不是液体方块而漏掉重算。
- 原有的邻居通知仍保留，用于触发其他方块的响应。

桶回收入口仍统一经过 `WaterloggedBucketHandler` 的 `setDryState` 路径，普通右键方块、液体射线和 Forge `FillBucketEvent` 不再各自维护一套清理逻辑。

## 构建

使用的 Gradle 缓存为 `E:\mdk\waterlogged\.gradle`。

```powershell
$env:GRADLE_USER_HOME='E:\mdk\waterlogged\.gradle'
.\gradlew.bat test cleanroomJar --offline --no-daemon --console=plain
```

结果为 `BUILD SUCCESSFUL`，测试和 Cleanroom 构件任务共 13 个任务，其中 5 个执行，8 个使用最新结果。测试报告包含 12 个测试，失败和错误均为 0，跳过为 0。

构件路径为 [waterlogged-0.1.5-beta-cleanroom.jar](../build/cleanroom/libs-cleanroom/waterlogged-0.1.5-beta-cleanroom.jar)。

- 文件大小 191010 字节
- SHA-256 `3D6647F0256B8FB9763186B15C016A64FF2275A002CA9648BFE251F8907F5CAB`
- 已复制到 `E:\mdk\Depths-Update\depths-update\run\client\mods\waterlogged-0.1.5-beta.jar`
- 替换前构件备份在 `E:\mdk\Depths-Update\depths-update\run\client\mod-backups\waterlogged-0.1.5-beta-before-neighbor-host-refresh-20261218-133021.jar.bak`

## 启动验证

使用 `E:\mdk\.secgradle` 启动了全新的 Depths Update `runClient`，Cleanroom 版本为 `0.6.11-alpha`。日志确认以下入口已经加载。

- Waterlogged Coremod
- Waterlogged 的可选 Outlands WorldEdit transformer
- WorldEdit 的 post-write fluid sync 注入

本次最新客户端日志中没有包含 Waterlogged 的模型错误。仍有 Extra Utilities 2 自身缺失 blockstates 的模型错误，以及 `textures/potions/purging.png` 缺失纹理。这些错误属于 Extra Utilities 2 资源包，与本次改动无关。

## 行为验证边界

用户提供的客户端画面显示回收点周围仍能正常显示水面，说明本次构件能进入实际 Cleanroom 客户端并完成水面渲染。当前日志没有记录每个邻方块的液面等级，画面也没有包含回收前后的 F3 对照，因此相邻流体等级重新计算仍需要在游戏内对同一组方块做一次前后对照。编译、启动和模型加载结果不能替代这个最终行为检查。