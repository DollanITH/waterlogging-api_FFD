package dev.dollanith.waterlogged.common;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fml.common.Loader;
import dev.dollanith.waterlogged.api.WaterloggedBlockApi;
import dev.dollanith.waterlogged.common.fluid.FFDFluidloggedData;

/** Server fluid policy; the NBT shape follows Farmer's Future Delight. */
public final class WaterloggedConfig {
    public static final String CATEGORY_WATERLOGGING = "waterlogging";
    private static final String[] MODES = {"AUTO", "ENABLED", "DISABLED"};
    private static final String[] SCOPES = {"WATER", "ALL_FLUIDS", "WHITELIST", "BLACKLIST"};
    private static Configuration config;
    private static volatile String mode = "AUTO";
    private static volatile String scope = "WATER";
    private static volatile String[] fluids = new String[0];
    private static volatile String[] blocks = new String[0];
    private static final Map<World, NBTTagCompound> remotePolicies = new WeakHashMap<>();

    private WaterloggedConfig() {}

    public static void load(File file) {
        config = new Configuration(file);
        config.load();
        config.setCategoryComment(CATEGORY_WATERLOGGING,
                "Waterlogging rules. Edit these options in Mods > Waterlogged > Config. "
                + "On a multiplayer server, the server's policy is authoritative.\n"
                + "含水规则。也可在“模组 > Waterlogged > 配置”中修改。多人游戏中以服务端规则为准。");
        readValues();
        config.setCategoryLanguageKey(CATEGORY_WATERLOGGING,
                "config.waterlogged.category.waterlogging");
        config.setCategoryPropertyOrder(CATEGORY_WATERLOGGING, Arrays.asList(
                "waterloggingMode", "fluidloggingScope", "fluidloggingFluidList",
                "waterloggingAdditionalBlocks"));
        setPropertyLanguageKey("waterloggingMode", "config.waterlogged.option.mode");
        setPropertyLanguageKey("fluidloggingScope", "config.waterlogged.option.scope");
        setPropertyLanguageKey("fluidloggingFluidList", "config.waterlogged.option.fluids");
        setPropertyLanguageKey("waterloggingAdditionalBlocks", "config.waterlogged.option.blocks");
        if (config.hasChanged()) config.save();
    }

    private static void setPropertyLanguageKey(String name, String languageKey) {
        config.getCategory(CATEGORY_WATERLOGGING).get(name).setLanguageKey(languageKey);
    }

    private static void readValues() {
        mode = config.getString("waterloggingMode", CATEGORY_WATERLOGGING, "AUTO",
                "AUTO yields to Fluidlogged API when it is installed; ENABLED always enables "
                + "this mod; DISABLED turns waterlogging off.\nAUTO：检测到 Fluidlogged API 时让位；"
                + "ENABLED：始终启用；DISABLED：关闭含水功能。", MODES);
        scope = config.getString("fluidloggingScope", CATEGORY_WATERLOGGING, "WATER",
                "WATER allows vanilla water only; ALL_FLUIDS allows every fluid; WHITELIST "
                + "allows only listed fluids; BLACKLIST allows all except listed fluids.\n"
                + "WATER：仅原版水；ALL_FLUIDS：全部流体；WHITELIST：仅列表中的流体；"
                + "BLACKLIST：除列表外的流体。", SCOPES);
        fluids = config.getStringList("fluidloggingFluidList", CATEGORY_WATERLOGGING,
                new String[0], "Fluid registry names used by WHITELIST/BLACKLIST, for example "
                + "minecraft:water or examplemod:brine. A fluid block registry name is also accepted.\n"
                + "供 WHITELIST/BLACKLIST 使用的流体注册名，例如 minecraft:water 或 "
                + "examplemod:brine；也可填写流体方块的注册名。");
        blocks = config.getStringList("waterloggingAdditionalBlocks", CATEGORY_WATERLOGGING,
                new String[0], "Additional block registry names that can contain a fluid, for "
                + "example minecraft:oak_trapdoor.\n可额外含水的方块注册名，例如 minecraft:oak_trapdoor。");
    }

