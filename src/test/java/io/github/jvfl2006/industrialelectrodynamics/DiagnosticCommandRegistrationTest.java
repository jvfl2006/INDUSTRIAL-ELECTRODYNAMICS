package io.github.jvfl2006.industrialelectrodynamics;

import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import static org.junit.jupiter.api.Assertions.*;

/** Regression for 172.45: recording was packaged but missing from the root dispatcher. */
class DiagnosticCommandRegistrationTest {
 @Test void rootIedCommandActuallyRegistersDiagnosticTree() throws Exception {
  var found=new AtomicBoolean(false);
  new ClassReader(LabCommands.class.getName()).accept(new ClassVisitor(Opcodes.ASM9){
   @Override public MethodVisitor visitMethod(int access,String name,String descriptor,String signature,String[] exceptions){
    if(!"register".equals(name))return null;
    return new MethodVisitor(Opcodes.ASM9){
     @Override public void visitMethodInsn(int opcode,String owner,String name,String desc,boolean isInterface){
      if(owner.endsWith("/ElectricalDiagnosticCommand")&&name.equals("tree"))found.set(true);
     }
    };
   }
  },ClassReader.SKIP_FRAMES);
  assertTrue(found.get(),"the /ied root must include the /ied diagnose command");
 }
}
