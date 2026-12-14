package dev.dollanith.waterlogged.common.block;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WaterloggedFluidHeightTest {
    @Test
    void ordinaryWaterAboveStillFeedsTheCorner() {
        assertTrue(WaterloggedPlantFluid.canWaterloggedCornerFeedBelow(
                false, false, 0, 8, true));
    }

    @Test
    void bottomSlabDoesNotRaiseThePoolBelowIt() {
        int bottomSlabCavity = 0x0F;
        assertFalse(WaterloggedPlantFluid.canWaterloggedCornerFeedBelow(
                true, true, bottomSlabCavity, 8, false));
    }

    @Test
    void lowerSlabCavityFeedsOnlyItsOpenCorner() {
        int lowerCavity = 0x10 | 0x09;
        assertTrue(WaterloggedPlantFluid.canWaterloggedCornerFeedBelow(
                true, true, lowerCavity, 8, true));
        assertFalse(WaterloggedPlantFluid.canWaterloggedCornerFeedBelow(
                true, true, lowerCavity, 4, false));
    }

    @Test
    void sealedFullHostDoesNotRaiseThePool() {
        assertFalse(WaterloggedPlantFluid.canWaterloggedCornerFeedBelow(
                true, true, 0, 8, true));
        assertFalse(WaterloggedPlantFluid.canWaterloggedCornerFeedBelow(
                true, false, 0, 8, false));
    }
}
