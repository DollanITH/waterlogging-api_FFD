package dev.dollanith.waterlogged;

import dev.dollanith.waterlogged.api.WaterloggedBlockApi;
import dev.dollanith.waterlogged.api.WaterloggedApi;
import dev.dollanith.waterlogged.common.WaterloggedConfig;
import dev.dollanith.waterlogged.common.WaterloggedBucketHandler;
import dev.dollanith.waterlogged.common.command.CommandWaterloggedFill;
import dev.dollanith.waterlogged.common.fluid.FFDFluidloggedData;
import dev.dollanith.waterlogged.common.fluid.FFDStoredFluidStates;
import dev.dollanith.waterlogged.common.network.WaterloggedNetwork;
import dev.dollanith.waterlogged.proxy.CommonProxy;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLModIdMappingEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;

@Mod(modid = WaterloggedMod.MODID, name = "Waterlogged", version = "0.1.10-beta",
        guiFactory = "dev.dollanith.waterlogged.client.gui.WaterloggedGuiFactory")
@Mod.EventBusSubscriber(modid = WaterloggedMod.MODID)
public final class WaterloggedMod {
    public static final String MODID = "waterlogged";

    @SidedProxy(clientSide = "dev.dollanith.waterlogged.proxy.ClientProxy",
            serverSide = "dev.dollanith.waterlogged.proxy.CommonProxy")
    public static CommonProxy proxy;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        WaterloggedApi.installProvider(new dev.dollanith.waterlogged.common.WaterloggedApiProvider());
        WaterloggedConfig.load(event.getSuggestedConfigurationFile());
        WaterloggedNetwork.init();
        MinecraftForge.EVENT_BUS.register(WaterloggedBucketHandler.class);
        MinecraftForge.EVENT_BUS.register(FFDFluidloggedData.class);
        MinecraftForge.EVENT_BUS.register(FFDStoredFluidStates.class);
        MinecraftForge.EVENT_BUS.register(dev.dollanith.waterlogged.core.WaterloggedWorldEditBridge.class);
        proxy.preInit();
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        WaterloggedBlockApi.initializeUniversalStateMappings();
    }

    @Mod.EventHandler
    public void onModIdMapping(FMLModIdMappingEvent event) {
        WaterloggedBlockApi.initializeUniversalStateMappings();
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        event.registerServerCommand(new CommandWaterloggedFill());
    }
}
