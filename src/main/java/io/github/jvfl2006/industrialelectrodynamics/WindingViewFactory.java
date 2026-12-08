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
 static IedDeviceBlockEntity supervisorEntity(BlockPos p,BlockState s){return NativePreviewPolicy.freshRegistration()?new NativeSupervisorEntity(p,s):se.apply(p,s);}
 static void supervisorGeometry(IedDeviceBlock block){
  var shape=block==LabRegistry.UHV_SUPERVISOR.get()?net.minecraft.world.phys.shapes.Shapes.or(Block.box(0,0,1,16,2,15),Block.box(1,2,2,15,16,14),Block.box(2,5,0,14,13,2)):Block.box(2,0,2,14,12,14);
  block.setTerminalCollection(IedHorizontalDeviceBlock.horizontalNorthTerminals(block,new IedTerminalBox[0],shape));
 }
}
