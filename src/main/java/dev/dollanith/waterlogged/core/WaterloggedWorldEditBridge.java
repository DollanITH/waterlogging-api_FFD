package dev.dollanith.waterlogged.core;

import dev.dollanith.waterlogged.api.WaterloggedBlockApi;
import dev.dollanith.waterlogged.common.fluid.FFDFluidloggedData;
import dev.dollanith.waterlogged.common.fluid.FFDStoredFluidStates;
import dev.dollanith.waterlogged.common.WaterloggedConfig;
import java.lang.reflect.Constructor;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Runtime-only bridge used by the optional WorldEdit transformer. */
public final class WaterloggedWorldEditBridge {
    private static final ThreadLocal<Pending> PENDING = new ThreadLocal<>();
    private static final ThreadLocal<BlockPos> DIRECT_WRITE = new ThreadLocal<>();
    private static final Map<World, Map<Long, Pending>> QUEUED = new WeakHashMap<>();
    private static final Map<Object, Map<Long, Pending>> CLIPBOARDS = new WeakHashMap<>();
    private static final String SCHEMATIC_STATES = "WaterloggedContainedFluids";
    private WaterloggedWorldEditBridge() {}

    public static void begin(Object sourceExtent, Object sourcePos) {
        DIRECT_WRITE.remove();
        try {
            BlockPos source = blockPos(sourcePos);
            World world = worldOf(sourceExtent);
            if (world == null) {
                Pending clipboardState = clipboardState(sourceExtent, source);
                if (clipboardState != null) {
                    PENDING.set(clipboardState);
                    log("clipboard source capture source=" + source + " extent="
                            + className(sourceExtent) + " wet=" + clipboardState.waterlogged);
                    return;
                }
            }
            if (world != null && source != null) {
                IBlockState fluid = FFDStoredFluidStates.get(world, source);
                IBlockState host = FFDStoredFluidStates.getHostState(world, source);
                Fluid type = FFDFluidloggedData.get(world, source);
                boolean wet = WaterloggedBlockApi.isWaterlogged(world, source)
                        || fluid != null || type != null || host != null;
                if (wet && fluid == null && type == null) {
                    type = FluidRegistry.WATER;
                    fluid = WaterloggedBlockApi.sourceState(type);
                }
                PENDING.set(new Pending(world, source,
                        fluid, type, host, wet));
                log("source capture source=" + source
                        + " world=" + world.getClass().getName() + " wet=" + wet
                        + " fluidState=" + (fluid != null) + " fluidType=" + type
                        + " hostState=" + (host != null));
                return;
            }
        } catch (Throwable error) {
            log("source capture failed extent=" + className(sourceExtent)
                    + " pos=" + sourcePos + " error=" + error);
        }
        BlockPos parsedSource = null;
        try {
            parsedSource = blockPos(sourcePos);
        } catch (Throwable ignored) {
            // The fallback record retains the extent for later diagnostics.
        }
        PENDING.set(new Pending(sourceExtent, sourcePos, null, parsedSource,
                null, null, null, false));
        log("source extent unresolved extent=" + className(sourceExtent)
                + " source=" + parsedSource);
    }

    public static void finish(Object destinationExtent, Object targetPos, boolean writeSucceeded) {
        log("finish invoked destination=" + className(destinationExtent) + " target="
                + targetPos + " writeSucceeded=" + writeSucceeded);
        if (!writeSucceeded) {
            PENDING.remove();
            DIRECT_WRITE.remove();
            return;
        }
        try {
            BlockPos target = blockPos(targetPos);
            World world = worldOf(destinationExtent);
            if (world == null) {
                storeClipboardState(destinationExtent, target);
                return;
            }
            finish(world, target);
        } catch (Throwable error) {
            log("destination resolution failed extent=" + className(destinationExtent)
                    + " target=" + targetPos + " error=" + error);
            PENDING.remove();
            DIRECT_WRITE.remove();
        }
    }

