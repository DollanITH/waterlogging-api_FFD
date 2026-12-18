package dev.dollanith.waterlogged;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Map;
import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;
import dev.dollanith.waterlogged.core.WaterloggedWorldEditTransformer;

@IFMLLoadingPlugin.Name("Waterlogged Coremod")
@IFMLLoadingPlugin.MCVersion("1.12.2")
/** Loader-neutral coremod entry point with a required Foundation WorldEdit transformer. */
public final class WaterloggedLoadingPlugin implements IFMLLoadingPlugin {
    private static final String[] WORLDEDIT_TARGETS = {
            "com.sk89q.worldedit.function.block.ExtentBlockCopy",
            "com/sk89q/worldedit/function/block/ExtentBlockCopy",
            "com.sk89q.worldedit.extent.clipboard.io.SchematicWriter",
            "com/sk89q/worldedit/extent/clipboard/io/SchematicWriter",
            "com.sk89q.worldedit.extent.clipboard.io.SchematicReader",
            "com/sk89q/worldedit/extent/clipboard/io/SchematicReader",
            "com.sk89q.worldedit.forge.ForgeWorld",
            "com/sk89q/worldedit/forge/ForgeWorld"
    };

    static {
        registerFoundationTransformer();
    }

    private static void registerFoundationTransformer() {
        try {
            ClassLoader loader = WaterloggedLoadingPlugin.class.getClassLoader();
            Class<?> delegate = Class.forName(
                    "top.outlands.foundation.TransformerDelegate", false, loader);
            Class<?> transformerType = Class.forName(
                    "top.outlands.foundation.IExplicitTransformer", false, loader);
            Object transformer = Proxy.newProxyInstance(transformerType.getClassLoader(),
                    new Class<?>[] {transformerType}, (proxy, method, arguments) -> {
                        if ("transform".equals(method.getName())
                                && arguments != null && arguments.length == 1
                                && arguments[0] instanceof byte[]) {
                            return WaterloggedWorldEditTransformer.transform(
                                    (byte[]) arguments[0]);
                        }
                        if ("getPriority".equals(method.getName())) return Integer.valueOf(0);
                        if ("toString".equals(method.getName()))
                            return "WaterloggedWorldEditTransformer";
                        if ("hashCode".equals(method.getName()))
                            return Integer.valueOf(System.identityHashCode(proxy));
                        if ("equals".equals(method.getName()))
                            return Boolean.valueOf(proxy == arguments[0]);
                        throw new UnsupportedOperationException(method.toString());
                    });
            Method register = delegate.getMethod("registerExplicitTransformer",
                    transformerType, String[].class);
            register.invoke(null, new Object[] {transformer, WORLDEDIT_TARGETS});
            System.out.println("[Waterlogged] Registered mandatory Foundation WorldEdit transformer");
        } catch (ClassNotFoundException error) {
            throw new IllegalStateException(
                    "Waterlogged requires Foundation TransformerDelegate for WorldEdit integration", error);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
            throw new IllegalStateException(
                    "Waterlogged could not register the required Foundation WorldEdit transformer", error);
        }
    }

    @Override public String[] getASMTransformerClass() {
        // Both supported loaders use Foundation's explicit transformer path.
        // There is no Forge fallback because that would leave WorldEdit behavior
        // dependent on which loader happened to discover the coremod first.
        return new String[0];
    }
    @Override public String getModContainerClass() { return null; }
    @Override public String getSetupClass() { return null; }
    @Override public void injectData(Map<String, Object> data) {}
    @Override public String getAccessTransformerClass() { return null; }
}
