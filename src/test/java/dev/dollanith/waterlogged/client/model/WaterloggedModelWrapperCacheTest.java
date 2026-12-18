package dev.dollanith.waterlogged.client.model;

import java.lang.reflect.Proxy;

import net.minecraft.client.renderer.block.model.IBakedModel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaterloggedModelWrapperCacheTest {
    @BeforeEach
    void clearWrappers() {
        WaterloggedModelWrapperCache.clear();
    }

    @Test
    void returnsOriginalModelInsideTheWaterloggedWrapper() {
        IBakedModel dryModel = model();

        IBakedModel wrapped = WaterloggedModelWrapperCache.wrap(dryModel);

        assertTrue(wrapped instanceof WaterloggedPlantBakedModel);
        assertSame(dryModel, ((WaterloggedPlantBakedModel) wrapped).getPlantModel());
    }

    @Test
    void reusesWrapperForRepeatedWetStateLookups() {
        IBakedModel dryModel = model();

        IBakedModel first = WaterloggedModelWrapperCache.wrap(dryModel);
        IBakedModel second = WaterloggedModelWrapperCache.wrap(dryModel);

        assertSame(first, second);
    }

    @Test
    void clearsOldModelsWhenTheResourceManagerRebakesModels() {
        IBakedModel dryModel = model();
        IBakedModel first = WaterloggedModelWrapperCache.wrap(dryModel);

        WaterloggedModelWrapperCache.clear();
        IBakedModel second = WaterloggedModelWrapperCache.wrap(dryModel);

        assertNotSame(first, second);
    }

    @Test
    void doesNotWrapAnAlreadyWrappedModelAgain() {
        IBakedModel wrapped = WaterloggedModelWrapperCache.wrap(model());

        assertSame(wrapped, WaterloggedModelWrapperCache.wrap(wrapped));
    }

    private static IBakedModel model() {
        return (IBakedModel) Proxy.newProxyInstance(IBakedModel.class.getClassLoader(),
                new Class<?>[] {IBakedModel.class}, (proxy, method, args) -> null);
    }
}