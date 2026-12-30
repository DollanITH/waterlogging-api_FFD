package dev.dollanith.waterlogged.mixin.sponge;
import dev.dollanith.waterlogged.common.fluid.WaterloggedWorldHooks;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** Intercept Sponge's actual server overrides; its tracking classes may already be loaded. */
@Mixin(value = WorldServer.class, priority = 1100)
public abstract class SpongeWorldServerMixin {
    @Inject(method = {
            "setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;I)Z",
            "func_180501_a(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;I)Z"},
            at = @At("HEAD"), cancellable = true, require = 1, remap = false)
    private void waterlogged$trackedWrite(BlockPos pos, IBlockState next, int flags,
            CallbackInfoReturnable<Boolean> result) {
        WaterloggedWorldHooks.preserveFluid((World) (Object) this, pos, next, flags, result);
    }
    // Keep Sponge's pre-event, drop capture, cancellation and PhaseTracker write intact.
    @ModifyArgs(method = {"destroyBlock", "func_175655_b"},
            at = @At(value = "INVOKE",
                    target = "Lorg/spongepowered/common/event/tracking/PhaseTracker;setBlockState(Lorg/spongepowered/common/bridge/world/WorldServerBridge;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;Lorg/spongepowered/api/world/BlockChangeFlag;)Z", remap = false),
            require = 1, remap = false)
    private void waterlogged$trackedRemoval(Args args, BlockPos pos, boolean drops) {
        args.set(2, WaterloggedWorldHooks.removalState((World) (Object) this, pos, args.get(2)));
    }
    @Inject(method = {"destroyBlock", "func_175655_b"}, at = @At("RETURN"),
            require = 1, remap = false)
    private void waterlogged$afterTrackedRemoval(BlockPos pos, boolean drops,
            CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValue()) {
            dev.dollanith.waterlogged.api.WaterloggedBlockApi.afterBlockRemoved(
                    (World) (Object) this, pos);
        }
    }
    @Inject(method = {
            "neighborChanged(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/Block;Lnet/minecraft/util/math/BlockPos;)V",
            "func_190524_a(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/Block;Lnet/minecraft/util/math/BlockPos;)V"},
            at = @At("RETURN"), require = 1, remap = false)
    private void waterlogged$trackedNeighborChanged(BlockPos pos, net.minecraft.block.Block changed,
            BlockPos from, org.spongepowered.asm.mixin.injection.callback.CallbackInfo callback) {
        dev.dollanith.waterlogged.api.WaterloggedBlockApi.afterNeighborChanged((World) (Object) this, pos);
    }

}
