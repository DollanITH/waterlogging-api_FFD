package dev.dollanith.waterlogged.mixin;

import dev.dollanith.waterlogged.client.model.WaterloggedFluidTint;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.color.BlockColors;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keep contained water biome-tinted as water instead of inheriting the host block's tint. */
@Mixin(BlockColors.class)
public abstract class BlockColorsMixin {
    @Inject(method = "colorMultiplier", at = @At("HEAD"), cancellable = true)
    private void waterlogged$fluidTint(IBlockState state, IBlockAccess world, BlockPos pos,
            int tintIndex, CallbackInfoReturnable<Integer> result) {
        if (WaterloggedFluidTint.isWaterQuad(state, tintIndex)) {
            result.setReturnValue(WaterloggedFluidTint.color(world, pos));
        }
    }
}