    /** The Forge configuration backing both the file and the in-game GUI. */
    public static Configuration getConfiguration() {
        return config;
    }

    /** Apply values edited by Forge's Mod Options configuration screen. */
    public static synchronized void onConfigChanged() {
        if (config == null) return;
        readValues();
        if (config.hasChanged()) config.save();
    }

    public static boolean isWaterloggingEnabled() {
        return !"DISABLED".equalsIgnoreCase(mode)
                && (!"AUTO".equalsIgnoreCase(mode) || !isFluidloggedApiLoaded());
    }

    private static boolean isFluidloggedApiLoaded() {
        try {
            return Loader.isModLoaded("fluidlogged_api");
        } catch (IllegalStateException | NullPointerException notInitialized) {
            return false;
        }
    }

    public static boolean isFluidAllowed(Fluid fluid) {
        return isWaterloggingEnabled() && allowed(scope, fluids, fluid);
    }

    public static boolean isFluidAllowed(IBlockAccess access, Fluid fluid) {
        NBTTagCompound policy = policy(access);
        return policy == null ? isFluidAllowed(fluid)
                : policy.getBoolean("Enabled") && allowed(policy.getString("Scope"),
                    strings(policy.getTagList("Fluids", 8)), fluid);
    }

    private static boolean allowed(String selection, String[] entries, Fluid fluid) {
        if (fluid == null || fluid.getBlock() == null) return false;
        if ("ALL_FLUIDS".equalsIgnoreCase(selection)) return true;
        if ("WATER".equalsIgnoreCase(selection)) return fluid == FluidRegistry.WATER;
        String blockName = String.valueOf(fluid.getBlock().getRegistryName());
        boolean listed = Arrays.stream(entries).anyMatch(value -> value != null
                && (value.trim().equalsIgnoreCase(fluid.getName())
                    || value.trim().equalsIgnoreCase(blockName)));
        return "WHITELIST".equalsIgnoreCase(selection) ? listed
                : "BLACKLIST".equalsIgnoreCase(selection) && !listed;
    }

    public static boolean isAdditionalWaterloggingBlock(Block block) {
        return block != null && block.getRegistryName() != null && Arrays.stream(blocks)
                .anyMatch(name -> name != null && name.trim().equals(block.getRegistryName().toString()));
    }

    public static boolean isAdditionalWaterloggingBlock(IBlockAccess access, Block block) {
        NBTTagCompound policy = policy(access);
        return policy == null ? isAdditionalWaterloggingBlock(block)
                : policy.getBoolean("Enabled") && block != null && block.getRegistryName() != null
                    && Arrays.stream(strings(policy.getTagList("Blocks", 8)))
                        .anyMatch(name -> name.equals(block.getRegistryName().toString()));
    }

    private static synchronized NBTTagCompound policy(IBlockAccess access) {
        return remotePolicies.get(FFDFluidloggedData.resolveWorld(access));
    }

    public static synchronized void receiveFluidPolicy(World world, NBTTagCompound policy) {
        if (world != null && world.isRemote) remotePolicies.put(world, policy.copy());
    }

    public static NBTTagCompound fluidPolicy() {
        NBTTagCompound policy = new NBTTagCompound();
        policy.setBoolean("Enabled", isWaterloggingEnabled());
        policy.setString("Scope", scope);
        NBTTagList blockTags = new NBTTagList();
        for (String block : blocks) blockTags.appendTag(new NBTTagString(block));
        policy.setTag("Blocks", blockTags);
        NBTTagList fluidTags = new NBTTagList();
        for (String fluid : fluids) fluidTags.appendTag(new NBTTagString(fluid));
        policy.setTag("Fluids", fluidTags);
        return policy;
    }

    private static String[] strings(NBTTagList list) {
        String[] result = new String[list.tagCount()];
        for (int i = 0; i < result.length; i++) result[i] = list.getStringTagAt(i);
        return result;
    }
}
