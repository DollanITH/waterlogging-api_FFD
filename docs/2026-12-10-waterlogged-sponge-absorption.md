# 海绵漏收含水宿主中的水

日期：2026-12-10

## 现象

用户报告：含水方块上方有海绵时倒入水，海绵会变湿，但含水方块仍保留水，随后出现与活版门假水相同的残留现象。

## 原因与修正

根因是写入顺序形成了反向竞态：`WaterloggedBlockApi.setContainedFluid` 原先先用 `World#setBlockState` 写湿宿主并同步通知邻居，之后才写 `FFDStoredFluidStates` 和 `FFDFluidloggedData`。海绵在该通知中运行 `tryAbsorb` 时，宿主的 `waterlogged=true` 已可见；`getContainedFluid` 会把这个尚无 side-state 的湿宿主按原版水处理。海绵于是先把宿主改干，但外层调用返回后仍继续写入两份流体记录，留下干宿主对应的残留记录。之前增加的通知后扫描无法修正它，因为扫描时宿主已经是干态。

现在该路径先以延迟通知标志写入湿宿主，再写好两份流体记录，最后调用 `World#markAndNotifyBlock` 按调用者原始 flags 执行客户端、邻居、比较器和观察者更新。海绵第一次看到湿宿主时，宿主和流体记录已经一致；吸收时 `setDryState` 会清除含水属性以及两份记录。提交后仍保留一次相邻海绵扫描，覆盖没有邻居通知的调用路径。

配置的额外宿主通过 `WaterloggedBucketHandler.tryExtraFluidBucket` 直接写 side-state；它已在扫描海绵前完成记录写入，吸收成功时跳过流体刻度与额外邻居通知。`BlockSpongeMixin` 在原版 `tryAbsorb` 的 `TAIL` 扩展吸收，因此可在原版吸水完成后处理含水宿主。

## 验证

- `gradlew.bat compileJava --rerun-tasks --console=plain`：通过。
- `git diff --check`：通过。
- 按用户此前“先不运行客户端”的要求，本轮未启动客户端；“上方海绵 + 含水宿主 + 倒水”的实际吸收、海绵状态和 F3 结果仍需游戏内复测。现有 `latest.log` 只有启动与退出信息，没有这次交互的诊断记录，不能作为修复验收。
