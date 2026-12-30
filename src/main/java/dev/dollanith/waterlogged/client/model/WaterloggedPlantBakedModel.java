package dev.dollanith.waterlogged.client.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import javax.annotation.Nullable;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.block.model.ItemOverrideList;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.client.renderer.vertex.VertexFormatElement;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumFacing;
import net.minecraftforge.client.MinecraftForgeClient;
import net.minecraftforge.common.property.IExtendedBlockState;
import net.minecraftforge.common.property.IUnlistedProperty;
import net.minecraftforge.client.model.pipeline.UnpackedBakedQuad;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import org.apache.logging.log4j.LogManager;
import dev.dollanith.waterlogged.api.WaterloggedBlockApi;
import dev.dollanith.waterlogged.common.block.WaterloggedPlantFluid;

public final class WaterloggedPlantBakedModel implements IBakedModel {
    public static final int FLUID_TINT_INDEX = WaterloggedFluidTint.TINT_INDEX;
    private static final float SOURCE_WATER_SURFACE = 16.0F * (8.0F / 9.0F - 0.001F);
    private static final float FULL_WATER_SURFACE = 16.0F;
    private static final float SIDE_INSET = 0.001F;
    private static final ConcurrentMap<String, Boolean> NULL_QUAD_WARNINGS =
            new ConcurrentHashMap<>();

    private final IBakedModel plantModel;
    private final RenderPart renderPart;
    private final WaterQuadCacheHolder waterQuadCacheHolder;
    private volatile WaterloggedPlantBakedModel fluidOnlyModel;
    private volatile WaterloggedPlantBakedModel hostOnlyModel;

    public WaterloggedPlantBakedModel(IBakedModel plantModel) {
        this(plantModel, RenderPart.COMBINED, new WaterQuadCacheHolder());
    }

    public WaterloggedPlantBakedModel(IBakedModel plantModel, boolean fluidOnly) {
        this(plantModel, fluidOnly ? RenderPart.FLUID_ONLY : RenderPart.COMBINED,
                new WaterQuadCacheHolder());
    }

    private WaterloggedPlantBakedModel(IBakedModel plantModel, RenderPart renderPart,
            WaterQuadCacheHolder waterQuadCacheHolder) {
        this.plantModel = plantModel;
        this.renderPart = renderPart;
        this.waterQuadCacheHolder = waterQuadCacheHolder;
    }

    public IBakedModel getPlantModel() {
        return plantModel;
    }

    public boolean isFluidOnly() {
        return renderPart == RenderPart.FLUID_ONLY;
    }

    public boolean isHostOnly() {
        return renderPart == RenderPart.HOST_ONLY;
    }

    @Nullable
    public Boolean waterFluidIdentity(IBlockState state) {
        if (!(state instanceof IExtendedBlockState)) return null;
        IExtendedBlockState extended = (IExtendedBlockState) state;
        if (!extended.getUnlistedNames().contains(WaterloggedPlantFluid.CONTAINED_FLUID)) return null;
        String containedFluid = extended.getValue(WaterloggedPlantFluid.CONTAINED_FLUID);
        if (containedFluid == null) return null;
        return FluidRegistry.WATER.getName().equals(containedFluid);
    }

    public boolean shouldSplitWaterAndHost(IBlockState state) {
        return renderPart == RenderPart.COMBINED && containsWater(state);
    }

    public WaterloggedPlantBakedModel getFluidOnlyModel() {
        if (isFluidOnly()) return this;
        WaterloggedPlantBakedModel model = fluidOnlyModel;
        if (model == null) {
            synchronized (this) {
                model = fluidOnlyModel;
                if (model == null) {
                    model = new WaterloggedPlantBakedModel(
                            plantModel, RenderPart.FLUID_ONLY, waterQuadCacheHolder);
                    fluidOnlyModel = model;
                }
            }
        }
        return model;
    }

