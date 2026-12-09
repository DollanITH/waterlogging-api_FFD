# Waterlogged 配置文件与游戏内 GUI

日期：2026-12-10

## 已交付

- 保留 `waterlogging` 分类和现有四个配置键，旧配置不会因新增界面而迁移或丢失。
- 为 `waterloggingMode` 和 `fluidloggingScope` 增加合法值约束，GUI 显示选择项；白名单/黑名单流体和额外含水方块保持为可编辑列表。
- 将 Forge 配置工厂接入 Mod Options，入口为“Mods > Waterlogged > Config”。中英文资源分别提供标题、分类名和字段名；属性说明及 `waterlogged.cfg` 注释说明可填的注册名和每种规则的用途。
- Forge 配置变更事件会保存文件并刷新 WaterloggedConfig 的运行时字段。多人游戏中服务端规则仍是权威策略，GUI 和配置文件已说明这一点。
- 更新当前 `run/client/config/waterlogged.cfg` 的注释；列表内容和设置值保持原样。

## 修改文件

- `src/main/java/dev/dollanith/waterlogged/common/WaterloggedConfig.java`
- `src/main/java/dev/dollanith/waterlogged/client/gui/WaterloggedGuiFactory.java`
- `src/main/java/dev/dollanith/waterlogged/client/gui/WaterloggedConfigEvents.java`
- `src/main/java/dev/dollanith/waterlogged/WaterloggedMod.java`
- `src/main/java/dev/dollanith/waterlogged/proxy/ClientProxy.java`
- `src/main/resources/assets/waterlogged/lang/zh_cn.lang`
- `src/main/resources/assets/waterlogged/lang/en_us.lang`
- `run/client/config/waterlogged.cfg`

## 验证

- `gradlew.bat compileJava --rerun-tasks --console=plain`：通过，主模组和 API 编译成功。
- `git diff --check`：通过。
- 没有启动客户端；游戏内 Mod Options 入口、列表编辑、保存后应用需要下一次客户端运行时确认。
