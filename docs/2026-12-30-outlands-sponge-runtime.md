# 正式构建与 SpongeForge 实服回归

结果：最新正式构建已在独立 SpongeForge 服务端及独立 Windows 桌面客户端完成回归。无 git commit / push，无远端 Maven 上传。仅使用新测试存档。

## 交付
- Waterlogged：本机源码构建 waterlogged-outlands:0.1.7-beta，正式 SRG 运行产物。
- DollanFuture：正式内嵌该产物，两端加载的主 JAR 与 Gradle 输出逐字节一致，不再事后替换嵌套 JAR。
- Sponge：独立 compat/sponge-outlands 准备工具，仅对已锁定的 SpongeForge LTS 7.5.0 做服务端握手字段描述符适配。其余 JAR 条目保持原样。该修复不是上游 Sponge 通用发行版。
- 管理员用品：已取消 dollanfuture.creative.operator_utilities 自定义节点，直接使用服务端 EntityPlayer.canUseCommandBlock()；保留布尔结果同步、配置开关与重进世界生效。
- 刷怪蛋：取消固定贴图覆盖，使用真实苦力怕刷怪蛋及资源包模型。

## 实测通过
- 原始等级 0 / 1 / 2，服务端通用权限服务默认 / 允许 / 拒绝，管理员开关开 / 关，两页各验证：36 项；额外权限撤销回退与开关重进世界：3 项，共 39 项。标准 LuckPerms 通配授权用于改变原生命令方块判定，未重新引入本模组节点；所有显示预期以服务器原生判定为准。
- 五种干宿主经真实 PlayerInteractionManager.processRightClickBlock 水桶入口注水：木台阶下半、木台阶上半、石台阶、楼梯、栅栏。每例先确认 dry，再确认桶操作 SUCCESS / wet，等待后四周出现 water[level=1]。
- 含水宿主保存、关闭服务端、重启并重连、F3 wet 状态、破坏后保留普通水、原生空桶收集、侧记录清空，服务器与客户端一致。
- 宿主不破坏时直接用空桶取水，宿主变干、两份侧记录清空。
- 翻页、点击和悬停目标一致；隐藏不增加空白页；苦力怕图标 NBT 与截图一致。

## 原因与修复
1. Cleanroom 分类产物是 MCP 开发布局，与此次 Outlands SRG 服务端不匹配；改为源码 Outlands 正式 remap / 发布 / 内嵌链路，保留 Cleanroom 原用途。
2. Sponge WorldServer 与 Chunk bridge 绕开普通包装方法；兼容实际写入入口并保留其事件、掉落、取消及 PhaseTracker 路径，成功后再清理含水记录。
3. Sponge 计划刻 redirect 覆盖原 Waterlogged 入口，使湿宿主只显示水而不扩散；保留其原调用，在实际处理之后补 afterBlockTick。未知形态拒绝静默通过。运行日志确认四处补充调用。

## 环境与边界
- Outlands 0.14.0、Java 25、SpongeForge LTS 7.5.0、LuckPerms 5.3.98、Mod of Mending 1.2.2，两端均包含 Mending。
- 当前独立实例：E:\mdk\.gradle\integration-tests\dollanfuture-private-20261230，服务端端口 25655 / RCON 25656，世界 private_permission_test_only。
- 客户端在 DollanPrivateRegression 桌面，输入桌面始终 Default，从未 SwitchDesktop；不与用户正在操作的窗口共用控制文件。独立测试两端现已关闭。
- 原测试实例的自动控制已停，未重启用户窗口。原客户端后来已有正常 Stopping 日志，原测试服务器仍保留运行。它启动时加载的旧包不会因源代码改变而热更新。
- Waterlogged 既有 Gradle 缓存 E:\mdk\waterlogged\.gradle；DollanFuture 与独立兼容工具缓存 E:\mdk\.gradle。
- 新 Maven 版本仅暂存到源码 build/outlands/gh-pages，未上传；构建需通过 waterloggedRepository 指向该本地仓库。
- 未覆盖所有模组宿主、所有资源包、其它 Sponge / 权限服务版本或正式存档。

## 输入法
原客户端日志表明 Outlands 0.14.0 使用 SDL composition IME，并包含 Windows TSF 焦点管理。此前对该窗口的自动切换确实会打断输入，已停止；仅凭现有日志无法判定后续卡住的具体线程或根因。没有修改输入法设置或 Outlands IME 代码，也没有卡住时的线程转储可供定论。已关闭额外测试实例释放资源。

