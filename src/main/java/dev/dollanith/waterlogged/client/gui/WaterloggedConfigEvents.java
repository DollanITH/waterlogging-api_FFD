package dev.dollanith.waterlogged.client.gui;

import dev.dollanith.waterlogged.WaterloggedMod;
import dev.dollanith.waterlogged.common.WaterloggedConfig;
import net.minecraftforge.fml.client.event.ConfigChangedEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** Applies Mod Options changes to the shared server policy. */
public final class WaterloggedConfigEvents {
    private WaterloggedConfigEvents() {
    }

    @SubscribeEvent
    public static void onConfigChanged(ConfigChangedEvent.OnConfigChangedEvent event) {
        if (WaterloggedMod.MODID.equals(event.getModID())) {
            WaterloggedConfig.onConfigChanged();
        }
    }
}
