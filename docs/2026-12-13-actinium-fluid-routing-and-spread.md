# Actinium 含水渲染与双水源生成规则

状态：代码与离线构建完成，等待用户手动启动客户端验收。尚未完成实机验收。

## 已交付修改

- ActiniumFluidModelMixin 将 WaterloggedPlantBakedModel 的额外模型渲染调用，在 Actinium 快速区块渲染路径可用时转接到其区块渲染器，保留区块访问、渲染层和优化标记。配置插件检查 Actinium 路由类，未安装时不加载该兼容 Mixin。此前水材质身份与光影方块 ID 修正继续保留。
- 用户确认规则：至少有两个相邻静止水源，干宿主才可变成含水水源。当前按同高度的四个水平方向计数；真实原版水源和已有含水水源均可计数，非源流水不计数，完整阻挡连接面的邻居不计数。
- 干宿主放置和邻居变化时检查条件并安排 tick；服务端执行 tick 时再次检查两水源条件及 Forge 水源生成事件，然后调用 setContainedFluid。客户端不执行生成。
- 恢复 canFlowInto 对可含水宿主的阻挡，防止单个水源的流水被逐个升级为永久水源。已经被旧版本错误填水的宿主不会自动排干，以免删除合法含水状态。

## 根因与生命周期检查

Actinium 仅包装原版分发器内的模型调用点；Waterlogged 注入方法自行调用 BlockModelRenderer，绕过包装而写入原版顶点。仅修正材质身份未覆盖这条路径，因此增加模型渲染转接。实际光影结果仍待新画面确认。

此前放行 canFlowInto 后，placeFlow 将流入干宿主的非源流水写成等级 0 的永久水源，导致新宿主继续供水并连锁造水。该放行已撤回，双水源生成走独立的服务端宿主更新路径。

已复查 setContainedFluid、recordContainedFluid、FFDStoredFluidStates 的 put/remove/save/reload、FFDFluidloggedData、runBlockTick 及破坏替换路径。setContainedFluid 延后通知，先写 wet host，再记录等级 0 流体状态及类型，最后通知并安排 tick；存储记录包含 Wet/HostState/State，remove 同时清理等级和类型记录。加载恢复宿主与记录，不将普通原版水当作新块重建。本次不修改存储格式、网络包或客户端破坏逻辑。

## 验证结果

- 离线 Gradle build 成功，当前 Java 25 工具链、Java 17 目标字节码，缓存 E:/mdk/waterlogged/.gradle。
- 最新日志：build/actinium-fix-build.log；BUILD SUCCESSFUL in 18s；11 actionable tasks: 4 executed, 7 up-to-date。
- test 和 api:test 均为 NO-SOURCE，没有自动化行为测试。
- git diff --check 通过，仅有已有文件的换行转换提示。
- 产物：build/libs/waterlogged-0.1.2-beta.jar。

## 待用户手动验证

用户要求自行启动客户端，助手未启动或操作游戏。构建成功不代表游戏行为或视觉修复已通过。

1. 使用新放置的干宿主验证：仅一个相邻水源不自动含水；两个开放连接的水平水源可生成含水水源；一个水源加一格流水不满足条件；被完整碰撞面隔开的水源不计数。
2. 执行完整生命周期：放水、保存、退出、重进、F3 检查 waterlogged 状态、破坏宿主、空桶收水，检查服务端与客户端日志和残留水。桶操作测试应移除周围两水源条件，避免正常再生成干扰判断。
3. 启用 Actinium 和 ComplementaryShaders_v4.3，对照普通水与含水告示牌，检查颜色、反射、视角变化闪烁和穿模，并检查新 Mixin 是否实际应用。
4. 无 Actinium 的启动兼容性仍待验证；OptiFine 未测试。透明宿主混合材质及所有几何闪烁场景未完成视觉验收。