    public WaterloggedPlantBakedModel getHostOnlyModel() {
        if (renderPart == RenderPart.HOST_ONLY) return this;
        WaterloggedPlantBakedModel model = hostOnlyModel;
        if (model == null) {
            synchronized (this) {
                model = hostOnlyModel;
                if (model == null) {
                    model = new WaterloggedPlantBakedModel(
                            plantModel, RenderPart.HOST_ONLY, waterQuadCacheHolder);
                    hostOnlyModel = model;
                }
            }
        }
        return model;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable IBlockState state, @Nullable EnumFacing side, long rand) {
        BlockRenderLayer layer = MinecraftForgeClient.getRenderLayer();
        if (renderPart == RenderPart.FLUID_ONLY) {
            if (layer != BlockRenderLayer.TRANSLUCENT || state == null || !containsWater(state)
                    || side != null) return Collections.emptyList();
            return getUnculledWaterQuads(state);
        }
        if (state == null || layer != BlockRenderLayer.TRANSLUCENT || !containsWater(state)) {
            return renderPart == RenderPart.HOST_ONLY
                    ? Collections.<BakedQuad>emptyList()
                    : withoutNullQuads(state, side, plantModel.getQuads(state, side, rand));
        }

        List<BakedQuad> quads = new ArrayList<>();
        if (renderPart != RenderPart.HOST_ONLY && side == null) {
            quads.addAll(getUnculledWaterQuads(state));
        }
        if (renderPart != RenderPart.FLUID_ONLY
                && state.getBlock().getRenderLayer() == BlockRenderLayer.TRANSLUCENT) {
            quads.addAll(withoutNullQuads(state, side,
                    plantModel.getQuads(state, side, rand)));
        }
        return quads;
    }

    private List<BakedQuad> getUnculledWaterQuads(IBlockState state) {
        // Fluid faces can lie inside the host block. Vanilla's face buckets
        // cull against the whole neighbor and would discard these cavity faces.
        // createWaterQuads already applies the fluid's segment-level visibility.
        List<BakedQuad> quads = new ArrayList<>();
        Map<EnumFacing, List<BakedQuad>> faces = getWaterQuads(state);
        for (EnumFacing face : EnumFacing.values()) {
            quads.addAll(withoutNullQuads(state, face, faces.get(face)));
        }
        return quads;
    }

    private List<BakedQuad> withoutNullQuads(IBlockState state, @Nullable EnumFacing side,
            @Nullable List<BakedQuad> source) {
        if (source == null || source.isEmpty()) {
            return Collections.emptyList();
        }
        boolean hasNull = false;
        for (BakedQuad quad : source) {
            if (quad == null) {
                hasNull = true;
                break;
            }
        }
        if (!hasNull) {
            return source;
        }

        String warningKey = plantModel.getClass().getName() + '|' + state + '|' + side;
        if (NULL_QUAD_WARNINGS.putIfAbsent(warningKey, Boolean.TRUE) == null) {
            LogManager.getLogger("Waterlogged").warn(
                    "Filtered null baked quads from {} for state {} on face {}",
                    plantModel.getClass().getName(), state, side);
        }
        List<BakedQuad> filtered = new ArrayList<>(source.size());
        for (BakedQuad quad : source) {
            if (quad != null) {
                filtered.add(quad);
            }
        }
        return filtered;
    }

    @Override
    public boolean isAmbientOcclusion() {
        if (MinecraftForgeClient.getRenderLayer() == BlockRenderLayer.TRANSLUCENT
                && renderPart != RenderPart.HOST_ONLY) return false;
        return plantModel.isAmbientOcclusion();
    }

    @Override
    public boolean isAmbientOcclusion(IBlockState state) {
        if (MinecraftForgeClient.getRenderLayer() == BlockRenderLayer.TRANSLUCENT
                && state != null && containsWater(state)
                && renderPart != RenderPart.HOST_ONLY) return false;
        return plantModel.isAmbientOcclusion(state);
    }

    @Override
    public boolean isGui3d() {
        return plantModel.isGui3d();
    }

    @Override
    public boolean isBuiltInRenderer() {
        return plantModel.isBuiltInRenderer();
    }

    @Override
    public TextureAtlasSprite getParticleTexture() {
        return plantModel.getParticleTexture();
    }

    @Override
    public ItemCameraTransforms getItemCameraTransforms() {
        return plantModel.getItemCameraTransforms();
    }

    @Override
    public ItemOverrideList getOverrides() {
        return plantModel.getOverrides();
    }

    private boolean containsWater(IBlockState state) {
        return WaterloggedBlockApi.containsWater(state);
    }

