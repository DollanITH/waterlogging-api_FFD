package dev.dollanith.waterlogged.mixin.actinium;

import com.dhj.actinium.world.cloned.ActiniumBlockAccess;
import dev.dollanith.waterlogged.api.WaterloggedBlockApi;
import dev.dollanith.waterlogged.client.model.WaterloggedPlantBakedModel;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.BlockModelShapes;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldType;
import net.minecraft.world.IBlockAccess;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Split fluid at the fast terrain entry, which bypasses BlockModelRenderer. */
@Pseudo
@Mixin(targets = "com.dhj.actinium.render.terrain.compile.pipeline.VintageBlockRenderer", remap = false)
public abstract class ActiniumTerrainFluidModelMixin {
    @Shadow(remap = false) @Final private BlockModelShapes shapes;
    @Shadow(remap = false) private IBakedModel preparedModel;

    @Shadow(remap = false)
    public abstract boolean renderModel(IBakedModel model, IBlockState state, BlockPos pos,
            ActiniumBlockAccess world, BlockRenderLayer layer, boolean optimize);

    @Inject(method = "renderBlock(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/math/BlockPos;Lcom/dhj/actinium/world/cloned/ActiniumBlockAccess;Lnet/minecraft/util/BlockRenderLayer;Z)V",
            at = @At("HEAD"), cancellable = true, remap = false, require = 1)
    private void waterlogged$splitTerrainFluid(IBlockState state, BlockPos pos,
            ActiniumBlockAccess world, BlockRenderLayer layer, boolean optimize, CallbackInfo callback) {
        // renderModel sets preparedModel while calling renderBlock; let those
        // explicit fluid/host passes proceed without recursively splitting them.
        if (preparedModel != null || layer != BlockRenderLayer.TRANSLUCENT) return;
        IBlockAccess access = (IBlockAccess) world;
        if (access.getWorldType() != WorldType.DEBUG_ALL_BLOCK_STATES) {
            state = state.getActualState(world, pos);
        }
        IBakedModel model = shapes.getModelForState(state);
        if (!(model instanceof WaterloggedPlantBakedModel)) return;
        Boolean rendered = waterlogged$split((WaterloggedPlantBakedModel) model, state, pos, world, layer, optimize);
        if (rendered != null) callback.cancel();
    }

    @Inject(method = "renderModel(Lnet/minecraft/client/renderer/block/model/IBakedModel;Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/math/BlockPos;Lcom/dhj/actinium/world/cloned/ActiniumBlockAccess;Lnet/minecraft/util/BlockRenderLayer;Z)Z",
            at = @At("HEAD"), cancellable = true, remap = false, require = 1)
    private void waterlogged$splitPrepared(IBakedModel model, IBlockState state, BlockPos pos,
            ActiniumBlockAccess world, BlockRenderLayer layer, boolean optimize,
            CallbackInfoReturnable<Boolean> callback) {
        if (layer != BlockRenderLayer.TRANSLUCENT || !(model instanceof WaterloggedPlantBakedModel)) return;
        WaterloggedPlantBakedModel wrapped = (WaterloggedPlantBakedModel) model;
        if (wrapped.isFluidOnly() || wrapped.isHostOnly()) return;
        Boolean rendered = waterlogged$split(wrapped, state, pos, world, layer, optimize);
        if (rendered != null) callback.setReturnValue(rendered);
    }

    private Boolean waterlogged$split(WaterloggedPlantBakedModel model, IBlockState state, BlockPos pos,
            ActiniumBlockAccess world, BlockRenderLayer layer, boolean optimize) {
        IBlockAccess access = (IBlockAccess) world;
        if (access.getWorldType() != WorldType.DEBUG_ALL_BLOCK_STATES) {
            state = state.getActualState(access, pos);
        }
        IBlockState extended = state.getBlock().getExtendedState(state, world, pos);
        if (model.waterFluidIdentity(extended) == null) {
            extended = WaterloggedBlockApi.getExtendedState(extended, world, pos);
        }
        if (!model.shouldSplitWaterAndHost(extended)) return null;
        boolean rendered = renderModel(model.getFluidOnlyModel(), extended, pos, world, layer, optimize);
        if (state.getBlock().getRenderLayer() == BlockRenderLayer.TRANSLUCENT) {
            rendered |= renderModel(model.getHostOnlyModel(), extended, pos, world, layer, optimize);
        }
        return rendered;
    }
}
