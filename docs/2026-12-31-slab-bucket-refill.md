# 含水台阶取水后的重新填充

## 问题与修复

SpongeForge 隔离服务端复现 3×3 DollanFuture 下半石台阶水池。中央台阶取水后，四周四个含水台阶均为水源，连接面开放，`hasTwoAdjacentWaterSources` 为 true，但中央持续为 `waterlogged=false`。取水时只通知和安排周围方块更新，没有明确安排被清空的宿主自身重新检查。

`WaterloggedBlockApi.refreshAdjacentFluidUpdates` 在邻居更新结束后，通过服务端 `afterNeighborChanged` 对清空的宿主安排正常的条件检查和延迟 tick。宿主状态和两份流体记录仍先清除，随后才安排更新。

## 验证

Waterlogged 使用 Java 25、`GRADLE_USER_HOME=E:/mdk/waterlogged/.gradle`，离线执行 `compileJava check remapJar`，全部通过。候选 SRG 运行包 SHA-256 为 `12645355fe73735d60363ab0f0053cc7bcabe5afbad5811d37ebc1be870e41a7`，仅供本机隔离测试，公开 0.1.9-beta 未改写。

SpongeForge 独立服务端测试中央取水后，四周含水水源使台阶重新含水，并同时恢复 level 0 流体与类型记录。只有一个邻接水源且其他方向封闭时，台阶保持干燥，两份记录为空。详细结果在 `E:/mdk/.gradle/integration-tests/dollanfuture-private-20261230/evidence/slab-refill-regression.json`。

独立桌面客户端生存模式实际右键取水后，空桶变为水桶，服务端和客户端均重新显示含水，截图 `E:/mdk/.gradle/integration-tests/dollanfuture-private-20261230/client/screenshots/slab-survival-after.png`。客户端截图已人工检查，中央水面连续。数据在 `E:/mdk/.gradle/integration-tests/dollanfuture-private-20261230/evidence/slab-refill-survival.json`。

在独立 SpongeForge 服务端与客户端完成放水、保存、关闭、重进、检查服务端和客户端含水状态、破坏宿主、使用空桶收水、复核客户端状态。结果见 `E:/mdk/.gradle/integration-tests/dollanfuture-private-20261230/evidence/slab-refill-lifecycle.json`。

独立自动化客户端和服务端已关闭，其测试模组已移出两端 mods 并归档到隔离目录的 `runtime-archive/slab-refill-automation`。本次候选修复尚未同步到手动验收环境、发布或提交。
