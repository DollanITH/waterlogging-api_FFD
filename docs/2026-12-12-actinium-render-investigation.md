# Actinium 含水渲染：进行中

## 已修改

- 针对本地 Actinium beta 0.1.1 的 `FarmersFutureDelightCompat.usesWaterIdentity` 添加可选 Mixin：仅在 Waterlogged 模型输出水、且宿主本身不使用半透明层时，进入 Actinium 的水材质通道。
- 对 Actinium `VintageBlockRenderer.resolveShaderBlockId` 的这类水面改用原版水方块和 metadata 0，使光影包按水而不是宿主解析方块 ID。其他流体和透明宿主不在此改动范围内。

## 验证和限制

- 用 `E:\mdk\waterlogged\.gradle` 缓存及 JBR 25 离线 `compileJava` 成功；后续 `runClient` 也重新编译了代码。
- 临时将本地 Actinium beta 0.1.1 加入客户端后，fresh `runClient` 日志显示 Actinium 初始化和 15 个模组加载；启动日志另有 FutureMC 模型缺失和 OpenGL 1280 错误。临时测试 JAR 已移除。
- 没有进入世界验证 Actinium 区块编译时 Mixin 的应用和水面材质，亦无光影包画面验证。透明宿主与水面分离、按宿主模型裁剪水面、闪烁根因和无模型宿主的 Actinium 路径尚未解决。
- 未执行要求的放水、保存、退出、重进、F3、破坏、空桶收集和客户端/服务端日志完整序列。本项修复尚未完成，不能以编译或客户端启动代替验收。
## 后续修订

2026-12-13 已补充非模型宿主的 Actinium 模型调用转接及静止水扩散筛选修正，见 [后续记录](2026-12-13-actinium-fluid-routing-and-spread.md)。该修订仍待用户手动启动客户端验证。
