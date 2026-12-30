package dev.dollanith.waterlogged.mixin;

import dev.dollanith.waterlogged.common.block.WaterloggedPlantFluid;
import dev.dollanith.waterlogged.api.WaterloggedBlockApi;
import dev.dollanith.waterlogged.common.fluid.FFDStoredFluidStates;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Apply after Sponge's priority-1000 overwrite so both state callbacks survive.
@Mixin(value = Chunk.class, priority = 1100)
public abstract class ChunkMixin {
    @Inject(method = "setBlockState",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/block/Block;onBlockAdded(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;)V",
                    shift = At.Shift.AFTER))
    private void waterlogged$onBlockAdded(BlockPos pos, IBlockState next,
            CallbackInfoReturnable<IBlockState> result) {
        Chunk chunk = (Chunk) (Object) this;
        WaterloggedPlantFluid.onBlockAdded(chunk.getWorld(), pos, next.getBlock());
    }

    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void waterlogged$stateChanged(BlockPos pos, IBlockState next,
            CallbackInfoReturnable<IBlockState> result) {
        Chunk chunk = (Chunk) (Object) this;
        IBlockState old = result.getReturnValue();
        IBlockState actual = chunk.getBlockState(pos);
        FFDStoredFluidStates.changed(old, chunk, pos, actual);
        if (old != null && !chunk.getWorld().isRemote
                && !WaterloggedBlockApi.isInternalStateWrite()
                && actual.getBlock() == old.getBlock()
                && !old.equals(actual)) {
            WaterloggedBlockApi.refreshTrapDoorContainedFluid(chunk.getWorld(), pos, actual);
        }
    }
}
