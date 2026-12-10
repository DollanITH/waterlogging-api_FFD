package dev.dollanith.waterlogged.mixin;

import dev.dollanith.waterlogged.api.WaterloggedBlockApi;
import dev.dollanith.waterlogged.common.WaterloggedConfig;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraftforge.client.MinecraftForgeClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Let invisible fluid hosts reach the dispatcher in the translucent pass. */
@Mixin(RenderChunk.class)
public abstract class RenderChunkMixin {
    @Unique
    private static boolean waterlogged$isInvisibleHost(IBlockState state) {
        return state.getRenderType() == EnumBlockRenderType.INVISIBLE
                && (WaterloggedBlockApi.canBeWaterlogged(state)
                    || WaterloggedConfig.isAdditionalWaterloggingBlock(state.getBlock()));
    }

    @Redirect(method = "rebuildChunk", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/block/Block;canRenderInLayer("
                    + "Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/BlockRenderLayer;)Z"))
    private boolean waterlogged$fluidLayer(Block block, IBlockState state, BlockRenderLayer layer) {
        // The chunk palette may still be dry while the authoritative fluid packet
        // is present. The dispatcher checks the world position before drawing.
        return layer == BlockRenderLayer.TRANSLUCENT && waterlogged$isInvisibleHost(state)
                || block.canRenderInLayer(state, layer);
    }

    @Redirect(method = "rebuildChunk", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/block/state/IBlockState;getRenderType()Lnet/minecraft/util/EnumBlockRenderType;"))
    private EnumBlockRenderType waterlogged$allowFluidDispatch(IBlockState defaultState) {
        // Vanilla tests the default (dry) state here, not the state at the position.
        if (MinecraftForgeClient.getRenderLayer() == BlockRenderLayer.TRANSLUCENT
                && waterlogged$isInvisibleHost(defaultState)) return EnumBlockRenderType.MODEL;
        return defaultState.getRenderType();
    }
}
