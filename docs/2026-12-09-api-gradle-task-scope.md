# API 子项目 Gradle 任务范围

日期：2026-12-09

## 修改

`api` 子项目需要 Unimined 提供 Minecraft/Outlands 映射和 `remapJar`，但它只是独立 API 库，不需要启动客户端或服务端。Unimined 的 `runs.off` 会关闭该子项目的运行配置，同时保留编译、jar 和重映射任务。

已在 `api/build.gradle` 的 `unimined.minecraft` 配置中设置 `runs { off = true }`。根项目配置未改动。

## 验证

- 执行 `gradlew.bat :api:tasks --all --console=plain`。
- API 任务列表仍包含 `compileJava`、`jar`、`remapJar`；未列出 `runClient`、`runServer` 或 `preRunClient`。
- 未启动客户端或服务端。