    private Map<EnumFacing, List<BakedQuad>> getWaterQuads(IBlockState state) {
        VertexFormat format = DefaultVertexFormats.BLOCK;
        String fluidName = getFluidName(state);
        Fluid fluid = FluidRegistry.getFluid(fluidName);
        if (fluid == null) {
            fluid = FluidRegistry.WATER;
            fluidName = fluid.getName();
        }
        TextureAtlasSprite stillFluid = texture(fluid, false);
        TextureAtlasSprite flowingFluid = texture(fluid, true);
        boolean waterAbove = hasWaterAbove(state);
        float fallback = waterAbove ? FULL_WATER_SURFACE / 16.0F
                : SOURCE_WATER_SURFACE / 16.0F;
        float northWest = getHeight(state, WaterloggedPlantFluid.WATER_NORTH_WEST, fallback);
        float southWest = getHeight(state, WaterloggedPlantFluid.WATER_SOUTH_WEST, fallback);
        float southEast = getHeight(state, WaterloggedPlantFluid.WATER_SOUTH_EAST, fallback);
        float northEast = getHeight(state, WaterloggedPlantFluid.WATER_NORTH_EAST, fallback);
        float flowAngle = getFlowAngle(state);
        boolean northVisible = isVisible(state, WaterloggedPlantFluid.WATER_NORTH_VISIBLE);
        boolean southVisible = isVisible(state, WaterloggedPlantFluid.WATER_SOUTH_VISIBLE);
        boolean westVisible = isVisible(state, WaterloggedPlantFluid.WATER_WEST_VISIBLE);
        boolean eastVisible = isVisible(state, WaterloggedPlantFluid.WATER_EAST_VISIBLE);
        boolean downVisible = isVisible(state, WaterloggedPlantFluid.WATER_DOWN_VISIBLE);
        int northVisibleSegments = visibleSegmentMask(state, EnumFacing.NORTH, northVisible);
        int southVisibleSegments = visibleSegmentMask(state, EnumFacing.SOUTH, southVisible);
        int westVisibleSegments = visibleSegmentMask(state, EnumFacing.WEST, westVisible);
        int eastVisibleSegments = visibleSegmentMask(state, EnumFacing.EAST, eastVisible);
        float offsetX = getOffset(state, WaterloggedPlantFluid.WATER_MODEL_OFFSET_X);
        float offsetY = getOffset(state, WaterloggedPlantFluid.WATER_MODEL_OFFSET_Y);
        float offsetZ = getOffset(state, WaterloggedPlantFluid.WATER_MODEL_OFFSET_Z);
        boolean northOverlay = isOverlay(state, WaterloggedPlantFluid.WATER_NORTH_OVERLAY);
        boolean southOverlay = isOverlay(state, WaterloggedPlantFluid.WATER_SOUTH_OVERLAY);
        boolean westOverlay = isOverlay(state, WaterloggedPlantFluid.WATER_WEST_OVERLAY);
        boolean eastOverlay = isOverlay(state, WaterloggedPlantFluid.WATER_EAST_OVERLAY);
        int cavity = cavityMask(state);
        long shapeKey = cavity;
        if (waterAbove) {
            shapeKey |= 1L << 32;
        }
        if (northVisible) {
            shapeKey |= 1L << 33;
        }
        if (southVisible) {
            shapeKey |= 1L << 34;
        }
        if (westVisible) {
            shapeKey |= 1L << 35;
        }
        if (eastVisible) {
            shapeKey |= 1L << 36;
        }
        if (downVisible) {
            shapeKey |= 1L << 37;
        }
        if (northOverlay) shapeKey |= 1L << 38;
        if (southOverlay) shapeKey |= 1L << 39;
        if (westOverlay) shapeKey |= 1L << 40;
        if (eastOverlay) shapeKey |= 1L << 41;
        shapeKey |= ((long) northVisibleSegments & 15L) << 42;
        shapeKey |= ((long) eastVisibleSegments & 15L) << 46;
        shapeKey |= ((long) southVisibleSegments & 15L) << 50;
        shapeKey |= ((long) westVisibleSegments & 15L) << 54;
        WaterQuadKey key = new WaterQuadKey(fluidName, shapeKey, northWest, southWest, southEast,
                northEast, flowAngle, offsetX, offsetY, offsetZ);
        WaterQuadCache cache = waterQuadCacheHolder.cache;
        if (cache == null || !cache.matches(format)) {
            synchronized (waterQuadCacheHolder) {
                cache = waterQuadCacheHolder.cache;
                if (cache == null || !cache.matches(format)) {
                    cache = new WaterQuadCache(format);
                    waterQuadCacheHolder.cache = cache;
                }
            }
        }
        Map<EnumFacing, List<BakedQuad>> cached = cache.quads.get(key);
        if (cached == null) {
            Map<EnumFacing, List<BakedQuad>> created = createWaterQuads(format, cavity,
                    northWest, southWest, southEast, northEast, flowAngle, waterAbove,
                    northVisible, southVisible, westVisible, eastVisible, downVisible,
                    northVisibleSegments, eastVisibleSegments, southVisibleSegments, westVisibleSegments,
                    northOverlay, southOverlay, westOverlay, eastOverlay,
                    offsetX, offsetY, offsetZ, stillFluid, flowingFluid,
                    texture(FluidRegistry.WATER, false, "minecraft:blocks/water_overlay"));
            Map<EnumFacing, List<BakedQuad>> existing = cache.quads.putIfAbsent(key, created);
            cached = existing == null ? created : existing;
        }
        return cached;
    }

