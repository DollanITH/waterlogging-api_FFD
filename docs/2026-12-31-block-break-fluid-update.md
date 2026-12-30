# 含水方块破坏后的流体更新

## 用户场景及原因

用户截图中中央是未含水的 DollanFuture 下半石台阶，旁边水池由原版木台阶、原版石台阶和 DollanFuture 石台阶组成，另一个缺口是空气。用户通过破坏台阶触发更新。先前仅修复桶取水后的更新，不能覆盖本次操作，原有报告的测试结论只适用于桶取水场景。

只读复制手动测试存档到独立 SpongeForge 实例后，确认中央台阶四周都有连通的含水水源，双水源条件成立。破坏邻接台阶后，候选 1 仍未使中央宿主重新检查。方块破坏路径需要在成功写入并清理流体记录后，显式安排原位置和各邻居的含水及普通液体更新。

## 修改

WaterloggedBlockApi 增加破坏后的邻居流体调度，玩家破坏含水方块时使用该入口。BlockMixin 在玩家成功破坏方块后安排更新，涵盖干挡水方块。SpongeWorldServerMixin 在 Sponge 追踪的 destroyBlock 成功返回后安排更新，同时保留原有事件和方块写入处理。此前桶取水后的自身检查也保留。

## 验证

使用 Java 25、`GRADLE_USER_HOME=E:/mdk/waterlogged/.gradle`，离线执行 `compileJava check remapJar`，包括运行包映射校验，全部通过。候选运行包 SHA256 为 `40a96177c79f819f5adada1c95c5ef8c2b822cfff8e9d3c8848ef462022e6095`，尚未发布。

隔离测试使用用户手动测试存档的副本、SpongeForge 和独立桌面客户端。模拟玩家破坏邻接含水台阶后，中央由干变湿，服务端两份流体记录和客户端含水状态一致。截图 `E:/mdk/.gradle/integration-tests/dollanfuture-private-20261230/client/screenshots/snapshot-break-v3.png` 已检查，中央无干缺口、右侧空气中有水流。状态记录在 `E:/mdk/.gradle/integration-tests/dollanfuture-private-20261230/evidence/break-flow-v3.json`。

补充检查干挡水方块的玩家破坏和 Sponge destroyBlock 路径，空气位置均收到 level 1 水流。破坏含水宿主后保留水源并清理宿主流体记录，桶取水后的双水源回填仍通过，见 `E:/mdk/.gradle/integration-tests/dollanfuture-private-20261230/evidence/break-flow-v3-additional.json`。

重新执行放水、保存、关闭、重启、检查服务端和客户端含水、破坏宿主、用空桶取水及检查客户端状态，均通过，见 `E:/mdk/.gradle/integration-tests/dollanfuture-private-20261230/evidence/break-flow-v3-lifecycle.json`。

测试结束后独立自动化进程已退出，测试模组已从客户端和服务端 mods 移出并归档，独立服务端世界配置已恢复。手动测试存档未经自动化修改。候选已同步到手动测试环境，服务端和客户端已启动，等待手动验收。未提交或发布。

