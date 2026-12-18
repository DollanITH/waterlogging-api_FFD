package dev.dollanith.waterlogged.api;

import net.minecraft.block.state.IBlockState;

/** Shared helper used by the runtime mixin without living in a Mixin package. */
public final class WaterloggedDefaultState {
    private WaterloggedDefaultState() {
    }

    public static IBlockState dry(IBlockState state) {
        // PropertyBool normally enumerates true before false. The shared API
        // property reverses that order, but keep this guard for transformed
        // state containers that still expose true as their base value.
        if (!WaterloggedBlockApi.hasUniversalWaterloggedProperty(state)
                || !Boolean.TRUE.equals(state.getValue(WaterloggedBlockApi.UNIVERSAL_WATERLOGGED))) {
            return state;
        }
        return state.withProperty(WaterloggedBlockApi.UNIVERSAL_WATERLOGGED, false);
    }
}
