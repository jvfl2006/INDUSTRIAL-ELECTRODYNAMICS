package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.patryk3211.powergrid.electricity.base.TerminalBoundingBox;
final class PortGeometry {
 private PortGeometry(){}
 static int[] point(int x,int y,int z,Direction axis,int spin){
   for(int i=0;i<spin;i++){int old=x;x=16-z;z=old;}
   return switch(axis){
     case UP->new int[]{x,y,z};case DOWN->new int[]{x,16-y,16-z};
     case NORTH->new int[]{x,z,16-y};case SOUTH->new int[]{x,16-z,y};
     case EAST->new int[]{y,16-x,z};case WEST->new int[]{16-y,x,z};
   };
 }
 static int[] bounds(int[] a,Direction axis,int spin){
   int[] p=point(a[0],a[1],a[2],axis,spin),q=point(a[3],a[4],a[5],axis,spin);
   return new int[]{Math.min(p[0],q[0]),Math.min(p[1],q[1]),Math.min(p[2],q[2]),Math.max(p[0],q[0]),Math.max(p[1],q[1]),Math.max(p[2],q[2])};
 }
 static Direction side(Direction axis,int spin){
   int[] p=point(16,8,8,axis,spin);
   for(Direction d:Direction.values())if(p[0]==8+8*d.getStepX()&&p[1]==8+8*d.getStepY()&&p[2]==8+8*d.getStepZ())return d;
   throw new IllegalArgumentException("Invalid port orientation");
 }
 static int spinFor(Direction axis,Direction side){for(int i=0;i<4;i++)if(side(axis,i)==side)return i;return 0;}
 static TerminalBoundingBox terminal(String name,int color,int[] a,Direction axis,int spin){
   int[] b=bounds(a,axis,spin);return new TerminalBoundingBox(Component.literal(name),b[0],b[1],b[2],b[3],b[4],b[5]).withColor(color);
 }
 static VoxelShape shape(int[] a,Direction axis,int spin){
   int[] b=bounds(a,axis,spin);return Block.box(b[0],b[1],b[2],b[3],b[4],b[5]);
 }
}