    private static String getFluidName(IBlockState state) {
        if (state instanceof IExtendedBlockState) {
            String value = ((IExtendedBlockState) state)
                    .getValue(WaterloggedPlantFluid.CONTAINED_FLUID);
            if (value != null && !value.isEmpty()) {
                return value;
            }
        }
        return FluidRegistry.WATER.getName();
    }

    private static TextureAtlasSprite texture(Fluid fluid, boolean flowing) {
        return texture(fluid, flowing, null);
    }

    private static TextureAtlasSprite texture(Fluid fluid, boolean flowing, @Nullable String override) {
        if (override != null) {
            return Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(override);
        }
        String location;
        if (fluid == FluidRegistry.WATER) {
            location = flowing ? "minecraft:blocks/water_flow"
                    : "minecraft:blocks/water_still";
        } else {
            FluidStack stack = new FluidStack(fluid, Fluid.BUCKET_VOLUME);
            net.minecraft.util.ResourceLocation resource = flowing
                    ? fluid.getFlowing(stack) : fluid.getStill(stack);
            location = resource == null ? (flowing
                    ? "minecraft:blocks/water_flow"
                    : "minecraft:blocks/water_still") : resource.toString();
        }
        return Minecraft.getMinecraft().getTextureMapBlocks().getAtlasSprite(location);
    }

    private static float getHeight(IBlockState state,
                                   net.minecraftforge.common.property.IUnlistedProperty<Float> property,
                                   float fallback) {
        if (state instanceof IExtendedBlockState) {
            Float value = ((IExtendedBlockState) state).getValue(property);
            if (value != null) {
                return Math.max(0.0F, Math.min(1.0F,
                        value - (hasWaterAbove(state) ? 0.0F : 0.001F)));
            }
        }
        return fallback;
    }

    private static boolean hasWaterAbove(IBlockState state) {
        return state instanceof IExtendedBlockState
                && Boolean.TRUE.equals(((IExtendedBlockState) state)
                        .getValue(WaterloggedPlantFluid.WATER_ABOVE));
    }

    private static float getFlowAngle(IBlockState state) {
        if (state instanceof IExtendedBlockState) {
            Float angle = ((IExtendedBlockState) state).getValue(WaterloggedPlantFluid.WATER_FLOW_ANGLE);
            if (angle != null) return angle;
        }
        return -1000.0F;
    }

    private static boolean isVisible(IBlockState state,
                                     net.minecraftforge.common.property.IUnlistedProperty<Boolean> property) {
        return !(state instanceof IExtendedBlockState)
                || !Boolean.FALSE.equals(((IExtendedBlockState) state).getValue(property));
    }

    private static boolean isOverlay(IBlockState state,
            net.minecraftforge.common.property.IUnlistedProperty<Boolean> property) {
        return state instanceof IExtendedBlockState
                && Boolean.TRUE.equals(((IExtendedBlockState) state).getValue(property));
    }

    private static float getOffset(IBlockState state,
                                   net.minecraftforge.common.property.IUnlistedProperty<Float> property) {
        if (state instanceof IExtendedBlockState) {
            Float value = ((IExtendedBlockState) state).getValue(property);
            if (value != null) {
                return value;
            }
        }
        return 0.0F;
    }

