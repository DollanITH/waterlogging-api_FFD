# Waterlogged

面向 Minecraft 1.12.2 / Forge 的独立含水与流体行为模组。本项目使用 Project Outlands 的 Mixin/Unimined 构建环境，不包含 Farmer's Future Delight 的农作物、世界生成或高度扩展内容。

## 工作方式

1.12.2 的方块状态受状态容器约束。Waterlogged 在方块创建状态容器时，为支持的方块追加共享的 `waterlogged` 属性；流体进入后由服务端同时保存宿主状态、流体状态和流体类型。区块加载时先恢复宿主的含水状态，再恢复流体记录。客户端只接收同步后的状态并渲染。

普通方块通常可使用模组注入的共享属性。特殊方块也可以实现 `IWaterloggableBlock`、注册 `WaterloggedApi.Adapter`，或在配置中列入额外含水方块。含水状态不会只依靠方块元数据保存；Waterlogged 使用区块附加数据记录宿主和流体，因此集成方块时应通过 API 查询世界位置的状态，不要自行从 metadata 推断。

当前 Waterlogged API 没有提供可直接继承的抽象方块基类。若模组需要统一基类，可在自己的模组中创建一个实现 `IWaterloggableBlock` 的基类，再由具体方块继承。普通方块仍需在自己的状态容器中保留原有属性，并加入共享的含水属性。

## 接入 Waterlogged API

### 依赖

Waterlogged 主模组必须作为运行时依赖安装。第三方模组只在编译期依赖 API，不要把 API 类打入自己的 jar。

~~~gradle
repositories {
    maven {
        name = 'WaterloggedAPI'
        url = 'https://dollanith.github.io/waterlogging-api_FFD/'
    }
}

dependencies {
    // Unimined / Outlands
    modCompileOnly 'dev.dollanith.waterlogged:waterlogged-api:0.1.5-beta'
}
~~~

ForgeGradle 项目应使用对应插件提供的映射依赖写法，例如 `compileOnly fg.deobf(...)`。API 坐标、映射和 Minecraft 版本应与目标环境一致。更多发布及坐标信息见 [Waterlogged API 文档](docs/waterlogged-api.md)。

### 实现含水状态接口

对自己编写的方块，可把状态逻辑放进模组自有基类。具体方块负责把共享属性加入状态容器；基类负责读写状态。下面的示例省略了方块自己的朝向、metadata 和注册代码。

~~~java
public abstract class ModWaterloggableBlockBase extends Block
        implements IWaterloggableBlock {
    protected static final PropertyBool WATERLOGGED =
            WaterloggedApi.universalWaterloggedProperty();

    protected ModWaterloggableBlockBase(Material material) {
        super(material);
    }

    @Override
    public boolean isWaterloggedState(IBlockState state) {
        return supportsWaterlogging(state)
                && state.getValue(WATERLOGGED);
    }

    @Override
    public IBlockState setWaterloggedState(IBlockState state, boolean waterlogged) {
        if (!supportsWaterlogging(state)) {
            return null;
        }
        return state.withProperty(WATERLOGGED, waterlogged);
    }

    @Override
    public boolean supportsWaterlogging(IBlockState state) {
        return state != null
                && state.getBlock() == this
                && state.getPropertyKeys().contains(WATERLOGGED);
    }
}
~~~

每个具体方块的状态容器都要保留自身属性，并加入同一个共享属性实例：

~~~java
@Override
protected BlockStateContainer createBlockState() {
    return new BlockStateContainer(this, FACING, VARIANT, WATERLOGGED);
}
~~~

`universalWaterloggedProperty()` 返回 Waterlogged 运行时使用的同一个 `PropertyBool`。不要另建一个同名 `PropertyBool` 来代替它。共享属性先列出 `false`，新方块的基础状态因此为干态。`setWaterloggedState` 返回 `null` 表示这个状态不支持含水；它不表示“干态”。例如双层台阶可以在 `supportsWaterlogging` 中拒绝含水。