## 证据
- final-manifest.json：正式构建哈希、精确内嵌与测试汇总。
- matrix-results.json、matrix-run.log：39 项结果与逐项证据路径。
- bucket-material-flow-matrix.json、bucket-flow-run.log：真实水桶五种宿主结果。
- fluid-lifecycle-results.json、fluid-lifecycle-run.log：完整保存重启 / 破坏 / 取水数据。
- desktop-isolation.json：独立桌面和输入桌面验证。
- client/screenshots/：位于本实例根目录下，含 wooden slab 扩散、苦力怕图标、矩阵、F3 与取水截图。
- server-stdout.log、client-stdout.log：最新两端运行日志。
- outlands-ime-bytecode.txt：输入法相关类只读检查记录。
- 构建日志在旧实例 evidence/waterlogged-source-build-check.log、waterlogged-cleanroom-regression.log、sponge-adapter-build.log，以及本实例 evidence/formal-dollanfuture-build.log。

## 构建测试数量

{
  "outlands": {
    "tests": 21,
    "failures": 0,
    "errors": 0
  },
  "cleanroom": {
    "tests": 21,
    "failures": 0,
    "errors": 0
  }
}

## 修复文件清单

### E:\mdk\DollanFuture

- E:\mdk\DollanFuture\build.gradle
- E:\mdk\DollanFuture\src\main\java\com\dollan\future\CreativeInventoryConfig.java
- E:\mdk\DollanFuture\src\main\java\com\dollan\future\CreativePermissionSync.java
- E:\mdk\DollanFuture\src\main\java\com\dollan\future\ModernCreativeOrder.java
- E:\mdk\DollanFuture\src\main\java\com\dollan\future\mixin\client\CreativeTabLayoutMixin.java
- E:\mdk\DollanFuture\src\main\resources\assets\dollanfuture\lang\en_us.lang
- E:\mdk\DollanFuture\src\main\resources\assets\dollanfuture\lang\zh_cn.lang
- E:\mdk\DollanFuture\src\main\resources\assets\dollanfuture\lang\zh_hk.lang
- E:\mdk\DollanFuture\src\main\resources\assets\dollanfuture\lang\zh_tw.lang
- E:\mdk\DollanFuture\src\stateTest\java\com\dollan\future\ModernCreativeOrderTest.java
- E:\mdk\DollanFuture\compat\sponge-outlands\.gitignore
- E:\mdk\DollanFuture\compat\sponge-outlands\README.md
- E:\mdk\DollanFuture\compat\sponge-outlands\build.gradle
- E:\mdk\DollanFuture\compat\sponge-outlands\settings.gradle
- E:\mdk\DollanFuture\compat\sponge-outlands\src\main\java\dev\dollanith\compat\SpongeOutlandsPatch.java
- E:\mdk\DollanFuture\docs\2026-12-30-outlands-runtime-compatibility.md

### E:\mdk\waterlogged\sources

- E:\mdk\waterlogged\sources\api\build-outlands.gradle
- E:\mdk\waterlogged\sources\build-outlands.gradle
- E:\mdk\waterlogged\sources\gradle.properties
- E:\mdk\waterlogged\sources\gradle\scripts\publishing.gradle
- E:\mdk\waterlogged\sources\src\main\java\dev\dollanith\waterlogged\WaterloggedMixinConfigPlugin.java
- E:\mdk\waterlogged\sources\src\main\java\dev\dollanith\waterlogged\WaterloggedMod.java
- E:\mdk\waterlogged\sources\src\main\java\dev\dollanith\waterlogged\api\WaterloggedBlockApi.java
- E:\mdk\waterlogged\sources\src\main\java\dev\dollanith\waterlogged\mixin\ChunkMixin.java
- E:\mdk\waterlogged\sources\src\main\java\dev\dollanith\waterlogged\mixin\WorldMixin.java
- E:\mdk\waterlogged\sources\src\main\resources\waterlogged.mixin.json
- E:\mdk\waterlogged\sources\docs\2026-12-30-outlands-sponge-runtime.md
- E:\mdk\waterlogged\sources\src\buildCheck\java\dev\dollanith\waterlogged\build\VerifyOutlandsJar.java
- E:\mdk\waterlogged\sources\src\main\java\dev\dollanith\waterlogged\common\fluid\WaterloggedWorldHooks.java
- E:\mdk\waterlogged\sources\src\main\java\dev\dollanith\waterlogged\core\SpongeScheduledTickCompatibility.java
- E:\mdk\waterlogged\sources\src\main\java\dev\dollanith\waterlogged\mixin\sponge\SpongeChunkMixin.java
- E:\mdk\waterlogged\sources\src\main\java\dev\dollanith\waterlogged\mixin\sponge\SpongeWorldServerMixin.java
- E:\mdk\waterlogged\sources\src\test\java\dev\dollanith\waterlogged\core\SpongeScheduledTickCompatibilityTest.java

画面限制：独立桌面部分 F3 framebuffer 截图存在文字重影，不能以其判定输入法或字体渲染质量；水状态和扩散同时通过服务端与客户端数据验证。