    private Map<EnumFacing, List<BakedQuad>> createWaterQuads(VertexFormat format, int cavity,
                                                                float northWest, float southWest,
                                                                float southEast, float northEast,
                                                                float flowAngle,
                                                                boolean waterAbove,
                                                                boolean northVisible,
                                                                boolean southVisible,
                                                                boolean westVisible,
                                                                boolean eastVisible,
                                                                boolean downVisible,
                                                                int northVisibleSegments,
                                                                int eastVisibleSegments,
                                                                int southVisibleSegments,
                                                                int westVisibleSegments,
                                                                boolean northOverlay,
                                                                boolean southOverlay,
                                                                boolean westOverlay,
                                                                boolean eastOverlay,
                                                                float offsetX,
                                                                float offsetY,
                                                                float offsetZ,
                                                                TextureAtlasSprite stillFluid,
                                                                TextureAtlasSprite flowingFluid,
                                                                TextureAtlasSprite waterOverlay) {
        Map<EnumFacing, List<BakedQuad>> quads = new EnumMap<>(EnumFacing.class);
        float x0 = -offsetX;
        float x1 = 1.0F - offsetX;
        float y0 = -offsetY;
        float z0 = -offsetZ;
        float z1 = 1.0F - offsetZ;
        float westX = x0 + SIDE_INSET;
        float eastX = x1 - SIDE_INSET;
        float northZ = z0 + SIDE_INSET;
        float southZ = z1 - SIDE_INSET;
        TextureAtlasSprite topSprite = flowAngle > -999.0F ? flowingFluid : stillFluid;
        float u0 = 0.0F, v0 = 0.0F, u1 = 0.0F, v1 = 16.0F;
        float u2 = 16.0F, v2 = 16.0F, u3 = 16.0F, v3 = 0.0F;
        if (flowAngle > -999.0F) {
            // Keep the same rotated flow UVs as BlockFluidRenderer's top face.
            float sin = (float) Math.sin(flowAngle) * 0.25F;
            float cos = (float) Math.cos(flowAngle) * 0.25F;
            u0 = 8.0F + (-cos - sin) * 16.0F;
            v0 = 8.0F + (-cos + sin) * 16.0F;
            u1 = 8.0F + (-cos + sin) * 16.0F;
            v1 = 8.0F + (cos + sin) * 16.0F;
            u2 = 8.0F + (cos + sin) * 16.0F;
            v2 = 8.0F + (cos - sin) * 16.0F;
            u3 = 8.0F + (cos - sin) * 16.0F;
            v3 = 8.0F + (-cos - sin) * 16.0F;
        }
        Vertex topNorthWest = vertex(x0, northWest - offsetY, z0, u0, v0);
        Vertex topSouthWest = vertex(x0, southWest - offsetY, z1, u1, v1);
        Vertex topSouthEast = vertex(x1, southEast - offsetY, z1, u2, v2);
        Vertex topNorthEast = vertex(x1, northEast - offsetY, z0, u3, v3);
        if (cavity != 0) {
            boolean lower = (cavity & 16) != 0;
            float floor = lower ? y0 : y0 + 0.5F;
            float ceiling = floor + 0.5F;
            for (EnumFacing face : EnumFacing.values()) quads.put(face, new ArrayList<>());
            EnumFacing[] directions = {EnumFacing.NORTH, EnumFacing.EAST, EnumFacing.SOUTH, EnumFacing.WEST};
            boolean[] visible = {northVisible, eastVisible, southVisible, westVisible};
            int[] visibleSegments = {northVisibleSegments, eastVisibleSegments,
                    southVisibleSegments, westVisibleSegments};
            boolean[] overlay = {northOverlay, eastOverlay, southOverlay, westOverlay};
            for (int i = 0; i < 4; i++) {
                if ((cavity & (1 << i)) == 0) continue;
                float x = (i & 1) * 0.5F;
                float z = (i >> 1) * 0.5F;
                Vertex[] top = new Vertex[4];
                Vertex[] bottom = new Vertex[4];
                float maxHeight = floor;
                for (int j = 0; j < 4; j++) {
                    float u = x + (j == 1 || j == 2 ? 0.5F : 0);
                    float v = z + (j >= 2 ? 0.5F : 0);
                    Vertex p = mix(mix(topNorthWest, topNorthEast, u), mix(topSouthWest, topSouthEast, u), v);
                    float h = Math.max(floor, Math.min(ceiling, p.y));
                    maxHeight = Math.max(maxHeight, h);
                    top[j] = vertex(p.x, h, p.z, p.u, p.v);
                    bottom[j] = vertex(p.x, floor, p.z, u * 16, v * 16);
                }
                if (maxHeight <= floor) continue;
                if ((lower || !waterAbove)) quads.get(EnumFacing.UP).add(createQuad(format,
                        EnumFacing.UP, topSprite, top[0], top[3], top[2], top[1]));
                if (lower && downVisible) quads.get(EnumFacing.DOWN).add(createQuad(format,
                        EnumFacing.DOWN, stillFluid, bottom[0], bottom[1], bottom[2], bottom[3]));
                // Emit exposed block edges and the water surface against the stair
                // riser. Omitting the internal cavity edges leaves visible holes
                // where the liquid meets the stair's own solid quadrants.
                boolean[] outer = {z == 0, x > 0, z > 0, x == 0};
                float[] starts = {x, z, 0.5F - x, 0.5F - z};
                int[] adjacentQuadrant = {i - 2, i + 1, i + 2, i - 1};
                for (int j = 0; j < 4; j++) {
                    if (outer[j]) {
                        int segment = (j == 0 || j == 2) ? (i & 1) : (i >> 1);
                        int verticalHalf = lower ? 0 : 1;
                        if ((visibleSegments[j] & (1 << (verticalHalf * 2 + segment))) == 0) continue;
                    } else if (adjacentQuadrant[j] >= 0 && adjacentQuadrant[j] < 4
                            && (cavity & (1 << adjacentQuadrant[j])) != 0) {
                        // There is liquid in both half-block cells, so their shared
                        // edge is internal and must stay open.
                        continue;
                    }
                    EnumFacing face = directions[j];
                    int next = (j + 1) % 4;
                    if (top[j].y == floor && top[next].y == floor) continue;
                    float u = starts[j] * 8;
                    TextureAtlasSprite sideTexture = !outer[j] || overlay[j]
                            ? waterOverlay : flowingFluid;
                    quads.get(face).add(createQuad(format, face, sideTexture,
                            edge(bottom[j], face, u, y0), edge(top[j], face, u, y0),
                            edge(top[next], face, u + 4, y0), edge(bottom[next], face, u + 4, y0)));
                }
            }
            return quads;
        }
        if (waterAbove) {
            quads.put(EnumFacing.UP, Collections.<BakedQuad>emptyList());
        } else {
            // One top face avoids coplanar front/back quads flickering under translucent sorting.
            quads.put(EnumFacing.UP, Collections.singletonList(
                    createQuad(format, EnumFacing.UP, topSprite,
                            topNorthWest, topSouthWest, topSouthEast, topNorthEast)));
        }
        if (downVisible) {
            quads.put(EnumFacing.DOWN, Collections.singletonList(createQuad(format, EnumFacing.DOWN, stillFluid,
                    vertex(x0, y0, z0, 0.0F, 0.0F),
                    vertex(x1, y0, z0, 16.0F, 0.0F),
                    vertex(x1, y0, z1, 16.0F, 16.0F),
                    vertex(x0, y0, z1, 0.0F, 16.0F))));
        } else {
            quads.put(EnumFacing.DOWN, Collections.<BakedQuad>emptyList());
        }
        if (northVisible) {
            quads.put(EnumFacing.NORTH, createSideQuads(format, EnumFacing.NORTH,
                    flowingFluid, northOverlay ? waterOverlay : null,
                    vertex(x0, y0, northZ, 0.0F, 8.0F),
                    vertex(x0, northWest - offsetY, northZ, 0.0F, (1.0F - northWest) * 8.0F),
                    vertex(x1, northEast - offsetY, northZ, 8.0F, (1.0F - northEast) * 8.0F),
                    vertex(x1, y0, northZ, 8.0F, 8.0F)));
        } else {
            quads.put(EnumFacing.NORTH, Collections.<BakedQuad>emptyList());
        }
        if (southVisible) {
            quads.put(EnumFacing.SOUTH, createSideQuads(format, EnumFacing.SOUTH,
                    flowingFluid, southOverlay ? waterOverlay : null,
                    vertex(x0, y0, southZ, 8.0F, 8.0F),
                    vertex(x1, y0, southZ, 0.0F, 8.0F),
                    vertex(x1, southEast - offsetY, southZ, 0.0F, (1.0F - southEast) * 8.0F),
                    vertex(x0, southWest - offsetY, southZ, 8.0F, (1.0F - southWest) * 8.0F)));
        } else {
            quads.put(EnumFacing.SOUTH, Collections.<BakedQuad>emptyList());
        }
        if (westVisible) {
            quads.put(EnumFacing.WEST, createSideQuads(format, EnumFacing.WEST,
                    flowingFluid, westOverlay ? waterOverlay : null,
                    vertex(westX, y0, z0, 8.0F, 8.0F),
                    vertex(westX, y0, z1, 0.0F, 8.0F),
                    vertex(westX, southWest - offsetY, z1, 0.0F, (1.0F - southWest) * 8.0F),
                    vertex(westX, northWest - offsetY, z0, 8.0F, (1.0F - northWest) * 8.0F)));
        } else {
            quads.put(EnumFacing.WEST, Collections.<BakedQuad>emptyList());
        }
        if (eastVisible) {
            quads.put(EnumFacing.EAST, createSideQuads(format, EnumFacing.EAST,
                    flowingFluid, eastOverlay ? waterOverlay : null,
                    vertex(eastX, y0, z0, 0.0F, 8.0F),
                    vertex(eastX, northEast - offsetY, z0, 0.0F, (1.0F - northEast) * 8.0F),
                    vertex(eastX, southEast - offsetY, z1, 8.0F, (1.0F - southEast) * 8.0F),
                    vertex(eastX, y0, z1, 8.0F, 8.0F)));
        } else {
            quads.put(EnumFacing.EAST, Collections.<BakedQuad>emptyList());
        }
        return quads;
    }

