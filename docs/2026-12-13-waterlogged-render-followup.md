# Actinium 含水渲染再次修正（2026-12-13）

状态：代码修正，待用户手动启动客户端验收。上一版三态判定未修复截图中的普通楼梯。

## 已确认的原因与修改

- Actinium 的 VintageBlockRenderer.renderBlock 快速地形入口绕过 BlockModelRenderer。旧拆分补丁只覆盖后者，因此普通模型方块仍以 COMBINED 模型进入快速渲染，无法触发仅对 FLUID_ONLY 生效的水材质身份判定。
- 新增 ActiniumTerrainFluidModelMixin，在快速入口取实际状态和扩展状态，将含液体模型拆成流体专用与宿主专用调用。preparedModel 非空时直接放行，避免 renderModel 回调 renderBlock 时递归拆分。透明宿主仍单独绘制。
- 普通水模型独立进入水材质和 shader block alias 路径；宿主专用模型继续明确禁用水身份。原有 BlockModelRenderer 桥接保留以覆盖非模型宿主的额外渲染调用。
- 修正先前报告中关于 overlay 的错误：本地 BlockFluidRenderer 字节码在 1388–1440 选择 water_flow 或 water_overlay，然后只提交所选贴图的侧面。现改成每侧只输出一张所选贴图，去掉两张完全共面的半透明侧面。

## 边界与待验收

本轮修改限于客户端模型路由和侧面提交，不改写服务端流体记录。截图中疑似越界或闪烁不能由一张静态图片确认成因；已修复的共面重复面是明确的闪烁来源，水面位移及楼梯边界仍须实机观察。没有证据证明所有视觉问题已经消除。

用户要求手动启动客户端，本轮未启动 runClient。需检查开启同一光影后普通水与楼梯含水的材质是否一致、镜头移动时侧面是否闪烁，以及水是否越过楼梯所在单元格的外边界。完整放水、保存退出、重进、F3、破坏宿主、空桶取水与双端日志流程仍待实机记录，不能以构建替代验收。OptiFine 未验证。

## 构建记录

首次编译因 ActiniumBlockAccess 的可选 IFluidStateProvider 父接口不在编译路径而失败。通过标准 IBlockAccess 接口调用 getWorldType，避免要求缺失的可选依赖；复建成功（26 秒），使用系统 JDK 25。执行 build -x test -x :api:test --offline --no-daemon --console=plain，测试任务排除，未运行。git diff --check 通过。产物为 build/libs/waterlogged-0.1.4-beta-dev.jar，已确认包含新增的 ActiniumTerrainFluidModelMixin。
## 07:47 客户端反馈后的修订

此前日志确认 CleanMix 已应用地形、着色器及水身份注入。握手 0.1.0 来自 WaterloggedMod 注解，不能证明使用了旧包。此前推荐的 dev.jar 为 MCP 开发包，发布包应使用 build/libs/waterlogged-0.1.4-beta.jar，javap 已确认 SRG 方法名。

补齐 VintageBlockRenderer.renderModel 预传组合模型的拆分，合并两次渲染的返回值。水身份用于解析水方块及零元数据，首次输出 Actinium contained water 和 shaderId。ComplementaryShaders_v4.3.zip 的 block.properties 将水映射至 8。楼梯与半砖按开放象限及上下半部裁剪，形状写入缓存键。未改服务端保存、恢复、扩散、取水和海绵逻辑。

离线 build 成功，耗时 19 秒，两项 test 均为 NO-SOURCE。临时 build/Check.java 提取裁剪逻辑并替代 Minecraft 类型，在固定水位和所有邻面开放条件下通过 40 种楼梯组合与 2 种半砖组合的面数、顶点范围、UV 范围、面朝向及开放区域中心检查。git diff --check 通过。尚未验证真实模型状态、光影顶点处理与移动镜头闪烁。按用户要求未启动客户端，前述完整实机流程与新日志待验证。

## 最新截图：楼梯水腔侧面缺面

- 红圈处的侧面缺口有两处裁剪错误：分段网格没有生成开放水腔贴着楼梯实体象限的内侧面；同时 `isSideSolid` 的整面布尔结果会把楼梯外沿仍开放的半格一起裁掉。
- 现为每个开放半格检查四周：相邻半格仍是水腔时保持连通；相邻半格是楼梯实体时补生成 `water_overlay` 内侧面。楼梯和半砖的外沿以半格轮廓为准；完整实体宿主仍使用 `isSideSolid` 整面遮挡。
- 同时为下半部水腔补上其上边界水面，避免水腔顶盖因“方块上方有水”条件被误删。
- `remapJar --offline --no-daemon --console=plain` 成功，18 秒，使用系统 JDK 25；未运行测试任务。`git diff --check` 通过。刷新产物为 `build/libs/waterlogged-0.1.4-beta.jar`（185,683 字节，SHA-256 `A7FD2EDF35F2C71E3F70D771C378387D212224A26E0E14C19CA59D4399E9B812`）。
- 按用户要求未启动客户端；需手动用 Actinium 和相同光影检查红圈楼梯内沿、水侧贴图及移动镜头表现。静态构建不能证明视觉验收完成，OptiFine 仍未验证。
