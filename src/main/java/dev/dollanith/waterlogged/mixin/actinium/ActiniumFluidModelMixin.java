package dev.dollanith.waterlogged.mixin.actinium;

import com.dhj.actinium.render.terrain.compile.ChunkBlockRendererRouter;
import com.dhj.actinium.render.terrain.compile.ChunkBufferBuilder;
import com.dhj.actinium.world.cloned.ActiniumBlockAccess;
import dev.dollanith.waterlogged.client.model.WaterloggedPlantBakedModel;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.BlockModelRenderer;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Route our additional model calls through the same encoder as Actinium terrain. */
@Mixin(BlockModelRenderer.class)
public abstract class ActiniumFluidModelMixin {
    @Inject(method = "renderModel(Lnet/minecraft/world/IBlockAccess;Lnet/minecraft/client/renderer/block/model/IBakedModel;Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/client/renderer/BufferBuilder;Z)Z",
            at = @At("HEAD"), cancellable = true)
    private void waterlogged$renderActiniumFluid(IBlockAccess world, IBakedModel model,
            IBlockState state, BlockPos pos, BufferBuilder buffer, boolean checkSides,
            CallbackInfoReturnable<Boolean> result) {
        // Actinium wraps vanilla dispatcher call sites, not the call added by our
        // dispatcher mixin. Writing vanilla vertices here loses shader identity.
        if (!(model instanceof WaterloggedPlantBakedModel)
                || !ChunkBlockRendererRouter.shouldUseFastRenderer(world, buffer)) return;
        ChunkBufferBuilder chunkBuffer = (ChunkBufferBuilder) buffer;
        result.setReturnValue(chunkBuffer.getContext().getBlockRenderer().renderModel(
                model, state, pos, (ActiniumBlockAccess) world, chunkBuffer.getLayer(),
                chunkBuffer.isAllowRenderPassOptimization()));
    }
}