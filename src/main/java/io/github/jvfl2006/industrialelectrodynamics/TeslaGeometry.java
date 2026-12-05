package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
final class TeslaGeometry {
 private TeslaGeometry(){}
 static void initialize(IedDeviceBlock block){
  var a=new IedTerminalBox(Component.literal("AC / DC input 1"),2.5,3,0,6.5,7,2).withColor(0xc96c4e);
  var b=new IedTerminalBox(Component.literal("AC / DC input 2"),9.5,3,0,13.5,7,2).withColor(0x658cc1);
  block.setTerminalCollection(IedHorizontalDeviceBlock.horizontalNorthTerminals(block,new IedTerminalBox[]{a,b},Shapes.or(
   Block.box(.5,0,4,15.5,16,15.5),Block.box(1.5,2,2,7.5,8,4),Block.box(8.5,2,2,14.5,8,4),
   Block.box(2.5,3,0,6.5,7,2),Block.box(9.5,3,0,13.5,7,2),Block.box(1.5,9,3,14.5,14.5,4))));
 }

}
