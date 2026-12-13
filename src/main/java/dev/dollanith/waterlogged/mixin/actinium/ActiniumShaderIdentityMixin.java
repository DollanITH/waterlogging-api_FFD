package dev.dollanith.waterlogged.mixin.actinium;

import net.minecraft.util.math.BlockPos;
import java.util.concurrent.atomic.AtomicBoolean;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Resolve shader-pack block aliases using water, matching Actinium's fluid context. */
@Pseudo
@Mixin(targets = "com.dhj.actinium.render.terrain.compile.pipeline.VintageBlockRenderer", remap = false)
public abstract class ActiniumShaderIdentityMixin {
    @Shadow(remap = false) private boolean currentWaterloggedWater;
    @Shadow(remap = false) private int currentShaderMetadata;

    @ModifyVariable(method = "resolveShaderBlockId", at = @At("HEAD"), argsOnly = true,
            ordinal = 0, remap = false, require = 1)
    private IBlockState waterlogged$shaderWaterState(IBlockState state) {
        if (currentWaterloggedWater) {
            currentShaderMetadata = 0;
            return Blocks.WATER.getDefaultState();
        }
        return state;
    }

    @Unique private static final AtomicBoolean waterlogged$reported = new AtomicBoolean();

    @Inject(method = "resolveShaderBlockId", at = @At("RETURN"), remap = false, require = 1)
    private void waterlogged$reportWater(IBlockState state, BlockPos pos, CallbackInfoReturnable<Integer> result) {
        if (currentWaterloggedWater && waterlogged$reported.compareAndSet(false, true)) {
            org.apache.logging.log4j.LogManager.getLogger("Waterlogged").info(
                    "Actinium contained water pos={} shaderId={} metadata={}", pos, result.getReturnValue(), currentShaderMetadata);
        }
    }
}
