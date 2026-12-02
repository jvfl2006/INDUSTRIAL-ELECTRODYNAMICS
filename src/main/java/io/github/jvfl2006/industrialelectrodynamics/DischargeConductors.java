package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.patryk3211.powergrid.electricity.base.IElectric;
import org.patryk3211.powergrid.electricity.wire.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.MotionProfile;
final class DischargeConductors {
 private DischargeConductors(){}
 static List<Vec3> points(ServerLevel l,BlockWireEndpoint ep){
  if(!ep.isValid(l))return List.of();var p=ep.getPos();var s=l.getBlockState(p);var pos=IElectric.getTerminalPos(l,p,ep.getTerminal());
  if(!(s.getBlock() instanceof GridBlock g)||!g.kind.airSwitch||ep.getTerminal()>1)return List.of(pos);
  var f=s.getValue(GridBlock.HORIZONTAL_FACING);double t=s.getValue(GridBlock.MOTION)/(double)MotionProfile.STEPS;var layout=LargeEquipmentAssembly.layout(s);
  Vec3 root,tip;
  if(layout!=null){root=layout.world(p,f,layout.portPoint(ep.getTerminal()));tip=layout.world(p,f,layout.bladeTip(ep.getTerminal(),t));}
  else if(ep.getTerminal()==0){root=MechanismGeometry.world(p,f,MotionProfile.PIVOT_X,MotionProfile.PIVOT_Y,MotionProfile.PIVOT_Z);tip=MechanismGeometry.tip(p,f,t);}
  else return List.of(pos,MechanismGeometry.jaw(p,f));
  return List.of(pos,root,root.lerp(tip,.25),root.lerp(tip,.5),root.lerp(tip,.75),tip);
 }
 static List<Vec3> wirePoints(WireEntity w){
  if(!w.isAlive()||w.isInsulated()||w.getWire()==null||!w.getWire().isConverged())return List.of();
  List<Vec3> result=new ArrayList<>();
  if(w instanceof HangingWireEntity h&&h.terminalPos1!=null&&h.terminalPos2!=null){
   result.add(h.terminalPos1);
   if(h.curveParams!=null&&!h.curveParams.isVertical())h.curveParams.runForPoints(48,(x,y,z)->result.add(h.position().add(x,y,z)));
   else for(int i=1;i<16;i++)result.add(h.terminalPos1.lerp(h.terminalPos2,i/16d));
   result.add(h.terminalPos2);
  }else if(w instanceof BlockWireEntity b){for(var s:b.segments){if(s.start==null)continue;int n=Math.max(1,Math.min(32,(int)Math.ceil(s.length()*2)));for(int i=0;i<=n;i++){result.add(s.start.add(s.vector().scale(i/(double)n)));if(result.size()>=128)return result;}}}
  return result;
 }
 static Vec3 nearest(WireEntity w,Vec3 p){Vec3 best=null;double d=Double.POSITIVE_INFINITY;for(var v:wirePoints(w)){double q=v.distanceToSqr(p);if(q<d){best=v;d=q;}}return best;}
 static BlockWireEndpoint endpoint(ServerLevel l,WireEntity w,Vec3 p){
  if(!(w.getEndpoint1() instanceof BlockWireEndpoint a)||!(w.getEndpoint2() instanceof BlockWireEndpoint b)||!a.isValid(l)||!b.isValid(l))return null;
  return a.getExactPosition(l).distanceToSqr(p)<=b.getExactPosition(l).distanceToSqr(p)?a:b;
 }
}
