package dev.dollanith.waterlogged.mixin.sponge;
import dev.dollanith.waterlogged.api.WaterloggedBlockApi;
import dev.dollanith.waterlogged.common.block.WaterloggedPlantFluid;
import dev.dollanith.waterlogged.common.fluid.FFDStoredFluidStates;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** PhaseTracker writes through the Sponge bridge, not Chunk.setBlockState. */
@Mixin(value = Chunk.class, priority = 1100)
public abstract class SpongeChunkMixin {
    @Inject(method = "bridge$setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/block/state/IBlockState;Lorg/spongepowered/api/world/BlockChangeFlag;)Lnet/minecraft/block/state/IBlockState;",
            at = @At("RETURN"), require = 1, remap = false)
    private void waterlogged$trackedStateChanged(BlockPos pos, IBlockState next, IBlockState previous,
            @Coerce Object flag, CallbackInfoReturnable<IBlockState> result) {
        if (result.getReturnValue() == null) return;
        Chunk chunk = (Chunk) (Object) this;
        IBlockState actual = chunk.getBlockState(pos);
        FFDStoredFluidStates.changed(result.getReturnValue(), chunk, pos, actual);
        if (!chunk.getWorld().isRemote && !WaterloggedBlockApi.isInternalStateWrite()
                && actual.getBlock() == previous.getBlock() && !previous.equals(actual)) {
            WaterloggedBlockApi.refreshTrapDoorContainedFluid(chunk.getWorld(), pos, actual);
        }
    }
    @Inject(method = "bridge$setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/block/state/IBlockState;Lorg/spongepowered/api/world/BlockChangeFlag;)Lnet/minecraft/block/state/IBlockState;",
            at = {
                @At(value = "INVOKE", target = "Lnet/minecraft/block/Block;onBlockAdded(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;)V", shift = At.Shift.AFTER, remap = false),
                @At(value = "INVOKE", target = "Lnet/minecraft/block/Block;func_176213_c(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;)V", shift = At.Shift.AFTER, remap = false)},
            require = 1, remap = false)
    private void waterlogged$trackedBlockAdded(BlockPos pos, IBlockState next, IBlockState previous,
            @Coerce Object flag, CallbackInfoReturnable<IBlockState> result) {
        Chunk chunk = (Chunk) (Object) this;
        WaterloggedPlantFluid.onBlockAdded(chunk.getWorld(), pos, next.getBlock());
    }
}
