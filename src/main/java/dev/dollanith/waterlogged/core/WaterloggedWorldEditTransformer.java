package dev.dollanith.waterlogged.core;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;
import net.minecraft.launchwrapper.IClassTransformer;

/** Mandatory Foundation transformer for WorldEdit block copies and MCEdit schematics. */
@SuppressWarnings("unused")
public final class WaterloggedWorldEditTransformer implements IClassTransformer {
    private static final String VECTOR = "Lcom/sk89q/worldedit/Vector;";
    private static final String BRIDGE = "dev/dollanith/waterlogged/core/WaterloggedWorldEditBridge";
    private static final String SCHEMATIC_WRITER =
            "com/sk89q/worldedit/extent/clipboard/io/SchematicWriter";
    private static final String SCHEMATIC_READER =
            "com/sk89q/worldedit/extent/clipboard/io/SchematicReader";
    private static final int DEST_LOCAL = 50;
    private static final int TARGET_LOCAL = 51;
    private static final int BLOCK_LOCAL = 52;
    private static final int RESULT_LOCAL = 53;

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (bytes == null || !isWorldEditTarget(name) && !isWorldEditTarget(transformedName)) {
            return bytes;
        }
        return transform(bytes);
    }

    private static boolean isWorldEditTarget(String name) {
        if (name == null) return false;
        String internalName = name.replace('.', '/');
        return internalName.equals("com/sk89q/worldedit/function/block/ExtentBlockCopy")
                || internalName.equals(SCHEMATIC_WRITER)
                || internalName.equals(SCHEMATIC_READER)
                || internalName.equals("com/sk89q/worldedit/forge/ForgeWorld");
    }

    public static byte[] transform(byte[] bytes) {
        try {
            ClassNode type = new ClassNode(Opcodes.ASM9);
            new ClassReader(bytes).accept(type, 0);
            if (type.name.equals("com/sk89q/worldedit/forge/ForgeWorld")) {
                return transformForgeWorld(type);
            }
            if (type.name.equals(SCHEMATIC_WRITER)) {
                return transformSchematicWriter(type);
            }
            if (type.name.equals(SCHEMATIC_READER)) {
                return transformSchematicReader(type);
            }
            if (!type.name.equals("com/sk89q/worldedit/function/block/ExtentBlockCopy")) {
                return bytes;
            }
            boolean changed = false;
            for (MethodNode method : type.methods) {
                if (!"apply".equals(method.name)
                        || !method.desc.startsWith("(" + VECTOR)) continue;
                for (AbstractInsnNode instruction = method.instructions.getFirst();
                        instruction != null; instruction = instruction.getNext()) {
                    if (!(instruction instanceof MethodInsnNode)) continue;
                    MethodInsnNode call = (MethodInsnNode) instruction;
                    if (!"setBlock".equals(call.name)
                            || !(call.getOpcode() == Opcodes.INVOKEINTERFACE
                                    || call.getOpcode() == Opcodes.INVOKEVIRTUAL)
                            || !call.desc.startsWith("(" + VECTOR)) continue;

                    InsnList before = new InsnList();
                    before.add(new VarInsnNode(Opcodes.ASTORE, BLOCK_LOCAL));
                    before.add(new VarInsnNode(Opcodes.ASTORE, TARGET_LOCAL));
                    before.add(new VarInsnNode(Opcodes.ASTORE, DEST_LOCAL));
                    before.add(new VarInsnNode(Opcodes.ALOAD, 0));
                    before.add(new FieldInsnNode(Opcodes.GETFIELD, type.name, "source",
                            "Lcom/sk89q/worldedit/extent/Extent;"));
                    before.add(new VarInsnNode(Opcodes.ALOAD, 1));
                    before.add(new MethodInsnNode(Opcodes.INVOKESTATIC, BRIDGE, "begin",
                            "(Ljava/lang/Object;Ljava/lang/Object;)V", false));
                    before.add(new VarInsnNode(Opcodes.ALOAD, DEST_LOCAL));
                    before.add(new VarInsnNode(Opcodes.ALOAD, TARGET_LOCAL));
                    before.add(new VarInsnNode(Opcodes.ALOAD, BLOCK_LOCAL));
                    method.instructions.insertBefore(call, before);

                    InsnList after = new InsnList();
                    after.add(new VarInsnNode(Opcodes.ISTORE, RESULT_LOCAL));
                    after.add(new VarInsnNode(Opcodes.ALOAD, DEST_LOCAL));
                    after.add(new VarInsnNode(Opcodes.ALOAD, TARGET_LOCAL));
                    after.add(new VarInsnNode(Opcodes.ILOAD, RESULT_LOCAL));
                    after.add(new MethodInsnNode(Opcodes.INVOKESTATIC, BRIDGE, "finish",
                            "(Ljava/lang/Object;Ljava/lang/Object;Z)V", false));
                    after.add(new VarInsnNode(Opcodes.ILOAD, RESULT_LOCAL));
                    method.instructions.insert(call, after);
                    changed = true;
                }
            }
            if (!changed) {
                System.err.println("[Waterlogged] WorldEdit ExtentBlockCopy loaded, but no setBlock call matched");
                return bytes;
            }
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            type.accept(writer);
            System.out.println("[Waterlogged] Injected waterlogged copy into WorldEdit ExtentBlockCopy");
            return writer.toByteArray();
        } catch (Throwable error) {
            System.err.println("[Waterlogged] WorldEdit transformer failed: " + error);
            return bytes;
        }
    }

    /** Persist clipboard side states in the optional custom NBT of MCEdit .schematic files. */
    private static byte[] transformSchematicWriter(ClassNode type) {
        for (MethodNode method : type.methods) {
            if (!"write".equals(method.name)
                    || !method.desc.equals("(Lcom/sk89q/worldedit/extent/clipboard/Clipboard;"
                            + "Lcom/sk89q/worldedit/world/registry/WorldData;)V")) continue;
            // WorldEdit Forge 6.1.11 keeps the top-level schematic map in local 10.
            // Find its CompoundTag construction by the NEW/DUP/ALOAD sequence so
            // DollanFuture's independent writer transformer can still wrap the call.
            for (AbstractInsnNode instruction = method.instructions.getFirst();
                    instruction != null; instruction = instruction.getNext()) {
                if (!(instruction instanceof VarInsnNode map)
                        || map.getOpcode() != Opcodes.ALOAD || map.var != 10) continue;
                AbstractInsnNode duplicate = previousCode(instruction);
                AbstractInsnNode allocation = previousCode(duplicate);
                if (!(duplicate instanceof InsnNode) || duplicate.getOpcode() != Opcodes.DUP
                        || !(allocation instanceof org.objectweb.asm.tree.TypeInsnNode)
                        || allocation.getOpcode() != Opcodes.NEW
                        || !((org.objectweb.asm.tree.TypeInsnNode) allocation).desc
                                .equals("com/sk89q/jnbt/CompoundTag")) continue;

                InsnList before = new InsnList();
                before.add(new VarInsnNode(Opcodes.ALOAD, 1));
                before.add(new VarInsnNode(Opcodes.ALOAD, 10));
                before.add(new MethodInsnNode(Opcodes.INVOKESTATIC, BRIDGE,
                        "writeSchematic", "(Ljava/lang/Object;Ljava/lang/Object;)V", false));
                method.instructions.insertBefore(allocation, before);
                ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
                type.accept(writer);
                System.out.println("[Waterlogged] Injected contained-fluid metadata into WorldEdit SchematicWriter");
                return writer.toByteArray();
            }
            break;
        }
        System.err.println("[Waterlogged] WorldEdit SchematicWriter loaded, but its schematic map was not matched");
        return typeBytes(type);
    }

    /** Restore MCEdit schematic side states to the loaded clipboard before later paste operations. */
    private static byte[] transformSchematicReader(ClassNode type) {
        for (MethodNode method : type.methods) {
            if (!"read".equals(method.name)
                    || !method.desc.equals("(Lcom/sk89q/worldedit/world/registry/WorldData;)"
                            + "Lcom/sk89q/worldedit/extent/clipboard/Clipboard;")) continue;
            boolean changed = false;
            for (AbstractInsnNode instruction = method.instructions.getFirst();
                    instruction != null; instruction = instruction.getNext()) {
                if (instruction.getOpcode() != Opcodes.ARETURN) continue;
                InsnList before = new InsnList();
                before.add(new InsnNode(Opcodes.DUP));
                // SchematicReader.read stores the top-level CompoundTag value map in local 4.
                before.add(new VarInsnNode(Opcodes.ALOAD, 4));
                before.add(new MethodInsnNode(Opcodes.INVOKESTATIC, BRIDGE,
                        "readSchematic", "(Ljava/lang/Object;Ljava/lang/Object;)V", false));
                method.instructions.insertBefore(instruction, before);
                changed = true;
            }
            if (!changed) break;
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
            type.accept(writer);
            System.out.println("[Waterlogged] Injected contained-fluid metadata into WorldEdit SchematicReader");
            return writer.toByteArray();
        }
        System.err.println("[Waterlogged] WorldEdit SchematicReader loaded, but read() was not matched");
        return typeBytes(type);
    }

    private static AbstractInsnNode previousCode(AbstractInsnNode instruction) {
        AbstractInsnNode previous = instruction == null ? null : instruction.getPrevious();
        while (previous != null && previous.getOpcode() < 0) previous = previous.getPrevious();
        return previous;
    }

    private static byte[] transformForgeWorld(ClassNode type) {
        for (MethodNode method : type.methods) {
            if (!"setBlock".equals(method.name)
                    || !method.desc.equals("(Lcom/sk89q/worldedit/Vector;"
                            + "Lcom/sk89q/worldedit/blocks/BaseBlock;Z)Z")) continue;
            for (AbstractInsnNode instruction = method.instructions.getFirst();
                    instruction != null; instruction = instruction.getNext()) {
                if (instruction.getOpcode() != Opcodes.IRETURN) continue;
                InsnList afterWrite = new InsnList();
                afterWrite.add(new VarInsnNode(Opcodes.ISTORE, RESULT_LOCAL));
                afterWrite.add(new VarInsnNode(Opcodes.ALOAD, 4));
                afterWrite.add(new VarInsnNode(Opcodes.ALOAD, 9));
                afterWrite.add(new VarInsnNode(Opcodes.ILOAD, RESULT_LOCAL));
                afterWrite.add(new MethodInsnNode(Opcodes.INVOKESTATIC, BRIDGE,
                        "afterWorldEditBlockWrite",
                        "(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Z)V", false));
                afterWrite.add(new VarInsnNode(Opcodes.ILOAD, RESULT_LOCAL));
                method.instructions.insertBefore(instruction, afterWrite);
                ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
                type.accept(writer);
                System.out.println("[Waterlogged] Injected post-write fluid sync into WorldEdit ForgeWorld");
                return writer.toByteArray();
            }
        }
        System.err.println("[Waterlogged] WorldEdit ForgeWorld loaded, but setBlock return was not matched");
        return typeBytes(type);
    }

    private static byte[] typeBytes(ClassNode type) {
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        type.accept(writer);
        return writer.toByteArray();
    }
}
