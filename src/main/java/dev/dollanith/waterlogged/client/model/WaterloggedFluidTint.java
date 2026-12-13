package dev.dollanith.waterlogged.client.model;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.biome.BiomeColorHelper;
import net.minecraftforge.common.property.IExtendedBlockState;
import dev.dollanith.waterlogged.common.block.WaterloggedPlantFluid;

/** Resolves the dedicated tint used by water quads independently of their host block. */
public final class WaterloggedFluidTint {
    public static final int TINT_INDEX = 0x464644;

    private WaterloggedFluidTint() {}

    public static boolean isWaterQuad(IBlockState state, int tintIndex) {
        if (tintIndex != TINT_INDEX || !(state instanceof IExtendedBlockState)) {
            return false;
        }
        IExtendedBlockState extended = (IExtendedBlockState) state;
        return extended.getUnlistedNames().contains(WaterloggedPlantFluid.CONTAINED_FLUID)
                && "water".equals(extended.getValue(WaterloggedPlantFluid.CONTAINED_FLUID));
    }

    public static int color(IBlockAccess world, BlockPos pos) {
        return world != null && pos != null
                ? BiomeColorHelper.getWaterColorAtPos(world, pos) : -1;
    }

    public static int toAbgr(int color) {
        return (color & 0xFF00FF00)
                | ((color >>> 16) & 0xFF)
                | ((color & 0xFF) << 16);
    }
}