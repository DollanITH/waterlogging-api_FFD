# 含水告示牌流体渲染修复

日期：2026-12-11

## 原因

截图中的 F3 显示告示牌 `waterlogged: true`，确认客户端实际状态视图为含水；截图本身不能证明服务端持久化结果。Minecraft 1.12.2 的告示牌继承 `BlockContainer`，渲染类型为 `INVISIBLE`。区块编译器 `RenderChunk.rebuildChunk` 检查的是方块默认状态的渲染类型，发现 `INVISIBLE` 就跳过分发器；分发器自身也会跳过该类型。告示牌本体随后由独立的牌子实体渲染器绘制，所以普通方块模型中的透明水层没有机会渲染。

用户第二张截图确认首版补丁没有修复。首版只拦截分发器，遗漏了区块编译器的提前跳过；而且原版 `BlockFluidRenderer.renderFluid` 会将传入状态的方块强制转换为 `BlockLiquid`，不能直接传入告示牌宿主状态。以上两点均已对照当前 Outlands 2026.11.14 缓存字节码确认。

## 修改

- 新增客户端 `RenderChunkMixin`，让可含水且为 `INVISIBLE` 的宿主进入透明层并通过默认状态渲染类型的跳过检查。只在该调用点调整判断，不改方块自身渲染类型。
- `BlockRendererDispatcherMixin` 按坐标查询真实含水状态，复用 `WaterloggedPlantBakedModel` 新增的仅流体模式，绘制水面和流体侧面。该模式不绘制占位模型；资源重载时清除缓存。
- 普通模型方块继续使用现有模型模式。补丁均为客户端渲染逻辑；服务端扩散、区块持久化、拆除和收桶逻辑没有修改。
- 原版 `BlockSign` 及其子类已在通用含水支持范围内，模组沿用该基类的告示牌可以接收扩散水。自定义告示牌类可在方块实例创建前调用 `WaterloggedApi.registerUniversalWaterloggableBlock`，或将注册名加入 `waterloggingAdditionalBlocks`。

## 验证

- 第二版 `gradlew.bat compileJava --console=plain`：通过。
- `git diff --check`：通过。
- `runClient` 到达主菜单，客户端未在启动阶段报告新 mixin 错误。两次尝试加载测试世界 `CodexSignFluidTest` 时，集成服务器都在 FutureMC `BeeNestGenerator` 生成树木时因 JDK 25 缺少 `sun.reflect.Reflection` 崩溃。项目的 Unimined 插件要求 JDK 25，无法用 JDK 17 启动 Gradle 任务绕过该问题。
- 桌面自动化未能重新捕获客户端窗口，因此没有完成放水、保存退出、重载检查 F3、拆除告示牌、空桶收水和检查客户端/服务端日志的连续游戏内流程。
- 用户随后手动测试并报告通过。所附截图中目标方块是 `minecraft:wall_sign`，F3 显示 `waterlogged: true`，墙牌两侧能看到水面；这确认了本次修复的渲染问题。

- 用户手动测试确认墙牌渲染通过；本轮没有继续操作客户端。截图没有覆盖保存重载、拆除告示牌或空桶收水。

**状态：**首版由用户截图判定未修复；第二版已补齐区块入口并改为仅流体模型。编译和用户的墙牌渲染测试均通过；完整含水生命周期未在本轮验证。
