package dev.dollanith.waterlogged.mixin.actinium;

import dev.dollanith.waterlogged.common.block.WaterloggedPlantFluid;
import net.minecraftforge.common.property.IExtendedBlockState;
import dev.dollanith.waterlogged.client.model.WaterloggedPlantBakedModel;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.util.BlockRenderLayer;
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
            at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private static void waterlogged$waterIdentity(IBlockState state, IBakedModel model,
            BlockRenderLayer layer, CallbackInfoReturnable<Boolean> result) {
        if (!result.getReturnValue() && state != null && model instanceof WaterloggedPlantBakedModel
                && layer == BlockRenderLayer.TRANSLUCENT
                && state.getBlock().getRenderLayer() != BlockRenderLayer.TRANSLUCENT
                && state instanceof IExtendedBlockState
                && ((IExtendedBlockState) state).getUnlistedNames().contains(WaterloggedPlantFluid.CONTAINED_FLUID)
                && "water".equals(((IExtendedBlockState) state).getValue(WaterloggedPlantFluid.CONTAINED_FLUID))) {
            result.setReturnValue(true);
        }
    }
}