package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.patryk3211.powergrid.electricity.base.IElectric;
import org.patryk3211.powergrid.electricity.wire.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.MotionProfile;
public final class DischargeConductors {
 private DischargeConductors(){}
 static List<Vec3> points(ServerLevel l,BlockWireEndpoint ep){
  if(!ep.isValid(l))return List.of();var p=ep.getPos();var s=l.getBlockState(p);var pos=NativeEffectGeometry.point(l,p,ep.getTerminal());
  if(pos==null){if(s.getBlock() instanceof IedElectricBlock)return List.of();pos=IElectric.getTerminalPos(l,p,ep.getTerminal());}
  if(!(s.getBlock() instanceof GridBlock g)||!g.kind.airSwitch||ep.getTerminal()>1)return List.of(pos);
  var f=s.getValue(GridBlock.HORIZONTAL_FACING);double t=s.getValue(GridBlock.MOTION)/(double)MotionProfile.STEPS;var layout=LargeEquipmentAssembly.layout(s);
  Vec3 root,tip;
  if(layout!=null){root=layout.world(p,f,layout.portPoint(ep.getTerminal()));tip=layout.world(p,f,layout.bladeTip(ep.getTerminal(),t));}
  else if(ep.getTerminal()==0){root=MechanismGeometry.world(p,f,MotionProfile.PIVOT_X,MotionProfile.PIVOT_Y,MotionProfile.PIVOT_Z);tip=MechanismGeometry.tip(p,f,t);}
  else return List.of(pos,MechanismGeometry.jaw(p,f));
  return List.of(pos,root,root.lerp(tip,.25),root.lerp(tip,.5),root.lerp(tip,.75),tip);
 }
 record Segment(Vec3 a,Vec3 b){}
 static Vec3 closest(Vec3 a,Vec3 b,Vec3 p){var d=b.subtract(a);return a.add(d.scale(d.lengthSqr()<1e-12?0:Math.max(0,Math.min(1,p.subtract(a).dot(d)/d.lengthSqr()))));}
 public static boolean supported(WireEntity w){
  return (w instanceof HangingWireEntity||w instanceof BlockWireEntity)
   &&(w.getEndpoint1()==null||w.getEndpoint1() instanceof BlockWireEndpoint)
   &&(w.getEndpoint2()==null||w.getEndpoint2() instanceof BlockWireEndpoint);
 }
 static List<Segment> segments(WireEntity w){
  if(!w.isAlive()||w.isInsulated())return List.of();List<Segment> result=new ArrayList<>();
  if(w instanceof HangingWireEntity h&&h.terminalPos1!=null&&h.terminalPos2!=null){
   List<Vec3> pts=new ArrayList<>();pts.add(h.terminalPos1);
   if(h instanceof IedHangingCableEntity&&h.getWireEntry()!=null){
    var entry=h.getWireEntry();var curve=new io.github.jvfl2006.industrialelectrodynamics.visual.CableCurve(h.terminalPos1,h.terminalPos2,entry.horizontalCoefficient(),entry.verticalCoefficient(),entry.wireThickness());
    if(!curve.isVertical())curve.runForPoints(64,(x,y,z)->pts.add(h.position().add(x,y,z)));
   }else if(h.curveParams!=null&&!h.curveParams.isVertical())h.curveParams.runForPoints(64,(x,y,z)->pts.add(h.position().add(x,y,z)));
   pts.add(h.terminalPos2);Vec3 axis=h.terminalPos2.subtract(h.terminalPos1);
   pts.sort(Comparator.comparingDouble(v->v.subtract(h.terminalPos1).dot(axis)));
   for(int j=1;j<pts.size();j++)result.add(new Segment(pts.get(j-1),pts.get(j)));
  }else if(w instanceof BlockWireEntity b){for(var s:b.segments){if(s.start!=null)result.add(new Segment(s.start,s.start.add(s.vector())));if(result.size()>=256)break;}}
  return result;
 }
 static List<Vec3> wirePoints(WireEntity w){
  List<Vec3> r=new ArrayList<>();for(var s:segments(w)){int count=Math.max(1,Math.min(32,(int)Math.ceil(s.a().distanceTo(s.b())*2)));for(int j=0;j<=count;j++){r.add(s.a().lerp(s.b(),j/(double)count));if(r.size()>=256)return r;}}return r;
 }
 static Vec3 nearest(WireEntity w,Vec3 p){Vec3 best=null;double d=Double.POSITIVE_INFINITY;for(var s:segments(w)){Vec3 v=closest(s.a(),s.b(),p);double q=v.distanceToSqr(p);if(q<d){best=v;d=q;}}return best;}
 static BlockWireEndpoint endpoint(ServerLevel l,WireEntity w,Vec3 p){
  BlockWireEndpoint a=w.getEndpoint1() instanceof BlockWireEndpoint e&&e.isValid(l)?e:null;
  BlockWireEndpoint b=w.getEndpoint2() instanceof BlockWireEndpoint e&&e.isValid(l)?e:null;
  if(a==null)return b;if(b==null)return a;
  return a.getExactPosition(l).distanceToSqr(p)<=b.getExactPosition(l).distanceToSqr(p)?a:b;
 }
}
