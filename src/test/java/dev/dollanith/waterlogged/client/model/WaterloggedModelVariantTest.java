package dev.dollanith.waterlogged.client.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WaterloggedModelVariantTest {
    @Test
    void removesFalseUniversalWaterloggedVariant() {
        assertEquals("facing=south,half=bottom,shape=straight",
                WaterloggedModelVariant.withoutUniversalWaterloggedProperty(
                        "facing=south,half=bottom,shape=straight,waterlogged=false"));
    }

    @Test
    void removesTrueUniversalWaterloggedVariant() {
        assertEquals("facing=south,half=bottom,shape=straight",
                WaterloggedModelVariant.withoutUniversalWaterloggedProperty(
                        "facing=south,half=bottom,shape=straight,waterlogged=true"));
    }

    @Test
    void preservesUnrelatedProperties() {
        assertEquals("facing=south,half=bottom,shape=straight",
                WaterloggedModelVariant.withoutUniversalWaterloggedProperty(
                        "facing=south,half=bottom,shape=straight"));
    }
}
