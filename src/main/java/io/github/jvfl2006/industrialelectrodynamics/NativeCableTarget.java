package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.*;
import org.patryk3211.powergrid.electricity.wire.HangingWireEntity;
/** Shared sampled native cable geometry. Insulated or disconnected cable
 * is never treated as an exposed conductor. RF hits do not inject into MNA. */
final class NativeCableTarget {
 static boolean eligible(HangingWireEntity c){return c.isAlive()&&!c.isInsulated()&&c.getWire()!=null&&c.getWire().isConverged()&&c.terminalPos1!=null&&c.terminalPos2!=null;}
 static Vec3 nearest(HangingWireEntity c,Vec3 a){
  if(!eligible(c))return null;Vec3[] best={null};double[] dist={Double.POSITIVE_INFINITY};
  if(c.curveParams!=null&&!c.curveParams.isVertical())c.curveParams.runForPoints(32,(x,y,z)->{
   Vec3 v=c.position().add(x,y,z);double d=a.distanceToSqr(v);if(d<dist[0]){dist[0]=d;best[0]=v;}
  });
  else for(int j=0;j<=32;j++){Vec3 v=c.terminalPos1.lerp(c.terminalPos2,j/32d);double d=a.distanceToSqr(v);if(d<dist[0]){dist[0]=d;best[0]=v;}}
  return best[0];
 }
}
