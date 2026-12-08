# 空桶收取含水方块后仍显示水的审查

日期：2026-12-09

## 发现

空桶的 `RightClickBlock` 路径会调用 `WaterloggedBlockApi.setDryState`。该方法先把宿主切换为干状态，再通过 `FFDStoredFluidStates.remove` 一并删除流体等级记录和流体类型记录；客户端也会触发方块渲染更新。源码中的直接收水流程因此具备一次点击清理状态的路径。

问题在随后执行的旧流体 tick：宿主变干不会撤销已经排队的 tick，而 `WaterloggedBlockApi.runBlockTick` 原先会在任何方块 tick 结束后，对干宿主调用 `tryFormWaterSource`。只要宿主下方有支撑、两侧有可连通的水源，这个旧 tick 就会重新把宿主设为含水状态。`onNeighborChanged` 和水流目标处理也保留了同一自动成源路径。这与历史审查中记录的“空桶收水后禁止干宿主自动回填”不一致，能解释特定水源布局下第一次收水后水又出现、需要再次右键的现象。

## 修改

- 删除干宿主在排队 tick、邻居变化和流动目标处理中的自动双水源成源路径，避免空桶清除后由旧 tick 再次恢复含水状态。
- 保留水流扩散直接进入可含水宿主的 `setContainedFluid` 路径；该路径仍写入宿主含水状态及两份流体记录。
- 未改动桶交互事件与 `setDryState` 的数据清理逻辑。

## 验证

- 静态检查确认 `tryFormWaterSource` / `canFormWaterSource` 的自动成源调用已移除，流动进入可含水宿主的直接写入路径仍在。
- `git diff --check` 未报告空白错误；输出中的 CRLF 提示来自工作区其他既有改动。
- 未运行测试、编译或客户端。用户提供的 `run/client/logs/latest.log` 只有客户端启动、集成服务器加入和退出记录，没有空桶交互记录，不能作为一次点击行为的实机验证。客户端验证仍需在用户允许后进行。
