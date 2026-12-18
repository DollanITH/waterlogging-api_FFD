package dev.dollanith.waterlogged.mixin;

import com.google.common.collect.ImmutableMap;
import dev.dollanith.waterlogged.api.WaterloggedBlockApi;
import dev.dollanith.waterlogged.api.WaterloggedDefaultState;
import net.minecraft.block.properties.IProperty;
import net.minecraft.block.state.IBlockState;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertSame;

class BlockStateContainerMixinTest {
    @Test
    void convertsTrueBaseValueToDryState() {
        IBlockState dry = state(false, null);
        IBlockState base = state(true, dry);

        assertSame(dry, WaterloggedDefaultState.dry(base));
    }

    @Test
    void leavesAlreadyDryBaseStateUnchanged() {
        IBlockState dry = state(false, null);

        assertSame(dry, WaterloggedDefaultState.dry(dry));
    }

    private static IBlockState state(boolean waterlogged, IBlockState dryState) {
        Map<IProperty<?>, Comparable<?>> properties = ImmutableMap
                .<IProperty<?>, Comparable<?>>of(WaterloggedBlockApi.UNIVERSAL_WATERLOGGED,
                        Boolean.valueOf(waterlogged));
        Set<IProperty<?>> keys = Collections.<IProperty<?>>singleton(
                WaterloggedBlockApi.UNIVERSAL_WATERLOGGED);
        return (IBlockState) Proxy.newProxyInstance(IBlockState.class.getClassLoader(),
                new Class<?>[] {IBlockState.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getProperties": return properties;
                        case "getPropertyKeys": return keys;
                        case "getValue": return Boolean.valueOf(waterlogged);
                        case "withProperty": return dryState;
                        default: throw new UnsupportedOperationException(method.getName());
                    }
                });
    }
}