    public static void finish(World targetWorld, BlockPos target) {
        Pending pending = PENDING.get();
        PENDING.remove();
        BlockPos directWrite = DIRECT_WRITE.get();
        DIRECT_WRITE.remove();
        if (pending == null || targetWorld == null) {
            log("copy queue skipped pending=" + (pending != null)
                    + ", targetWorld=" + (targetWorld != null));
            return;
        }
        if (!pending.waterlogged && pending.fluidState == null
                && pending.fluidType == null && pending.hostState == null) {
            discardQueued(targetWorld, target);
            return;
        }
        if (pending.source == null) {
            log("copy queue skipped: wet source position unavailable target=" + target
                    + " extent=" + className(pending.sourceExtent));
            return;
        }
        synchronized (QUEUED) {
            QUEUED.computeIfAbsent(targetWorld, ignored -> new HashMap<>())
                    .put(target.toLong(), pending);
        }
        log("queued fluid copy source=" + pending.source + " target=" + target);
        // A direct ForgeWorld write happens inside setBlock. Reordered writes
        // reach ForgeWorld later, when the edit session flushes its queue.
        if (target.equals(directWrite)) afterWorldEditBlockWrite(targetWorld, target);
    }

    private static void storeClipboardState(Object clipboard, BlockPos target) {
        Pending pending = PENDING.get();
        PENDING.remove();
        DIRECT_WRITE.remove();
        if (clipboard == null || pending == null
                || (!pending.waterlogged && pending.fluidState == null
                        && pending.fluidType == null && pending.hostState == null)) return;
        synchronized (CLIPBOARDS) {
            CLIPBOARDS.computeIfAbsent(clipboard, ignored -> new HashMap<>())
                    .put(target.toLong(), pending);
        }
        log("clipboard fluid stored extent=" + className(clipboard)
                + " pos=" + target + " fluidState=" + (pending.fluidState != null));
    }

    private static Pending clipboardState(Object clipboard, BlockPos source) {
        Object owner = clipboardExtent(clipboard);
        synchronized (CLIPBOARDS) {
            Map<Long, Pending> entries = owner == null ? null : CLIPBOARDS.get(owner);
            return entries == null ? null : entries.get(source.toLong());
        }
    }

