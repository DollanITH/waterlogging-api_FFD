package dev.dollanith.waterlogged.core;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;
import static org.junit.jupiter.api.Assertions.*;

class SpongeScheduledTickCompatibilityTest {
 @Test void keepsTrackedCallAndAddsFluidFollowup() {
  ClassNode c=new ClassNode();MethodNode m=new MethodNode(Opcodes.ACC_PRIVATE,"redirect$runtime$onUpdateTick","(Lnet/minecraft/block/Block;Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;Ljava/util/Random;)V",null,null);
  MethodInsnNode original=new MethodInsnNode(Opcodes.INVOKESTATIC,"org/spongepowered/common/event/tracking/TrackingUtil","updateTickBlock","(Ljava/lang/Object;)V",false);
  m.instructions.add(original);m.instructions.add(new InsnNode(Opcodes.RETURN));c.methods.add(m);
  assertEquals(1,SpongeScheduledTickCompatibility.apply(c));
  assertSame(original,m.instructions.getFirst());
  assertEquals(2,((VarInsnNode)original.getNext()).var);
  assertEquals(3,((VarInsnNode)original.getNext().getNext()).var);
  assertEquals("afterBlockTick",((MethodInsnNode)original.getNext().getNext().getNext()).name);
 }
 @Test void unknownSpongeShapeFailsInsteadOfDroppingFluidTicks() {
  assertThrows(IllegalStateException.class,()->SpongeScheduledTickCompatibility.apply(new ClassNode()));
 }
}
