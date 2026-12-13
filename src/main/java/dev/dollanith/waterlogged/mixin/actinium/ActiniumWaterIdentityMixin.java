package dev.dollanith.waterlogged.mixin.actinium;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.util.BlockRenderLayer;
import dev.dollanith.waterlogged.client.model.WaterloggedPlantBakedModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Teach Actinium's existing fluid material path about this mod's water-only pass. */
@Pseudo
@Mixin(targets = "com.dhj.actinium.compat.farmersfuturedelight.FarmersFutureDelightCompat", remap = false)
public abstract class ActiniumWaterIdentityMixin {
    @Inject(method = "usesWaterIdentity(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/client/renderer/block/model/IBakedModel;Lnet/minecraft/util/BlockRenderLayer;)Z",
            at = @At("RETURN"), cancellable = true, remap = false, require = 1)
    private static void waterlogged$waterIdentity(IBlockState state, IBakedModel model,
            BlockRenderLayer layer, CallbackInfoReturnable<Boolean> result) {
        if (state == null || !(model instanceof WaterloggedPlantBakedModel)
                || layer != BlockRenderLayer.TRANSLUCENT) return;

        WaterloggedPlantBakedModel waterloggedModel = (WaterloggedPlantBakedModel) model;
        if (waterloggedModel.isHostOnly()) {
            // Actinium's compatibility check sees the host's waterlogged property;
            // do not let that make the host geometry inherit water shader identity.
            result.setReturnValue(false);
        } else if (waterloggedModel.isFluidOnly()
                || state.getBlock().getRenderLayer() != BlockRenderLayer.TRANSLUCENT) {
            // Only override Actinium when the extended state explicitly identifies
            // its contained fluid. A missing extension is unknown, not evidence
            // that Actinium's existing water identity should be cleared.
            Boolean waterIdentity = waterloggedModel.waterFluidIdentity(state);
            if (waterIdentity != null) result.setReturnValue(waterIdentity);
        }
    }
}