    /** Add optional Waterlogged metadata to WorldEdit's MCEdit schematic NBT. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void writeSchematic(Object clipboard, Object schematicValues) {
        if (!(schematicValues instanceof Map)) return;
        try {
            Map<Long, Pending> entries;
            synchronized (CLIPBOARDS) {
                Map<Long, Pending> stored = CLIPBOARDS.get(clipboard);
                entries = stored == null ? null : new HashMap<>(stored);
            }
            if (entries == null || entries.isEmpty()) return;

            BlockPos minimum = clipboardMinimum(clipboard);
            Object region = invokeNoArg(clipboard, "getRegion");
            int width = number(invokeNoArg(region, "getWidth"));
            int height = number(invokeNoArg(region, "getHeight"));
            int length = number(invokeNoArg(region, "getLength"));
            ClassLoader loader = clipboard.getClass().getClassLoader();
            List<Object> encoded = new ArrayList<>();
            for (Map.Entry<Long, Pending> entry : entries.entrySet()) {
                BlockPos pos = BlockPos.fromLong(entry.getKey());
                int x = pos.getX() - minimum.getX();
                int y = pos.getY() - minimum.getY();
                int z = pos.getZ() - minimum.getZ();
                if (x < 0 || x >= width || y < 0 || y >= height || z < 0 || z >= length) {
                    continue;
                }
                Pending pending = entry.getValue();
                IBlockState fluidState = pending.fluidState;
                Fluid fluid = pending.fluidType;
                if (fluid == null && fluidState != null) {
                    fluid = WaterloggedBlockApi.getFluidForBlock(fluidState.getBlock());
                }
                if (fluidState == null && fluid != null) {
                    fluidState = WaterloggedBlockApi.sourceState(fluid);
                }
                if (!pending.waterlogged || fluid == null || fluidState == null
                        || fluidState.getBlock().getRegistryName() == null) {
                    continue;
                }

                Map<String, Object> fields = new HashMap<>();
                fields.put("X", newNbtTag(loader, "IntTag", new Class<?>[] {int.class}, x));
                fields.put("Y", newNbtTag(loader, "IntTag", new Class<?>[] {int.class}, y));
                fields.put("Z", newNbtTag(loader, "IntTag", new Class<?>[] {int.class}, z));
                fields.put("Fluid", newNbtTag(loader, "StringTag",
                        new Class<?>[] {String.class}, fluid.getName()));
                fields.put("Block", newNbtTag(loader, "StringTag", new Class<?>[] {String.class},
                        fluidState.getBlock().getRegistryName().toString()));
                fields.put("Meta", newNbtTag(loader, "IntTag", new Class<?>[] {int.class},
                        fluidState.getBlock().getMetaFromState(fluidState)));
                encoded.add(newNbtTag(loader, "CompoundTag",
                        new Class<?>[] {Map.class}, fields));
            }
            if (encoded.isEmpty()) return;
            Object tag = newNbtTag(loader, "ListTag", new Class<?>[] {Class.class, List.class},
                    Class.forName("com.sk89q.jnbt.CompoundTag", true, loader), encoded);
            ((Map) schematicValues).put(SCHEMATIC_STATES, tag);
            log("schematic save stored contained-fluid entries=" + encoded.size());
        } catch (Throwable error) {
            log("schematic save metadata skipped error=" + error);
        }
    }

    /** Restore optional Waterlogged metadata from a WorldEdit schematic clipboard. */
    @SuppressWarnings("unchecked")
    public static void readSchematic(Object clipboard, Object schematicTag) {
        try {
            // SchematicReader passes the CompoundTag value map directly from local 4.
            // Accept the map here, while retaining support for callers that pass the tag.
            Object root = schematicTag instanceof Map ? schematicTag
                    : invokeNoArg(schematicTag, "getValue");
            if (!(root instanceof Map)) return;
            Object stateTag = ((Map<?, ?>) root).get(SCHEMATIC_STATES);
            Object rawEntries = invokeNoArg(stateTag, "getValue");
            if (!(rawEntries instanceof Iterable)) return;

            BlockPos minimum = clipboardMinimum(clipboard);
            Object region = invokeNoArg(clipboard, "getRegion");
            int width = number(invokeNoArg(region, "getWidth"));
            int height = number(invokeNoArg(region, "getHeight"));
            int length = number(invokeNoArg(region, "getLength"));
            ClassLoader loader = clipboard.getClass().getClassLoader();
            Map<Long, Pending> restored = new HashMap<>();
            for (Object rawEntry : (Iterable<?>) rawEntries) {
                Object rawFields = invokeNoArg(rawEntry, "getValue");
                if (!(rawFields instanceof Map)) continue;
                Map<?, ?> fields = (Map<?, ?>) rawFields;
                int x = number(tagValue(fields.get("X")));
                int y = number(tagValue(fields.get("Y")));
                int z = number(tagValue(fields.get("Z")));
                if (x < 0 || x >= width || y < 0 || y >= height || z < 0 || z >= length) {
                    continue;
                }
                Object rawFluidName = tagValue(fields.get("Fluid"));
                Object rawBlockName = tagValue(fields.get("Block"));
                if (!(rawFluidName instanceof String) || !(rawBlockName instanceof String)) continue;
                Fluid fluid = FluidRegistry.getFluid((String) rawFluidName);
                net.minecraft.block.Block block = net.minecraft.block.Block
                        .getBlockFromName((String) rawBlockName);
                IBlockState fluidState = null;
                if (block != null) {
                    fluidState = block.getStateFromMeta(number(tagValue(fields.get("Meta"))));
                    if (fluid == null) fluid = WaterloggedBlockApi.getFluidForBlock(block);
                }
                if (fluid == null) continue;
                if (fluidState == null) fluidState = WaterloggedBlockApi.sourceState(fluid);
                BlockPos source = minimum.add(x, y, z);
                restored.put(source.toLong(), new Pending(null, null, null, source,
                        fluidState, fluid, null, true));
            }
            if (!restored.isEmpty()) {
                synchronized (CLIPBOARDS) {
                    CLIPBOARDS.computeIfAbsent(clipboard, ignored -> new HashMap<>())
                            .putAll(restored);
                }
                log("schematic load restored contained-fluid entries=" + restored.size());
            }
        } catch (Throwable error) {
            log("schematic load metadata skipped error=" + error);
        }
    }