    // Bits 0..3 mark open NW, NE, SW, SE quadrants. Bit 4 selects the lower half.
    private static int cavityMask(IBlockState state) {
        return WaterloggedPlantFluid.getFluidCavityMask(state);
    }

    private static int visibleSegmentMask(IBlockState state, EnumFacing face, boolean fallbackVisible) {
        if (state instanceof IExtendedBlockState) {
            IExtendedBlockState extended = (IExtendedBlockState) state;
            IUnlistedProperty<Integer> property;
            switch (face) {
                case NORTH: property = WaterloggedPlantFluid.WATER_NORTH_VISIBLE_SEGMENTS; break;
                case SOUTH: property = WaterloggedPlantFluid.WATER_SOUTH_VISIBLE_SEGMENTS; break;
                case WEST: property = WaterloggedPlantFluid.WATER_WEST_VISIBLE_SEGMENTS; break;
                case EAST: property = WaterloggedPlantFluid.WATER_EAST_VISIBLE_SEGMENTS; break;
                default: return fallbackVisible ? 15 : 0;
            }
            if (extended.getUnlistedNames().contains(property)) {
                Integer value = extended.getValue(property);
                if (value != null) return value;
            }
        }
        return fallbackVisible ? 15 : 0;
    }

    private static Vertex mix(Vertex a, Vertex b, float t) {
        return vertex(a.x + t * (b.x - a.x), a.y + t * (b.y - a.y), a.z + t * (b.z - a.z),
                a.u + t * (b.u - a.u), a.v + t * (b.v - a.v));
    }

