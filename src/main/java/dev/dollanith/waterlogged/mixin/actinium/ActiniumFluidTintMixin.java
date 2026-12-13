package dev.dollanith.waterlogged.mixin.actinium;

import java.util.Arrays;

import dev.dollanith.waterlogged.client.model.WaterloggedFluidTint;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.color.IBlockColor;
import net.minecraft.util.math.BlockPos;
import com.dhj.actinium.world.cloned.ActiniumBlockAccess;
import dhj.embeddedt.embeddium.impl.model.quad.BakedQuadView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Resolve water-quad biome tint in Actinium's direct IBlockColor fast path. */
@Pseudo
@Mixin(targets = "com.dhj.actinium.render.terrain.compile.pipeline.VintageBlockRenderer", remap = false)
public abstract class ActiniumFluidTintMixin {
    @Shadow(remap = false) private IBlockState currentState;
    @Shadow(remap = false) private ActiniumBlockAccess currentBlockAccess;
    @Shadow(remap = false) private int[] quadColors;

    @Inject(method = "getVertexColors", at = @At("HEAD"), cancellable = true,
            remap = false, require = 0)
    private void waterlogged$fluidTint(BlockPos pos, IBlockColor color, BakedQuadView quad,
            CallbackInfoReturnable<int[]> result) {
        if (!WaterloggedFluidTint.isWaterQuad(currentState, quad.getColorIndex())) {
            return;
        }
        int colorAbgr = WaterloggedFluidTint.toAbgr(
                WaterloggedFluidTint.color(currentBlockAccess, pos));
        Arrays.fill(quadColors, 0xFF000000 | colorAbgr);
        result.setReturnValue(quadColors);
    }
}