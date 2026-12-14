package dev.dollanith.waterlogged.common.block;

import com.google.common.collect.ImmutableMap;
import dev.dollanith.waterlogged.api.WaterloggedBlockApi;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.Set;
import sun.misc.Unsafe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

class WaterloggedSlabCompatibilityTest {
    private static final PropertyEnum<ForeignHalf> FOREIGN_HALF =
            PropertyEnum.create("half", ForeignHalf.class);
    private static final Unsafe UNSAFE = unsafe();
    private static final BlockSlab FOREIGN_SLAB = foreignSlab();

    @Test
    void keepsForeignHalfStateAndAddsUniversalWaterloggedProperty() {
        IProperty<?>[] original = {FOREIGN_HALF};

        IProperty<?>[] expanded = WaterloggedBlockApi.appendUniversalWaterloggedProperty(
                FOREIGN_SLAB, original);

        assertEquals(2, expanded.length);
        assertSame(FOREIGN_HALF, expanded[0]);
        assertSame(WaterloggedBlockApi.UNIVERSAL_WATERLOGGED, expanded[1]);
        assertEquals(1, original.length);
        assertSame(FOREIGN_HALF, original[0]);
    }

    @Test
    void readsForeignHalfForSlabFluidCavityWithoutReplacingItsState() {
        IBlockState bottom = nonstandardSlabState(ForeignHalf.BOTTOM);
        IBlockState top = nonstandardSlabState(ForeignHalf.TOP);

        assertEquals(15, WaterloggedPlantFluid.getFluidCavityMask(bottom));
        assertEquals(31, WaterloggedPlantFluid.getFluidCavityMask(top));
        assertTrue(bottom.getPropertyKeys().contains(FOREIGN_HALF));
        assertTrue(top.getPropertyKeys().contains(FOREIGN_HALF));
    }

    @Test
    void fallsBackOnlyWhenForeignSlabSideQueryLooksUpMissingProperty() {
        IBlockAccess world = (IBlockAccess) Proxy.newProxyInstance(
                IBlockAccess.class.getClassLoader(), new Class<?>[] {IBlockAccess.class},
                (proxy, method, args) -> null);
        BlockPos pos = new BlockPos(0, 0, 0);

        assertTrue(WaterloggedPlantFluid.isFluidSideSolid(
                nonstandardSlabState(ForeignHalf.BOTTOM), world, pos, EnumFacing.DOWN));
        assertFalse(WaterloggedPlantFluid.isFluidSideSolid(
                nonstandardSlabState(ForeignHalf.BOTTOM), world, pos, EnumFacing.UP));
        assertTrue(WaterloggedPlantFluid.isFluidSideSolid(
                nonstandardSlabState(ForeignHalf.TOP), world, pos, EnumFacing.UP));
        assertFalse(WaterloggedPlantFluid.isFluidSideSolid(
                nonstandardSlabState(ForeignHalf.TOP), world, pos, EnumFacing.DOWN));
    }

    @Test
    void fallsBackForForeignSlabFaceShapeLookup() {
        IBlockAccess world = (IBlockAccess) Proxy.newProxyInstance(
                IBlockAccess.class.getClassLoader(), new Class<?>[] {IBlockAccess.class},
                (proxy, method, args) -> null);
        BlockPos pos = new BlockPos(0, 0, 0);

        assertEquals(BlockFaceShape.SOLID, WaterloggedPlantFluid.fluidBlockFaceShape(
                nonstandardSlabState(ForeignHalf.BOTTOM), world, pos, EnumFacing.DOWN));
        assertEquals(BlockFaceShape.UNDEFINED, WaterloggedPlantFluid.fluidBlockFaceShape(
                nonstandardSlabState(ForeignHalf.BOTTOM), world, pos, EnumFacing.UP));
        assertEquals(BlockFaceShape.SOLID, WaterloggedPlantFluid.fluidBlockFaceShape(
                nonstandardSlabState(ForeignHalf.TOP), world, pos, EnumFacing.UP));
    }

    private static IBlockState nonstandardSlabState(ForeignHalf half) {
        Set<IProperty<?>> propertyKeys = Collections.<IProperty<?>>singleton(FOREIGN_HALF);
        ImmutableMap<IProperty<?>, Comparable<?>> properties =
                ImmutableMap.<IProperty<?>, Comparable<?>>of(FOREIGN_HALF, half);
        return (IBlockState) Proxy.newProxyInstance(
                IBlockState.class.getClassLoader(), new Class<?>[] {IBlockState.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getBlock": return FOREIGN_SLAB;
                        case "getPropertyKeys": return propertyKeys;
                        case "getProperties": return properties;
                        case "isSideSolid":
                        case "getBlockFaceShape":
                            throw new IllegalArgumentException("Cannot get property half");
                        default:
                            throw new UnsupportedOperationException(method.getName());
                    }
                });
    }

    private static BlockSlab foreignSlab() {
        try {
            return (BlockSlab) UNSAFE.allocateInstance(ForeignSlab.class);
        } catch (InstantiationException exception) {
            throw new AssertionError(exception);
        }
    }

    private static Unsafe unsafe() {
        try {
            Field field = Unsafe.class.getDeclaredField("theUnsafe");
            field.setAccessible(true);
            return (Unsafe) field.get(null);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(exception);
        }
    }

    private static final class ForeignSlab extends BlockSlab {
        private ForeignSlab() {
            super(Material.ROCK);
        }

        @Override
        public String getTranslationKey(int meta) {
            return "test.foreign_slab";
        }

        @Override
        public boolean isDouble() {
            return false;
        }

        @Override
        public IProperty<?> getVariantProperty() {
            return FOREIGN_HALF;
        }

        @Override
        public Comparable<?> getTypeForItem(ItemStack stack) {
            return ForeignHalf.BOTTOM;
        }
    }

    private enum ForeignHalf implements IStringSerializable {
        BOTTOM,
        TOP;

        @Override
        public String getName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }
}
