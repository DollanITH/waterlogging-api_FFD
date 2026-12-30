package dev.dollanith.waterlogged.common.fluid;

import dev.dollanith.waterlogged.api.WaterloggedBlockApi;
import dev.dollanith.waterlogged.common.WaterloggedConfig;
import dev.dollanith.waterlogged.common.block.WaterloggedPlantFluid;
import dev.dollanith.waterlogged.common.fluid.FFDFluidloggedData;
import dev.dollanith.waterlogged.common.fluid.FFDStoredFluidStates;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Shared vanilla / Sponge write policy. Recursive writes stay inside the loader's normal tracking path. */
public final class WaterloggedWorldHooks {
    private WaterloggedWorldHooks() {}
    public static void preserveFluid(World world, BlockPos pos, IBlockState next, int flags,
            CallbackInfoReturnable<Boolean> result) {
        if (WaterloggedBlockApi.isInternalStateWrite()) return;
        // Client block writes include authoritative server updates. Reapplying
        // the old contained fluid here can turn a received dry host wet again.
        if (world.isRemote) return;
        IBlockState old = world.getBlockState(pos);
        if (old == next) return;

        boolean oldWaterlogged = WaterloggedBlockApi.isWaterlogged(world, pos);
        Fluid existing = WaterloggedBlockApi.getContainedFluid(world, pos);
        Fluid incoming = WaterloggedBlockApi.getFluidForBlock(next.getBlock());
        if (incoming != null && existing != null) {
            if (oldWaterlogged) {
                if (incoming != existing) {
                    result.setReturnValue(false);
                    return;
                }
                // A host without a real waterlogged property keeps the fluid level in
                // FFDStoredFluidStates. Refresh that side state when vanilla fluid ticks
                // write a new flowing level into the same host.
                if (WaterloggedBlockApi.withWaterlogged(old, false) == null) {
                    IBlockState persisted = incoming == FluidRegistry.WATER
                            ? WaterloggedBlockApi.sourceState(incoming) : next;
                    FFDStoredFluidStates.set(world, pos, persisted);
                    FFDFluidloggedData.set(world, pos, incoming);
                    world.scheduleUpdate(pos, old.getBlock(),
                            WaterloggedBlockApi.fluidTickRate(world, incoming));
                }
                result.setReturnValue(true);
                return;
            }
        }

        IBlockState wet;
        IBlockState fluidState;
        if (next.getBlock() == Blocks.AIR && oldWaterlogged) {
            fluidState = WaterloggedBlockApi.getFluidState(world, pos);
            if (fluidState == null || fluidState.getBlock() == Blocks.AIR) return;
            next = fluidState;
            wet = null;
        } else {
            if (incoming != null && !oldWaterlogged
                    && (WaterloggedBlockApi.canBeWaterlogged(old)
                            || WaterloggedConfig.isAdditionalWaterloggingBlock(world, old.getBlock()))) {
                BlockPos origin = WaterloggedBlockApi.getActiveFlowOrigin(world);
                boolean sourceWrite = WaterloggedPlantFluid.isSourceFluid(next);
                // Keep real vanilla flow direction and collision checks, but
                // store still water inside the host as required by waterlogging.
                if (WaterloggedConfig.isFluidAllowed(world, incoming)
                        && (incoming != FluidRegistry.WATER || sourceWrite)
                        && (incoming != FluidRegistry.WATER || !WaterloggedConfig.isAdditionalWaterloggingBlock(world, old.getBlock()))
                        && WaterloggedBlockApi.setContainedFluid(world, pos, old, incoming, flags)) {
                    result.setReturnValue(true);
                } else {
                    result.setReturnValue(false);
                }
                return;
            } else if (existing != null && WaterloggedConfig.isFluidAllowed(world, existing)
                    && WaterloggedPlantFluid.isSourceFluid(
                            WaterloggedBlockApi.getFluidState(world, pos))) {
                wet = WaterloggedBlockApi.withWaterlogged(next, true);
                if (wet == null && WaterloggedConfig.isAdditionalWaterloggingBlock(world, next.getBlock())) {
                    wet = next;
                }
                fluidState = WaterloggedBlockApi.getFluidState(world, pos);
            } else {
                return;
            }
            if (wet == null || fluidState == null) return;
            next = wet;
        }

        if (WaterloggedBlockApi.setBlockStateWithoutWaterloggingHook(world, pos, next, flags)) {
            if (wet == null) {
                FFDStoredFluidStates.remove(world, pos);
                FFDFluidloggedData.set(world, pos, null);
                Fluid restored = WaterloggedBlockApi.getFluidForBlock(next.getBlock());
                if (restored != null) {
                    world.scheduleUpdate(pos, next.getBlock(),
                            WaterloggedBlockApi.fluidTickRate(world, restored));
                    world.notifyNeighborsOfStateChange(pos, next.getBlock(), false);
                }
            } else if (WaterloggedBlockApi.withWaterlogged(next, false) != null) {
                Fluid fluid = WaterloggedBlockApi.getFluidForBlock(fluidState.getBlock());
                // Persist the actual flowing state for every converted host. The
                // universal waterlogged property is a render/state view and is
                // not sufficient to retain diffusion levels across chunk reload.
                FFDStoredFluidStates.set(world, pos, fluidState);
                FFDFluidloggedData.set(world, pos, fluid);
                world.scheduleUpdate(pos, next.getBlock(),
                        WaterloggedBlockApi.fluidTickRate(world, fluid));
            } else {
                FFDStoredFluidStates.set(world, pos, fluidState);
                world.scheduleUpdate(pos, next.getBlock(),
                        WaterloggedBlockApi.fluidTickRate(world,
                                WaterloggedBlockApi.getFluidForBlock(fluidState.getBlock())));
            }
            if (next.getBlock() == old.getBlock() && !old.equals(next)
                    && next.getBlock() instanceof net.minecraft.block.BlockTrapDoor) {
                WaterloggedBlockApi.refreshTrapDoorContainedFluid(world, pos, next);
            }
            result.setReturnValue(true);
        } else {
            result.setReturnValue(false);
        }
    }
    /** Select replacement before Sponge commits a removal; clear records only after a successful write. */
    public static IBlockState removalState(World world, BlockPos pos, IBlockState replacement) {
        if (world.isRemote || WaterloggedBlockApi.isInternalStateWrite()
                || replacement.getBlock() != Blocks.AIR
                || !WaterloggedBlockApi.isConfirmedWaterlogged(world, pos)) return replacement;
        IBlockState fluid = WaterloggedBlockApi.getFluidState(world, pos);
        if (fluid == null) return replacement;
        if (fluid.getBlock() == Blocks.WATER) {
            return Blocks.FLOWING_WATER.getDefaultState().withProperty(
                    net.minecraft.block.BlockLiquid.LEVEL, fluid.getValue(net.minecraft.block.BlockLiquid.LEVEL));
        }
        if (fluid.getBlock() == Blocks.LAVA) {
            return Blocks.FLOWING_LAVA.getDefaultState().withProperty(
                    net.minecraft.block.BlockLiquid.LEVEL, fluid.getValue(net.minecraft.block.BlockLiquid.LEVEL));
        }
        return fluid;
    }

}
