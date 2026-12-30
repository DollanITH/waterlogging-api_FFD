# 含水楼梯覆盖后水面缺失修复

## 根因与修改

独立 Outlands 0.14.0 客户端与 SpongeForge 7.5.0 测试服务端复现了上方放置干楼梯后水面缺口。原模型在 UP 面列表保留 1 个水面，但 shouldSideBeRendered 返回 false，原版模型渲染器因整块邻居遮挡丢弃了水腔内部的面。

WaterloggedPlantBakedModel 将流体面统一经 side=null 提交，保留 createWaterQuads 的水位、细分水腔、邻面分段与内部侧面可见性判断。COMBINED 与 FLUID_ONLY 两条路径使用相同规则，宿主面继续使用原模型。方向面不再重复提交流体。

用户提供的本地 26.3-Fabric.jar 中 FluidRenderer 字节码也按流体高度及邻接遮挡形状处理水面可见性。当前修复针对 1.12.2 整块 face bucket 的额外裁剪。

## 构建与隔离验证

Waterlogged 缓存为 E:/mdk/waterlogged/.gradle，DollanFuture 缓存为 E:/mdk/.gradle。两项目均先执行 compileJava，再执行 check 与映射构建。Waterlogged 21 项单元测试通过。DollanFuture 首次独立工作目录缺少 tmp，创建该 E 盘目录后重跑成功。

独立测试根目录为 E:/mdk/.gradle/integration-tests/dollanfuture-private-20261230，客户端运行于 DollanPrivateRegression 桌面。用户手动测试实例未替换或重启。

6 组渲染实测通过，包含空气、下半楼梯、完整方块、下半台阶、上半台阶和上半楼梯。每组一般面列表均输出 3 个流体面，FLUID_ONLY 方向面计数为 0。覆盖时 UP 可见性仍为 false，水面保持完整。

证据位于该独立测试根目录的 evidence/render-baseline-diagnostic.json、evidence/render-regression-results.json、evidence/render-build-manifest.json、evidence/render-runtime-entry-diff.json。截图位于 client/screenshots/render-day-before-covered.png 与 render-day-after-covered.png。

测试发现 Forge 保留按版本名提取的旧内嵌依赖。已归档独立实例两端旧副本，重新提取后逐字节核对 runtime 与构建产物一致。外层 JAR 单独替换不能保证同版本的已提取依赖刷新。

## 发布边界

本轮渲染修复使用本地 0.1.8-beta 候选包验证。公开 Maven 中已发布的 0.1.8-beta 保持原内容。后续公开发布应使用新版本并同步处理源码提交。当前源码仍为未提交改动。

Actinium、OptiFine 与光影渲染路径尚未覆盖本轮实机回归。

## 完整回归结果

同一修复构建通过双源凹槽真实右键放水、5 类宿主水桶扩散、39 项权限/开关/翻页/撤权/重进组合，以及放水、保存、双端退出重启、F3 状态、破坏宿主、空桶取普通水和完整宿主含水取水。服务端 wet 位和两份独立流体记录及客户端状态断言全部通过。

完整日志为 evidence/render-full-regression.log，各阶段见 render-basin-regression.log、render-bucket-flow.log、render-matrix-run.log、render-fluid-lifecycle.log。独立实例已在验证后关闭。

## 最后版本与源码核查

2026-12-31 本机时间复查 GitHub API 与公开 Maven。Waterlogged master 仍为 526eed63886611cbaca932ff1d1ae364feb2a0e0，提交时间 2026-12-18，HEAD 的 mod_version 为 0.1.6-beta。gh-pages 为 3dbe13b0bf2f5fc3017e6379f5ba826ce223d39d，2026-12-30 发布 0.1.8-beta。公开 metadata 仅列出 0.1.6-beta 和 0.1.8-beta。0.1.7-beta 是前轮 Outlands profile 的本地验证版本，未公开发布。

因此用户观察正确，master 尚未包含这轮兼容修复，Maven 已含先前未提交工作区构建的 0.1.8-beta。此状态源于延续“暂不提交或推送源码”限制并单独执行 Maven 发布。公开 runtime SHA256 仍为 a88b69553376e8f6d98b39be3f120e973938966b02aad7e74ad3dadd20fee1ac。公开 sources.jar 包含前轮修复源码，尚无本轮 getUnculledWaterQuads 修改。

完整核查记录为 evidence/final-version-source-audit.json。DollanFuture 本地 HEAD 仍为 cd8f9b57ee1cb6d616e40af738573355dafe8b92，其公开 master API 返回 404，远端状态未能用该接口核实。本轮未执行源码提交、推送或远程 Maven 发布。

## 本次源码同步

用户在手动验收环境启动后授权将 Waterlogged 和 DollanFuture 的修复分别提交并推送到各自仓库。本次 Waterlogged 提交包含正式运行包映射校验、Sponge 含水写入和计划刻兼容、客户端状态纠正、双源调度及本报告中的水腔渲染修复。

提交前再次使用项目 E 盘缓存执行 compileJava 和 check，均通过。DollanFuture 的对应检查使用本地 Cleanroom Maven 暂存构建。公开 0.1.8-beta 对应上一轮发布，当前渲染修改仍按本地候选包完成验证，公开产物和 sources.jar 的版本关系见上节核查记录。
