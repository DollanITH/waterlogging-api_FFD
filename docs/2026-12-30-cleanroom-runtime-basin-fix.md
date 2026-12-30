# 0.1.8-beta：Cleanroom 工程正式重映射及凹槽含水回归

## 用户场景与原因

用户在 DollanFuture 石楼梯围合的 2×2 凹槽中放入两份对角水源，另两格不生成；对凹槽重复右键后 F3 变干，手动更新后恢复。

读取 2026-12-13-actinium-fluid-routing-and-spread.md 的既定规则：单源流水不得把干宿主连锁升级为永久源；两个水平静止源、连接面开放时可在干宿主生成含水源。此次没有把 canFlowInto 的所有干宿主放行。

精确复现发现两个独立问题：
1. Sponge 交互纠正包使用旧版方块元数据，无法携带所有含水状态。客户端收到纠正后楼梯变 dry，但服务端及 side-state 仍为 wet；长期运行时早已超过旧的 20 tick 重放窗口，因此要等手动更新才恢复。修复在客户端 Chunk palette 写入完成后，仅依据已有服务端湿记录修正同一宿主的 wet 位，不创建流体或不同方块；权威删除记录仍能清除湿状态。
2. 两个干格的 hasTwoAdjacentWaterSources=true，连接面均开放，手动触发 afterBlockTick 即可生成。问题在 Sponge 延迟跟踪写入后邻居调度没有到达该宿主。修复在 setContainedFluid 完成宿主和两份 side-state 写入后，明确为相邻候选安排检查；仍在实际 tick 时复查双源与 Forge 事件。另补 Sponge WorldServer 的 neighborChanged 入口。

## 正式产物

使用原有 Cleanroom 工程和原生 remapJar，不再依赖 Outlands profile 重新构建全部类。

- dev.dollanith:waterlogged-cleanroom:0.1.8-beta:cleanroom：保持原 MCP Cleanroom 布局。
- dev.dollanith:waterlogged-cleanroom:0.1.8-beta:runtime：同一 Cleanroom 编译后的 SRG 运行产物，供 DollanFuture / Outlands 内嵌。
- 同坐标源码产物继续发布。
- verifyRuntimeJar 对最终 SRG 类、getEyeHeight Shadow、优先级、refmap 和加载元数据检查，接入 check 与本地发布任务。
- 保留旧版本，发布新版本，不覆盖 0.1.6-beta。

构建缓存 E:\mdk\waterlogged\.gradle，命令：

```powershell
$env:GRADLE_USER_HOME='E:\mdk\waterlogged\.gradle'
Remove-Item Env:\WATERLOGGED_PROFILE -ErrorAction SilentlyContinue
.\gradlew.bat compileJava check publishCleanroomPublicationToPagesRepository --offline --console=plain
```

DollanFuture 内嵌依赖已改到 runtime 分类，缓存 E:\mdk\.gradle。远端验证前使用 waterloggedRepository 指向 build/cleanroom/gh-pages 暂存 Maven，测试端直接复制 Gradle JAR，没有事后改包。

## 隔离实机证据

E:\mdk\.gradle\integration-tests\dollanfuture-private-20261230\evidence：
- basin-before-fix.json：精确复现右键后客户端 false / 服务端 true，以及两个干格不生成。
- basin-geometry-diagnostic.log、basin-force-tick-diagnostic.log：双源、开放面与手动 tick 对比。
- basin-after-fix.json、basin-after-fix-run.log：单源不连锁、第二源补齐四格、再次右键凹槽后双端仍湿。
- release-regression.log：发布前完整回归汇总。
- bucket-flow-release.log：五种干宿主真实水桶入口及扩散。
- matrix-results.json：命令方块原生授权、显示开关与翻页检查。
- fluid-lifecycle-release.log：保存关闭、重启重连、破坏后普通水、空桶取水和两份侧记录清除。
- maven-publication-plan.json / maven-publication-result.json：发布目标、旧版本保留、产物 SHA256 和 Maven 分支提交。

独立测试服务端 127.0.0.1:25655，客户端在独立 Windows 桌面，用户正在使用的原测试实例未被自动操作、重启或换包。

发布目标仅为用户指定 Maven https://dollanith.github.io/waterlogging-api_FFD/ 。Maven 分支为二进制发布生成提交；源代码分支及 DollanFuture 均不提交、不推送。

## 发布结果

Maven 0.1.8-beta 已发布到用户指定仓库，产物分支提交 3dbe13b0bf2f5fc3017e6379f5ba826ce223d39d；公开 runtime / cleanroom / sources / POM 已逐字节匹配本地暂存，公开 Maven metadata 同时保留 0.1.6-beta 和 0.1.8-beta。源码分支 HEAD 未改变。独立测试两端已关闭，用户手动实例未换包或重启。