    private static Vertex edge(Vertex p, EnumFacing face, float u, float y0) {
        return vertex(p.x - face.getXOffset() * SIDE_INSET, p.y, p.z - face.getZOffset() * SIDE_INSET,
                u, (1 + y0 - p.y) * 8);
    }

    private static Vertex vertex(float x, float y, float z, float u, float v) {
        return new Vertex(x, y, z, u, v);
    }

    private static List<BakedQuad> createSideQuads(VertexFormat format, EnumFacing face,
            TextureAtlasSprite texture, @Nullable TextureAtlasSprite overlay,
            Vertex first, Vertex second, Vertex third, Vertex fourth) {
        // BlockFluidRenderer selects the overlay INSTEAD of the flowing sprite.
        // Two coplanar translucent quads fight for depth and sorting order.
        return Collections.singletonList(createQuad(format, face,
                overlay == null ? texture : overlay, first, second, third, fourth));
    }

    private static BakedQuad createQuad(VertexFormat format, EnumFacing face, TextureAtlasSprite texture,
                                        Vertex first, Vertex second, Vertex third, Vertex fourth) {
        return createQuad(format, face, texture, true, first, second, third, fourth);
    }

    private static BakedQuad createQuad(VertexFormat format, EnumFacing face, TextureAtlasSprite texture,
                                        boolean diffuseLighting,
                                        Vertex first, Vertex second, Vertex third, Vertex fourth) {
        UnpackedBakedQuad.Builder builder = new UnpackedBakedQuad.Builder(format);
        builder.setQuadOrientation(face);
        builder.setQuadTint(FLUID_TINT_INDEX);
        builder.setTexture(texture);
        builder.setApplyDiffuseLighting(diffuseLighting);
        Vertex[] vertices = {first, second, third, fourth};
        for (Vertex vertex : vertices) {
            putVertex(builder, format, face, texture, vertex);
        }
        return builder.build();
    }