### 使用 Waterlogged 自动注入的属性

Waterlogged 会在状态容器构造期间为内置类型追加共享属性，包括单层台阶、楼梯、栅栏、墙、玻璃板、活板门、梯子、告示牌、箱子、树叶、铁轨和末影箱。当前运行时也覆盖所有 `BlockSlab` 单层台阶；即使它使用自定义的 `half` 属性，Waterlogged 也会保留原状态属性并尝试追加 `waterlogged`。

其他模组自定义的方块类型可在方块实例化之前注册：

~~~java
static {
    WaterloggedApi.registerUniversalWaterloggableBlock(MyBlock.class);
}

public static final Block MY_BLOCK = new MyBlock();
~~~

`BlockStateContainer` 在方块构造时创建，所以注册必须先于静态方块字段，而且按具体运行时方块类精确匹配；若一个基类有多个子类，每个实际注册的类都应单独注册。若方块状态容器自己维护含水属性，属性名称为 `waterlogged` 且类型是 `PropertyBool`，运行时也能识别该属性。容器已有同名属性时，运行时会保留它而不再追加共享属性；若同名属性不是 `PropertyBool`，请实现 `IWaterloggableBlock` 或注册适配器。实现接口可明确控制可含水状态，并可避免对自定义属性布局作假设。

### 使用自定义含水属性适配器

若方块已有不同名称或不同类型的含水标记，可注册 `WaterloggedApi.Adapter`，无需替换其状态布局。适配器应只匹配目标方块；不匹配的状态必须返回 `false` 或 `null`。

~~~java
private static final WaterloggedApi.Adapter ADAPTER =
        new WaterloggedApi.Adapter() {
    @Override
    public boolean matches(IBlockState state) {
        return state != null && state.getBlock() == ModBlocks.CUSTOM_BLOCK;
    }

    @Override
    public boolean isWaterlogged(IBlockState state) {
        return matches(state) && state.getValue(ModBlocks.SOAKED);
    }

    @Override
    public IBlockState withWaterlogged(IBlockState state, boolean wet) {
        if (!matches(state)) {
            return null;
        }
        return state.withProperty(ModBlocks.SOAKED, wet);
    }
};

// 可在 Waterlogged 安装 provider 前注册；API 会暂存并在运行时安装后转交。
WaterloggedApi.registerAdapter(ADAPTER);
~~~

不要对所有 `BlockSlab` 或所有 `Block` 使用宽泛匹配。适配器会参与状态读写、流体放置和区块恢复；过宽的匹配可能把不兼容的状态当成含水方块。

### 读取和设置状态

集成代码可以通过以下 API 查询状态：

~~~java
boolean wetInWorld = WaterloggedApi.isWaterlogged(world, pos);
Fluid fluid = WaterloggedApi.getContainedFluid(world, pos);
boolean containsWater = WaterloggedApi.containsWater(world, pos);
IBlockState wetView = WaterloggedApi.withWaterlogged(state, true);
~~~

`withWaterlogged` 只返回带有含水标记的方块状态。它不会单独创建或持久化流体记录。正常的流体扩散、桶交互、方块放置、区块保存和区块加载由 Waterlogged 运行时处理。需要读取实际世界状态时，使用带有 `world, pos` 参数的查询；不要只看客户端渲染状态或 metadata。

`waterloggingAdditionalBlocks` 是没有可用状态标记时的配置兜底。此类方块使用区块侧记录标记含水，方块自身的 `IBlockState` 不会出现 `waterlogged=true`。

## 自定义渲染

Waterlogged 会把原状态中的所有已列出属性复制到扩展渲染状态，再加入流体高度、可见面和流体类型等未列出属性。自定义渲染器需要在扩展状态入口调用 API：

~~~java
@Override
public IBlockState getExtendedState(IBlockState state, IBlockAccess world, BlockPos pos) {
    return WaterloggedApi.getExtendedState(state, world, pos);
}
~~~

