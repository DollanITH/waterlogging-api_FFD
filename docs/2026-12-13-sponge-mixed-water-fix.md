# 海绵同时吸收普通水与含水宿主

状态：代码修复并生成 JAR，等待用户手动启动客户端验证。没有宣称实机验收完成。

## 问题与原因

用户反馈海绵有时只清除含水宿主里的水，混合区域还需要先把海绵放在普通水附近才会同时清理。检查发现原版 `BlockSponge.tryAbsorb` 先扫描并清除普通水，原来的 Mixin 在方法尾部才扫描含水宿主；普通水先变为空气后，扩展扫描会丢失穿过这些水块的连接路径。另有含水宿主写入后的邻近海绵处理，它只清除含水宿主，却会将海绵设为湿，无法再依靠原版流程清除周围普通水。

## 修改

- 将 BlockSponge Mixin 改为在 `tryAbsorb` 开始时处理。干海绵由统一扫描同时查找原版 `Material.WATER` 与含水宿主内的水；扫描完成后再清除两类水，并取消原版重复扫描。已经湿润的海绵不再继续吸水。
- 普通水按原版方式先改为空气、完成后通知邻居。含水宿主仍调用 `WaterloggedBlockApi.setDryState`，先清理宿主含水状态，再同步删除 `FFDStoredFluidStates` 等级记录和 `FFDFluidloggedData` 类型记录。
- 海绵在宿主清理期间先以无邻居通知的方式标记为湿润，避免宿主状态更新重入海绵吸水；完成后统一播放吸水事件。含水宿主放置、桶操作等触发的邻近海绵路径也复用这次合并扫描。

## 验证

- `compileJava` 成功，离线构建日志为 `build/sponge-absorption-compile.log`。
- `jar` 与重映射成功，日志为 `build/sponge-absorption-jar.log`；产物 `build/libs/waterlogged-0.1.3-beta.jar`。
- 检查产物包含 `BlockSpongeMixin.class`、`WaterloggedPlantFluid.class` 和 `waterlogged.mixin.json`。
- `git diff --check` 通过；只有工作区原有文件换行规范转换提示。没有新增或运行自动化测试。
- 遵循用户手动启动客户端的要求，本次没有运行 `runClient`。

## 待手动验证

1. 用一块干海绵吸收普通水与含水宿主相连的混合区域，确认两类水都清除且海绵变湿；再交换普通水与含水宿主的相对位置验证扫描连通性。
2. 确认已湿海绵不会继续清除后来放入的水。
3. 清理后检查含水宿主的 F3 状态、破坏宿主和空桶收水行为；保存并重进后确认宿主仍为干状态且没有残留独立水记录。
4. 检查客户端和服务端日志中没有 Sponge Mixin、方块状态或区块记录错误。