package dev.dollanith.waterlogged.mixin;

import dev.dollanith.waterlogged.api.WaterloggedBlockApi;
import dev.dollanith.waterlogged.api.WaterloggedDefaultState;
import net.minecraft.block.Block;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockStateContainer.class)
public abstract class BlockStateContainerMixin {
    @ModifyVariable(method = "<init>(Lnet/minecraft/block/Block;[Lnet/minecraft/block/properties/IProperty;)V",
            at = @At("HEAD"), argsOnly = true, index = 2)
    private static IProperty<?>[] waterlogged$properties(IProperty<?>[] properties, Block block) {
        return WaterloggedBlockApi.appendUniversalWaterloggedProperty(block, properties);
    }

    @Inject(method = "getBaseState", at = @At("RETURN"), cancellable = true)
    private void waterlogged$defaultDryState(CallbackInfoReturnable<IBlockState> result) {
        result.setReturnValue(WaterloggedDefaultState.dry(result.getReturnValue()));
    }
}