如果方块使用自己的 `ExtendedBlockState`，其未列出属性列表应包含：

~~~java
WaterloggedApi.extendedProperties()
~~~

然后把渲染状态传给模型。自定义模型必须实际绘制扩展状态中提供的流体面；只创建 `waterlogged` 状态属性并不会自动改变自定义 TESR 或模型的绘制逻辑。不要在客户端创建或保存流体记录，也不要通过渲染代码把干宿主改回含水宿主。

## 配置

配置文件由 Forge 管理，通常位于 `config/waterlogged.cfg`。设置也可在“模组 → Waterlogged → 配置”中编辑。多人游戏以服务端策略为准；客户端会收到服务端含水规则。

| 配置项 | 默认值 | 说明 |
| --- | --- | --- |
| `waterloggingMode` | `AUTO` | `AUTO` 检测到 Fluidlogged API 时让位；`ENABLED` 始终启用 Waterlogged；`DISABLED` 关闭含水功能。 |
| `fluidloggingScope` | `WATER` | `WATER` 仅允许原版水；`ALL_FLUIDS` 允许所有注册流体；`WHITELIST` 只允许列表内流体；`BLACKLIST` 允许除列表外的流体。 |
| `fluidloggingFluidList` | 空列表 | `WHITELIST` / `BLACKLIST` 使用的流体注册名；也接受对应的流体方块注册名。 |
| `waterloggingAdditionalBlocks` | 空列表 | 可额外含水的方块注册名；用于没有通用状态属性或适配器的方块，流体记录保存在区块侧数据中。 |

例如，要允许模组流体并把一个自定义方块加入额外列表：

~~~text
S:waterloggingMode=AUTO
S:fluidloggingScope=WHITELIST
S:fluidloggingFluidList <
    minecraft:water
    examplemod:brine
>
S:waterloggingAdditionalBlocks <
    examplemod:plant_pot
>
~~~

`waterloggingMode=DISABLED` 会停用含水交互和流体行为。已创建的 `BlockStateContainer` 仍可能保留 `waterlogged` 属性，因为状态容器是在方块构造时建立的。服务器管理员应在世界运行前确认模式和允许流体列表；不要用 `AUTO` 与另一个已启用的 Fluidlogged API 同时管理同一批方块。

## 持久化、交互和测试

服务端会把宿主含水状态、实际流体等级和流体类型一起保存到区块数据。区块加载时先恢复宿主状态，再恢复流体记录。流体耗尽、吸收、桶收集和破坏含水宿主时，运行时会同步清除配对记录，避免干方块留下残余流体数据。集成模组不应自行写入这些内部记录。

每次新增含水集成或改动流体行为后，在测试世界按顺序验证：放入水、保存并退出、重新进入、检查 F3 状态、破坏宿主、用空桶收集，并检查服务端和客户端日志。编译成功或客户端启动成功本身不能替代这组验证。不要直接拿现有存档做首轮测试。

## 构建

需要 JDK 25。Windows 的 gradlew.bat 默认把 GRADLE_USER_HOME 设为 E:/mdk/waterlogged/.gradle，已设置的同名环境变量优先。Gradle wrapper 从腾讯镜像下载 9.8.2；MCP 映射从 JSDU 镜像获取。

~~~powershell
.\gradlew.bat build --console=plain
~~~

当前项目版本由 gradle.properties 中的 mod_version 控制，当前为 **0.1.5-beta**。发布 jar 为 `build/libs/waterlogged-0.1.5-beta.jar`，开发映射 jar 带有 `-dev` 后缀。

## 来源与许可

水浸 API、流体状态存储、同步、渲染模型和流体更新逻辑改编自 `xy177/Farmers-Future-Delight` 的提交 `bd0b45045edbdbe07a2e98e93c564c47796381c9`。原项目的 MIT 许可见 LICENSE_FFD。本工程代码使用 MIT 许可，见 LICENSE。