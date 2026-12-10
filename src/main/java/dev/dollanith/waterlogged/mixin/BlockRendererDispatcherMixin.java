package dev.dollanith.waterlogged.mixin;

import dev.dollanith.waterlogged.api.WaterloggedBlockApi;
import dev.dollanith.waterlogged.client.model.WaterloggedPlantBakedModel;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.BlockModelShapes;
import net.minecraft.client.renderer.BlockModelRenderer;
import net.minecraft.client.renderer.BlockRendererDispatcher;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.client.MinecraftForgeClient;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Render contained fluid for hosts whose block render type bypasses baked models. */
@Mixin(BlockRendererDispatcher.class)
public abstract class BlockRendererDispatcherMixin {
    @Shadow @Final private BlockModelRenderer blockModelRenderer;
    @Shadow @Final private BlockModelShapes blockModelShapes;
    @Unique
    private volatile WaterloggedPlantBakedModel waterlogged$fluidModel;

    @Inject(method = "onResourceManagerReload", at = @At("RETURN"))
    private void waterlogged$clearFluidModel(IResourceManager resources, CallbackInfo callback) {
        waterlogged$fluidModel = null;
    }

    @Inject(method = "renderBlock", at = @At("HEAD"), cancellable = true)
    private void waterlogged$renderNonModelFluid(IBlockState state, BlockPos pos,
            IBlockAccess world, BufferBuilder buffer,
            CallbackInfoReturnable<Boolean> result) {
        if (MinecraftForgeClient.getRenderLayer() != BlockRenderLayer.TRANSLUCENT
                || state.getRenderType() == EnumBlockRenderType.MODEL
                || !WaterloggedBlockApi.isWaterlogged(world, pos)
                || WaterloggedBlockApi.getContainedFluid(world, pos) == null) {
            return;
        }

        IBlockState renderState = WaterloggedBlockApi.getExtendedState(state, world, pos);
        WaterloggedPlantBakedModel model = waterlogged$fluidModel;
        if (model == null) {
            model = new WaterloggedPlantBakedModel(
                    blockModelShapes.getModelManager().getMissingModel(), true);
            waterlogged$fluidModel = model;
        }
        result.setReturnValue(blockModelRenderer.renderModel(
                world, model, renderState, pos, buffer, true));
    }
}
