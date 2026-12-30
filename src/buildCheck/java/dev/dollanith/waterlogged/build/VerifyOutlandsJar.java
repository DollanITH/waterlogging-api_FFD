package dev.dollanith.waterlogged.build;
import org.objectweb.asm.*;
import java.util.*;
import java.util.jar.*;
import java.nio.charset.StandardCharsets;

/** Validate the actual shipped archive without loading Minecraft or applying Mixins. */
public final class VerifyOutlandsJar {
 public static void main(String[] args)throws Exception {
  try(JarFile jar=new JarFile(args[0])) {
   Set<String> fields=new HashSet<>(),methods=new HashSet<>();
   new ClassReader(jar.getInputStream(jar.getJarEntry("dev/dollanith/waterlogged/mixin/EntityMixin.class"))).accept(new ClassVisitor(Opcodes.ASM9){
    @Override public FieldVisitor visitField(int a,String n,String d,String s,Object v){fields.add(n);return null;}
    @Override public MethodVisitor visitMethod(int a,String n,String d,String s,String[] e){methods.add(n+d);return null;}
   },ClassReader.SKIP_CODE);
   if(!fields.containsAll(Set.of("field_70170_p","field_70165_t","field_70163_u","field_70161_v"))||!methods.contains("func_70047_e()F")||methods.contains("getEyeHeight()F"))throw new AssertionError("Development namespace leaked into runtime artifact");
   int[] priority={1000};
   new ClassReader(jar.getInputStream(jar.getJarEntry("dev/dollanith/waterlogged/mixin/ChunkMixin.class"))).accept(new ClassVisitor(Opcodes.ASM9){
    @Override public AnnotationVisitor visitAnnotation(String d,boolean v){if(!d.equals("Lorg/spongepowered/asm/mixin/Mixin;"))return null;return new AnnotationVisitor(Opcodes.ASM9){@Override public void visit(String n,Object v){if(n.equals("priority"))priority[0]=(Integer)v;}};}
   },ClassReader.SKIP_CODE);
   if(priority[0]!=1100)throw new AssertionError("Sponge overwrite compatibility priority missing");
   String meta=new String(jar.getInputStream(jar.getJarEntry("mcmod.info")).readAllBytes(),StandardCharsets.UTF_8);
   var manifest=jar.getManifest().getMainAttributes();
   boolean core=meta.contains("dev.dollanith.waterlogged.WaterloggedLoadingPlugin")
       || "dev.dollanith.waterlogged.WaterloggedLoadingPlugin".equals(manifest.getValue("FMLCorePlugin"));
   boolean mixins=meta.contains("waterlogged.mixin.json")
       || "waterlogged.mixin.json".equals(manifest.getValue("MixinConfigs"));
   if(!core||!mixins)throw new AssertionError("Loader metadata missing");
   if(jar.getJarEntry("waterlogged.mixin-refmap.json")==null)throw new AssertionError("Production refmap missing");
   System.out.println("Outlands runtime namespace, Sponge priority, refmap and loader metadata PASS: "+args[0]);
  }
 }
}
