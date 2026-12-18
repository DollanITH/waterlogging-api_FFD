# Waterlogged Cleanroom 反向移植准备

日期 2026-12-17

## 目标

以 Cleanroom 0.6.13-alpha 及更早版本为目标。默认开发配置使用当前已有运行记录的 Cleanroom 0.6.11-alpha。该版本符合范围，0.6.13-alpha 的本地运行依赖尚未核验。

## 已准备的变更

- 默认构建切换到 `xyz.wagyourtail.unimined` 1.4.37-kappa 的 Cleanroom 配置，使用 `crl.dev.mixin`，Cleanroom 和 API 构建输出分别放在 `build/cleanroom` 与 `build/cleanroom/api`。
- 原 Outlands 构建配置保存在 `build-outlands.gradle` 和 `api/build-outlands.gradle`，输出隔离到 `build/outlands`。当前 wrapper 不接受 `-c` / `-b` 或对应长选项，因此 `settings.gradle` 按 `WATERLOGGED_PROFILE=outlands` 切换构建脚本和插件源。Cleanroom 默认构建不设置该环境变量。
- `WaterloggedLoadingPlugin` 移除了对 Outlands 类型的静态链接。检测到 Foundation 时，运行时反射桥接仍尝试注册 Outlands 显式 WorldEdit transformer。没有该 API 时，插件通过标准 FML `IClassTransformer` 注册 WorldEdit 字节码转换器。
- Cleanroom 构建不再调用 Outlands 专属 `jarMetadata` DSL，改为生成标准 `mcmod.info`。`MixinConfigs`、`FMLCorePlugin` 和 `FMLCorePluginContainsFMLMod` 写入 manifest。启用 Access Transformer 时也会将配置文件名写入标准 `FMLAT` manifest 项。
- 新增 `CleanroomMaven` 源，并把 Dollan WorldEdit 坐标限定到其实际 Maven 源，避免该私有构件落入通用镜像解析。
- 对照 Depths 的同版 Unimined 配置与本机已有 Cleanroom 构件后，增加项目自己的本地 Maven 解析路径。`com.cleanroommc:cleanroom` 的已缓存元数据与发行文件暂存于 `run/local-maven`，`net.minecraft` 映射构件从 Waterlogged 专属 Gradle 缓存解析。API 子项目也增加了 MCP 映射仓库声明。
- `run/local-maven` 被 Git 忽略，因此当前绕过 502 的 Cleanroom 文件只在这台工作区可用。全新检出若上游仍返回 502，需要重新从本地 Gradle 缓存暂存这些文件，或等待 Maven 恢复。
- 通用方块模型不再在 ModelBakeEvent 中全局包装。干态状态直接使用模型注册表中的原模型，含水状态在 BlockModelShapesMixin 中按需取得缓存包装。显式注册的模型仍保留烘焙包装。新增缓存回归测试，覆盖原模型身份、重复查询、模型重烘焙清缓存和避免重复包装。
- Cleanroom 资源处理阶段把生成的标准 `mcmod.info` 覆盖到 Blossom 输出文件，避免重复资源项冲突，并保留 Outlands 构建的原模板。

## 验证

- `git diff --check` 通过。
- 先前解析 Cleanroom 构件时遇到 `maven.cleanroommc.com` 转向 `nexus.jsdu.cn` 后返回 HTTP 502。参考其他项目缓存后，在 Waterlogged 自己的 Gradle 用户目录和 `run/local-maven` 建立专属本地解析路径，成功绕过该请求。没有更换 Waterlogged 的 Gradle 用户目录。
- 默认 Cleanroom `help` 成功。Cleanroom `test --offline` 成功，API 和主源码均编译，16 项测试全部通过，失败、错误和跳过均为 0。
- Cleanroom `jar --offline` 成功。最终构件为 `build/cleanroom/libs/waterlogged-0.1.5-beta.jar`，SHA-256 为 `BFBC97012B742B051499BA85538480501C20DF57D91FCEFB6AAB36D8FF193004`。JAR 检查确认含 `MixinConfigs`、`FMLCorePlugin`、`FMLCorePluginContainsFMLMod` 清单项，以及 Mixin 配置、coremod 入口、模型缓存类、API 类和 `mcmod.info`。
- 另以 `$env:WATERLOGGED_PROFILE='outlands'` 验证备用 Outlands 配置。离线 `test` 通过 16 项测试，输出隔离到 `build/outlands`。
- 所有 Gradle 任务均使用 `E:\mdk\waterlogged\.gradle`，没有使用 `C:\.gradle`。没有启动客户端。

## 尚未完成

- 新 JAR 尚未在游戏中启动。仍需用同一 SHA-256 构件对照 Cleanroom 与 Outlands 的渲染和 Mixin/coremod 加载情况。
- 这次移植准备处理了启动、构建和按需模型包装。Kirino GL 下的紫黑方块问题尚未实测确认已解决。`waterlogged=false/true` 映射、完整放置/保存/重载/破坏/空桶生命周期，以及服务器行为仍需游戏内验证。
- `WaterloggedConfig` 仍默认使用 `AUTO`，检测到 Fluidlogged API 时会关闭 Waterlogged 的含水逻辑。本次没有改变两套流体系统的状态读写策略。若目标 Cleanroom 实例同时安装 Fluidlogged API，需要先确定唯一状态权威，再验证流动和区块持久化生命周期。
- Outlands 反射桥接和标准 FML transformer 路径通过 Outlands 编译检查，但尚未在两种加载器下运行验证。相同 JAR 的双加载器渲染对照仍未执行。

## 关键文件

- [Cleanroom 构建](../build.gradle)
- [Cleanroom API 构建](../api/build.gradle)
- [Outlands 备用构建](../build-outlands.gradle)
- [Outlands API 备用构建](../api/build-outlands.gradle)
- [Cleanroom coremod 入口](../src/main/java/dev/dollanith/waterlogged/WaterloggedLoadingPlugin.java)
- [通用 WorldEdit transformer](../src/main/java/dev/dollanith/waterlogged/core/WaterloggedWorldEditTransformer.java)
