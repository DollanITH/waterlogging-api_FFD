package dev.dollanith.waterlogged.core;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.*;

/** Preserve Sponge's redirect and phase tracking, then run the contained-fluid tick it replaces. */
public final class SpongeScheduledTickCompatibility {
    private SpongeScheduledTickCompatibility() {}
    public static int apply(ClassNode target) {
        int callbacks = 0;
        for (MethodNode method : target.methods) {
            if (!method.name.startsWith("redirect$")
                    || !(method.name.endsWith("$spongeBlockUpdateTick") || method.name.endsWith("$onUpdateTick"))) continue;
            if (!method.desc.equals("(Lnet/minecraft/block/Block;Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;Ljava/util/Random;)V")) {
                throw new IllegalStateException("Unsupported Sponge tick redirect descriptor: " + method.desc);
            }
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode call)) continue;
                boolean nativeTick = call.owner.equals("net/minecraft/block/Block")
                        && (call.name.equals("updateTick") || call.name.equals("func_180650_b"));
                boolean trackedTick = call.owner.equals("org/spongepowered/common/event/tracking/TrackingUtil")
                        && call.name.equals("updateTickBlock");
                if (!nativeTick && !trackedTick) continue;
                if (Type.getReturnType(call.desc).getSort() != Type.VOID) {
                    throw new IllegalStateException("Unsupported Sponge tick return type");
                }
                InsnList after = new InsnList();
                after.add(new VarInsnNode(Opcodes.ALOAD, 2));
                after.add(new VarInsnNode(Opcodes.ALOAD, 3));
                after.add(new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "dev/dollanith/waterlogged/api/WaterloggedBlockApi", "afterBlockTick",
                        "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)V", false));
                method.instructions.insert(call, after);
                method.maxStack = Math.max(method.maxStack, 2);
                callbacks++;
            }
        }
        if (callbacks == 0) throw new IllegalStateException("Sponge scheduled tick integration points missing");
        return callbacks;
    }
}
