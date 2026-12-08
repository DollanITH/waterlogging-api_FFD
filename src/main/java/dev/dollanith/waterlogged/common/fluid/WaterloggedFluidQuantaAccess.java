package dev.dollanith.waterlogged.common.fluid;

/** Runtime bridge exposed by the BlockFluidBase mixin without loading a mixin package class. */
public interface WaterloggedFluidQuantaAccess {
    int waterlogged$getQuantaPerBlock();
}
