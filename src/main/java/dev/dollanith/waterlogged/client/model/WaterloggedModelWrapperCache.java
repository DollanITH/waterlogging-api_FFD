package dev.dollanith.waterlogged.client.model;

import java.util.IdentityHashMap;
import java.util.Map;

import net.minecraft.client.renderer.block.model.IBakedModel;

/** Shares wrappers for wet-state lookups while leaving dry model registry entries untouched. */
public final class WaterloggedModelWrapperCache {
    private static final Map<IBakedModel, WaterloggedPlantBakedModel> WRAPPERS =
            new IdentityHashMap<>();

    private WaterloggedModelWrapperCache() {}

    public static synchronized IBakedModel wrap(IBakedModel model) {
        if (model == null || model instanceof WaterloggedPlantBakedModel) return model;
        WaterloggedPlantBakedModel wrapper = WRAPPERS.get(model);
        if (wrapper == null) {
            wrapper = new WaterloggedPlantBakedModel(model);
            WRAPPERS.put(model, wrapper);
        }
        return wrapper;
    }

    /** Called at each model bake so old resource-pack models can be released. */
    public static synchronized void clear() {
        WRAPPERS.clear();
    }
}