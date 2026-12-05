package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
final class GridGeometry {
    private GridGeometry(){}
 static void initialize(IedDeviceBlock block,GridKind kind){
   IedTerminalBox[] t;
   if(kind.compactConnector()){
     t=kind.junction()?new IedTerminalBox[]{
       terminal("WEST",0,6,6,4,10,10,0xd4ba77),terminal("EAST",12,6,6,16,10,10,0xd4ba77),
       terminal("NORTH",6,6,0,10,10,4,0xd4ba77),terminal("SOUTH",6,6,12,10,10,16,0xd4ba77)}:
       new IedTerminalBox[]{terminal("A",1,6,6,5,10,10,0xd4ba77),terminal("B",11,6,6,15,10,10,0xd4ba77)};
     var compact=Shapes.or(Block.box(0,0,0,16,2,16),Block.box(4,2,4,12,6,12),Block.box(0,6,6,16,8,10));
     if(kind.junction())compact=Shapes.or(compact,Block.box(6,6,0,10,8,16),Block.box(0,6,6,4,10,10),Block.box(12,6,6,16,10,10),Block.box(6,6,0,10,10,4),Block.box(6,6,12,10,10,16));
     else compact=Shapes.or(compact,Block.box(1,6,6,5,10,10),Block.box(11,6,6,15,10,10));
     block.setTerminalCollection(IedHorizontalDeviceBlock.horizontalNorthTerminals(block,t,compact));
     return;
   }
   if(kind.terminals==1)t=new IedTerminalBox[]{terminal("EARTH",6,12,6,10,16,10,0x94b486)};
   else if(kind.junction())t=new IedTerminalBox[]{terminal("WEST",0,11,6,4,15,10,0xd4ba77),terminal("EAST",12,11,6,16,15,10,0xd4ba77),terminal("NORTH",6,11,0,10,15,4,0xd4ba77),terminal("SOUTH",6,11,12,10,15,16,0xd4ba77)};
   else if(kind.terminals==4)t=new IedTerminalBox[]{terminal("P1",2,12,2,6,16,6,0xb97a42),terminal("P2",10,12,2,14,16,6,0xb97a42),terminal("S1",2,12,10,6,16,14,0xd9bd73),terminal("S2",10,12,10,14,16,14,0xd9bd73)};
   else t=new IedTerminalBox[]{terminal("A / LINE",1,12,6,5,16,10,0xd4ba77),terminal("B / LOAD",11,12,6,15,16,10,0xd4ba77)};
   var shape=Block.box(0,0,0,16,12,16);
   if(kind.terminals==1)shape=Shapes.or(shape,Block.box(6,12,6,10,16,10));
   else if(kind.junction())shape=Shapes.or(shape,Block.box(0,11,6,4,15,10),Block.box(12,11,6,16,15,10),Block.box(6,11,0,10,15,4),Block.box(6,11,12,10,15,16));
   else if(kind.terminals==4)shape=Shapes.or(shape,Block.box(2,12,2,6,16,6),Block.box(10,12,2,14,16,6),Block.box(2,12,10,6,16,14),Block.box(10,12,10,14,16,14));
   else shape=Shapes.or(shape,Block.box(1,12,6,5,16,10),Block.box(11,12,6,15,16,10));
   block.setTerminalCollection(IedHorizontalDeviceBlock.horizontalNorthTerminals(block,t,shape));
 }
 private static IedTerminalBox terminal(String name,int x,int y,int z,int X,int Y,int Z,int color){return new IedTerminalBox(Component.literal(name),x,y,z,X,Y,Z).withColor(color);}

}