    private static void putVertex(UnpackedBakedQuad.Builder builder, VertexFormat format,
                                  EnumFacing face, TextureAtlasSprite texture, Vertex vertex) {
        for (int elementIndex = 0; elementIndex < format.getElementCount(); elementIndex++) {
            VertexFormatElement element = format.getElement(elementIndex);
            switch (element.getUsage()) {
                case POSITION:
                    builder.put(elementIndex, vertex.x, vertex.y, vertex.z, 1.0F);
                    break;
                case COLOR:
                    builder.put(elementIndex, 1.0F, 1.0F, 1.0F, 1.0F);
                    break;
                case NORMAL:
                    builder.put(elementIndex, face.getXOffset(), face.getYOffset(),
                            face.getZOffset(), 0.0F);
                    break;
                case UV:
                    if (element.getIndex() == 0) {
                        builder.put(elementIndex, texture.getInterpolatedU(vertex.u),
                                texture.getInterpolatedV(vertex.v), 0.0F, 1.0F);
                    } else {
                        builder.put(elementIndex);
                    }
                    break;
                default:
                    builder.put(elementIndex);
                    break;
            }
        }
    }

    private static final class WaterQuadCache {
        private final VertexFormat format;
        private final int elementCount;
        private final int integerSize;
        private final ConcurrentMap<WaterQuadKey, Map<EnumFacing, List<BakedQuad>>> quads =
                new ConcurrentHashMap<>();

        private WaterQuadCache(VertexFormat format) {
            this.format = format;
            this.elementCount = format.getElementCount();
            this.integerSize = format.getIntegerSize();
        }

        private boolean matches(VertexFormat current) {
            return format == current
                    && elementCount == current.getElementCount()
                    && integerSize == current.getIntegerSize();
        }
    }

    private static final class WaterQuadCacheHolder {
        private volatile WaterQuadCache cache;
    }

    private enum RenderPart {
        COMBINED,
        FLUID_ONLY,
        HOST_ONLY
    }

    private static final class WaterQuadKey {
        private final String fluid;
        private final long shape;
        private final int northWest;
        private final int southWest;
        private final int southEast;
        private final int northEast;
        private final int flowAngle;
        private final int offsetX;
        private final int offsetY;
        private final int offsetZ;

        private WaterQuadKey(String fluid, long shape, float northWest, float southWest, float southEast,
                float northEast, float flowAngle, float offsetX, float offsetY, float offsetZ) {
            this.fluid = fluid;
            this.shape = shape;
            this.northWest = Float.floatToIntBits(northWest);
            this.southWest = Float.floatToIntBits(southWest);
            this.southEast = Float.floatToIntBits(southEast);
            this.northEast = Float.floatToIntBits(northEast);
            this.flowAngle = Float.floatToIntBits(flowAngle);
            this.offsetX = Float.floatToIntBits(offsetX);
            this.offsetY = Float.floatToIntBits(offsetY);
            this.offsetZ = Float.floatToIntBits(offsetZ);
        }

        @Override
        public boolean equals(Object object) {
            if (this == object) {
                return true;
            }
            if (!(object instanceof WaterQuadKey)) {
                return false;
            }
            WaterQuadKey other = (WaterQuadKey) object;
            return fluid.equals(other.fluid) && shape == other.shape && northWest == other.northWest
                    && southWest == other.southWest && southEast == other.southEast
                    && northEast == other.northEast && flowAngle == other.flowAngle
                    && offsetX == other.offsetX
                    && offsetY == other.offsetY && offsetZ == other.offsetZ;
        }

        @Override
        public int hashCode() {
            int result = fluid.hashCode();
            result = 31 * result + (int) (shape ^ shape >>> 32);
            result = 31 * result + northWest;
            result = 31 * result + southWest;
            result = 31 * result + southEast;
            result = 31 * result + northEast;
            result = 31 * result + flowAngle;
            result = 31 * result + offsetX;
            result = 31 * result + offsetY;
            return 31 * result + offsetZ;
        }
    }

    private static final class Vertex {
        private final float x;
        private final float y;
        private final float z;
        private final float u;
        private final float v;

        private Vertex(float x, float y, float z, float u, float v) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.u = u;
            this.v = v;
        }
    }
}
