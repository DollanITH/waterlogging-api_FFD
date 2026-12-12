package dev.dollanith.waterlogged.mixin.actinium;

import dev.dollanith.waterlogged.common.block.WaterloggedPlantFluid;
import net.minecraftforge.common.property.IExtendedBlockState;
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
            ordinal = 0, remap = false, require = 0)
    private IBlockState waterlogged$shaderWaterState(IBlockState state) {
        if (currentWaterloggedWater && state instanceof IExtendedBlockState
                && ((IExtendedBlockState) state).getUnlistedNames().contains(WaterloggedPlantFluid.CONTAINED_FLUID)
                && "water".equals(((IExtendedBlockState) state).getValue(WaterloggedPlantFluid.CONTAINED_FLUID))) {
            currentShaderMetadata = 0;
            return Blocks.WATER.getDefaultState();
        }
        return state;
    }
}