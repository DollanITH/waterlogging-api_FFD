# 邻近含水方块刷新修复

## 修改

空桶通过 `setDryState` 清除宿主后，除了通知邻居并安排普通流体 tick，还会对六方向相邻的含水宿主直接执行一次服务端 `WaterloggedPlantFluid.updateTick`。这样不会依赖宿主方块自身的 `Block.updateTick` 是否被调度链路正确转发到含水流体逻辑；宿主和两份独立流体记录仍在清除完成后才触发刷新。

## 验证

使用 `E:\mdk\waterlogged\.gradle` 执行 `gradlew.bat compileJava --offline --no-daemon --console=plain`，通过。尚未进行本次修改后的全新客户端空桶操作截图验证，因此游戏内液面刷新仍需实测。
