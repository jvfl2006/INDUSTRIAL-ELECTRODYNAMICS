package io.github.jvfl2006.industrialelectrodynamics;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.*;
final class WindingViewFactory{
 private static BiFunction<BlockBehaviour.Properties,Boolean,IedDeviceBlock> coil;
 private static Function<BlockBehaviour.Properties,IedDeviceBlock> supervisor;
 private static BiFunction<BlockPos,BlockState,IedDeviceBlockEntity> ce,se;
 private WindingViewFactory(){}
 static void installLegacy(BiFunction<BlockBehaviour.Properties,Boolean,IedDeviceBlock> c,BiFunction<BlockPos,BlockState,IedDeviceBlockEntity> e,Function<BlockBehaviour.Properties,IedDeviceBlock> s,BiFunction<BlockPos,BlockState,IedDeviceBlockEntity> v){if(coil!=null)throw new IllegalStateException("duplicate winding factories");coil=c;ce=e;supervisor=s;se=v;}
 static IedDeviceBlock coil(BlockBehaviour.Properties p,boolean secondary){return NativePreviewPolicy.freshRegistration()?new NativeLinkedCoilBlock(p,secondary):coil.apply(p,secondary);}
 static IedDeviceBlock supervisor(BlockBehaviour.Properties p){return NativePreviewPolicy.freshRegistration()?new NativeSupervisorBlock(p):supervisor.apply(p);}
 static IedDeviceBlockEntity coilEntity(BlockPos p,BlockState s){return NativePreviewPolicy.freshRegistration()?new NativeLinkedCoilEntity(p,s):ce.apply(p,s);}
 static IedDeviceBlockEntity supervisorEntity(BlockPos p,BlockState s){return NativePreviewPolicy.freshRegistration()||s.is(LabRegistry.EXPERIMENTAL_SUPERVISOR.get())?new NativeSupervisorEntity(p,s):se.apply(p,s);}
 static SupervisorAssemblyClass assemblyClass(Block block){
  if(block==LabRegistry.EXPERIMENTAL_SUPERVISOR.get())return SupervisorAssemblyClass.EXPERIMENTAL;
  return block==LabRegistry.UHV_SUPERVISOR.get()?SupervisorAssemblyClass.MONUMENTAL:SupervisorAssemblyClass.STANDARD;
 }
 static void supervisorGeometry(IedDeviceBlock block){
  if(assemblyClass(block)==SupervisorAssemblyClass.EXPERIMENTAL){
   var shape=MonumentalShapes.horizontal(new double[][]{{0,0,0,16,2,16},{1,2,3,15,14,15},{0,14,2,16,16,16},{1,2,1,3,14,3},{13,2,1,15,14,3},{3,9,1,13,14,3},{4,10,0,12,13,1},{3,5,1,13,8,3},{4,6,0,12,7,1},{3,2,1,6,4,3},{7,2,1,9,4,3},{10,2,1,13,4,3},{1,4,15,15,12,16},{2,4,14,3,12,15},{5,4,14,6,12,15},{8,4,14,9,12,15},{11,4,14,12,12,15},{1,14,0,4,16,2},{12,14,0,15,16,2}})[0];
   block.setTerminalCollection(IedHorizontalDeviceBlock.horizontalNorthTerminals(block,new IedTerminalBox[0],shape));return;
  }
  var shape=block==LabRegistry.UHV_SUPERVISOR.get()?net.minecraft.world.phys.shapes.Shapes.or(Block.box(0,0,1,16,2,15),Block.box(1,2,2,15,16,14),Block.box(2,5,0,14,13,2)):Block.box(2,0,2,14,12,14);
  block.setTerminalCollection(IedHorizontalDeviceBlock.horizontalNorthTerminals(block,new IedTerminalBox[0],shape));
 }
}