    private static BlockPos clipboardMinimum(Object clipboard) throws Exception {
        Object region = invokeNoArg(clipboard, "getRegion");
        return blockPos(invokeNoArg(region, "getMinimumPoint"));
    }

    private static int number(Object value) {
        return value instanceof Number ? ((Number) value).intValue() : 0;
    }

    private static Object tagValue(Object tag) {
        return invokeNoArg(tag, "getValue");
    }

    private static Object newNbtTag(ClassLoader loader, String type,
            Class<?>[] parameterTypes, Object... arguments) throws Exception {
        Class<?> tagClass = Class.forName("com.sk89q.jnbt." + type, true, loader);
        Constructor<?> constructor = tagClass.getConstructor(parameterTypes);
        return constructor.newInstance(arguments);
    }

    private static Object clipboardExtent(Object extent) {
        Object current = extent;
        for (int i = 0; i < 8 && current != null; i++) {
            if (current.getClass().getName().contains("Clipboard")) return current;
            Object next = invokeNoArg(current, "getExtent");
            if (next == current) break;
            current = next;
        }
        return null;
    }

    private static Object invokeNoArg(Object target, String name) {
        if (target == null) return null;
        try {
            Method method = target.getClass().getMethod(name);
            method.setAccessible(true);
            return method.invoke(target);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static void afterWorldEditBlockWrite(World world, BlockPos target) {
        Pending pending;
        synchronized (QUEUED) {
            Map<Long, Pending> entries = QUEUED.get(world);
            pending = entries == null ? null : entries.remove(target.toLong());
            if (entries != null && entries.isEmpty()) QUEUED.remove(world);
        }
        if (pending == null) {
            reconcileDirectWorldEditWrite(world, target);
            return;
        }
        try {
            IBlockState targetState = world.getBlockState(target);
            IBlockState wet = WaterloggedBlockApi.withWaterlogged(targetState, true);
            boolean additionalHost = WaterloggedConfig.isAdditionalWaterloggingBlock(
                    world, targetState.getBlock());
            if (wet == null && !additionalHost) {
                log("deferred copy target cannot be waterlogged target=" + target
                        + " state=" + targetState);
                return;
            }
            if (wet != null && !wet.equals(targetState)
                    && !WaterloggedBlockApi.setBlockStateWithoutWaterloggingHook(
                            world, target, wet, 3)) {
                log("deferred host state write failed target=" + target + " state=" + targetState);
                return;
            }
            IBlockState fluid = pending.fluidState;
            Fluid type = pending.fluidType;
            if (fluid == null && type != null) fluid = WaterloggedBlockApi.sourceState(type);
            if (type == null && fluid != null) type = WaterloggedBlockApi.getFluidForBlock(fluid.getBlock());
            if (fluid != null) FFDStoredFluidStates.set(world, target, fluid);
            else if (type != null) FFDStoredFluidStates.set(world, target,
                    WaterloggedBlockApi.sourceState(type));
            if (type != null) FFDFluidloggedData.set(world, target, type);
            else if (fluid != null) FFDFluidloggedData.set(world, target,
                    WaterloggedBlockApi.getFluidForBlock(fluid.getBlock()));
            if (fluid != null || type != null) FFDStoredFluidStates.sync(world, target);
            log("deferred copy complete source=" + pending.source + " target=" + target
                    + " wet=" + pending.waterlogged + " fluidState=" + (fluid != null)
                    + " fluidType=" + type + " hostState=" + world.getBlockState(target)
                    + " storedState=" + FFDStoredFluidStates.get(world, target));
        } catch (Throwable error) {
            log("deferred contained-fluid copy failed target=" + target + " error=" + error);
            // WorldEdit is optional; a reflection mismatch must never break block writes.
        }
    }

    /** Call from the transformer without adding a branch to WorldEdit's framed method. */
    public static void afterWorldEditBlockWrite(World world, BlockPos target, boolean succeeded) {
        if (PENDING.get() != null && succeeded) DIRECT_WRITE.set(target.toImmutable());
        if (succeeded) afterWorldEditBlockWrite(world, target);
        else discardQueued(world, target);
    }

    private static void discardQueued(World world, BlockPos target) {
        synchronized (QUEUED) {
            Map<Long, Pending> entries = QUEUED.get(world);
            if (entries != null) {
                entries.remove(target.toLong());
                if (entries.isEmpty()) QUEUED.remove(world);
            }
        }
    }

    @SubscribeEvent
    public static void clearUnwrittenCopies(TickEvent.WorldTickEvent event) {
        if (event.world.isRemote || event.phase != TickEvent.Phase.END) return;
        synchronized (QUEUED) {
            Map<Long, Pending> remaining = QUEUED.remove(event.world);
            if (remaining != null && !remaining.isEmpty())
                log("discarded unwritten fluid copies count=" + remaining.size());
        }
    }

    /** Reapply a source captured by Chunk#setBlockState during WorldEdit //set. */
    private static void reconcileDirectWorldEditWrite(World world, BlockPos target) {
        try {
            if (FFDStoredFluidStates.get(world, target) == null) return;
            IBlockState host = world.getBlockState(target);
            IBlockState wet = WaterloggedBlockApi.withWaterlogged(host, true);
            if (wet != null && !wet.equals(host)
                    && WaterloggedBlockApi.setBlockStateWithoutWaterloggingHook(
                            world, target, wet, 3)) {
                log("direct WorldEdit set retained waterlogged host target=" + target);
            }
        } catch (Throwable error) {
            log("direct WorldEdit state reconciliation failed target=" + target
                    + " error=" + error);
        }
    }

    private static World worldOf(Object extent) throws Exception {
        Object value = extent;
        for (int i = 0; i < 4 && value != null; i++) {
            Method m;
            try { m = value.getClass().getMethod("getWorld"); }
            catch (NoSuchMethodException e) { return value instanceof World ? (World) value : null; }
            m.setAccessible(true);
            value = m.invoke(value);
        }
        return value instanceof World ? (World) value : null;
    }

    private static BlockPos blockPos(Object vector) throws Exception {
        Method x = vector.getClass().getMethod("getBlockX");
        Method y = vector.getClass().getMethod("getBlockY");
        Method z = vector.getClass().getMethod("getBlockZ");
        return new BlockPos(((Number) x.invoke(vector)).intValue(),
                ((Number) y.invoke(vector)).intValue(), ((Number) z.invoke(vector)).intValue());
    }

    private static String className(Object value) {
        return value == null ? "null" : value.getClass().getName();
    }

    private static void log(String message) {
        System.out.println("[Waterlogged/WorldEdit] " + message);
    }

    private static final class Pending {
        final Object sourceExtent, sourcePos;
        final World sourceWorld; final BlockPos source;
        final IBlockState fluidState, hostState; final Fluid fluidType; final boolean waterlogged;
        Pending(Object sourceExtent, Object sourcePos) {
            this(sourceExtent, sourcePos, null, null, null, null, null, false);
        }
        Pending(World world, BlockPos source, IBlockState fluidState, Fluid fluidType,
                IBlockState hostState, boolean waterlogged) {
            this(null, null, world, source, fluidState, fluidType, hostState, waterlogged);
        }
        private Pending(Object sourceExtent, Object sourcePos, World sourceWorld, BlockPos source,
                        IBlockState fluidState, Fluid fluidType, IBlockState hostState,
                        boolean waterlogged) {
            this.sourceExtent = sourceExtent; this.sourcePos = sourcePos;
            this.sourceWorld = sourceWorld; this.source = source;
            this.fluidState = fluidState; this.fluidType = fluidType;
            this.hostState = hostState; this.waterlogged = waterlogged;
        }
    }
}
