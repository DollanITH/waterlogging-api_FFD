package dev.dollanith.waterlogged.client.gui;

import java.util.Collections;
import java.util.List;
import java.util.Set;

import dev.dollanith.waterlogged.WaterloggedMod;
import dev.dollanith.waterlogged.common.WaterloggedConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.common.config.ConfigElement;
import net.minecraftforge.fml.client.IModGuiFactory;
import net.minecraftforge.fml.client.IModGuiFactory.RuntimeOptionCategoryElement;
import net.minecraftforge.fml.client.config.GuiConfig;
import net.minecraftforge.fml.client.config.IConfigElement;
import net.minecraft.client.resources.I18n;

/** Forge Mod Options integration for waterlogged.cfg. */
public final class WaterloggedGuiFactory implements IModGuiFactory {
    @Override
    public void initialize(Minecraft minecraftInstance) {
    }

    @Override
    public boolean hasConfigGui() {
        return true;
    }

    @Override
    public GuiScreen createConfigGui(GuiScreen parentScreen) {
        List<IConfigElement> elements = new ConfigElement(
                WaterloggedConfig.getConfiguration().getCategory(
                        WaterloggedConfig.CATEGORY_WATERLOGGING)).getChildElements();
        return new GuiConfig(parentScreen, elements, WaterloggedMod.MODID,
                false, false, I18n.format("config.waterlogged.title"));
    }

    @Override
    public Set<RuntimeOptionCategoryElement> runtimeGuiCategories() {
        return Collections.emptySet();
    }
}
