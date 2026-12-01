package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.MotionProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
/** Shared local model coordinates for the renderer and server-side effects.
 * North is canonical; apply the same clockwise transform as PG terminal geometry.
 */
final class MechanismGeometry{
 private MechanismGeometry(){}
 static Vec3 world(BlockPos p,Direction facing,double x,double y,double z){
   double a=x/16,b=z/16;return switch(facing){
      case EAST->new Vec3(p.getX()+1-b,p.getY()+y/16,p.getZ()+a);
      case SOUTH->new Vec3(p.getX()+1-a,p.getY()+y/16,p.getZ()+1-b);
      case WEST->new Vec3(p.getX()+b,p.getY()+y/16,p.getZ()+1-a);
      default->new Vec3(p.getX()+a,p.getY()+y/16,p.getZ()+b);
   };
 }
 static Vec3 tip(BlockPos p,Direction facing,double fraction){var v=MotionProfile.bladeTip(fraction);return world(p,facing,v.x(),v.y(),v.z());}
 static Vec3 jaw(BlockPos p,Direction facing){return world(p,facing,13,13.65,8);}
}
