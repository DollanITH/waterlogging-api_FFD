package dev.dollanith.waterlogged.mixin;

import dev.dollanith.waterlogged.common.block.WaterloggedPlantFluid;
import net.minecraft.block.BlockSponge;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Extends vanilla sponge absorption to water stored inside waterlogged hosts. */
@Mixin(BlockSponge.class)
public abstract class BlockSpongeMixin {
    @Inject(method = "tryAbsorb", at = @At("HEAD"), cancellable = true)
    private void waterlogged$absorbBoth(World world, BlockPos origin, IBlockState state,
                                              CallbackInfo callback) {
        if (world.isRemote) return;
        IBlockState live = world.getBlockState(origin);
        if (state.getValue(BlockSponge.WET) || live.getBlock() != Blocks.SPONGE
                || live.getValue(BlockSponge.WET)) {
            callback.cancel();
            return;
        }
        // The combined scan removes both fluid forms before vanilla can erase
        // ordinary water cells that connect the sponge to contained water.
        if (WaterloggedPlantFluid.absorbWaterAtSponge(world, origin)) {
            callback.cancel();
        }
    }
}