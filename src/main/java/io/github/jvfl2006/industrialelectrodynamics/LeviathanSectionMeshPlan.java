package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.LeviathanBlueprint;
import io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.LeviathanGeometry;
import static io.github.jvfl2006.industrialelectrodynamics.LeviathanChunkGeometry.*;
import static io.github.jvfl2006.industrialelectrodynamics.LeviathanChunkMeshPlan.*;

/** Terrain staging with original quads, not voxel tessellation.
 * Positions are relative to a 16-aligned world origin; only section boundary
 * crossings are clipped. A face with no valid host remains entirely in BER.
 * Cover ownership is separate so inspection can rebuild only affected sections. */
final class LeviathanSectionMeshPlan {
 record Quad(Vertex a,Vertex b,Vertex c,Vertex d,int material,double nx,double ny,double nz){
  double area(){return new Triangle(a,b,c,material,nx,ny,nz).area()+new Triangle(c,d,a,material,nx,ny,nz).area();}
  Quad local(Cell h){return new Quad(a.local(h,1),b.local(h,1),c.local(h,1),d.local(h,1),material,nx,ny,nz);}
 }
 record Surface(Face source,boolean cover,Quad quad){}
 record Plan(Map<Cell,List<Surface>> hosts,Set<Face> fallback,int eligible,int baked,int emitted,int preserved,int clipped,double eligibleArea,double bakedArea){}
 private static Cell section(Cell p){return new Cell(Math.floorDiv(p.x(),16),Math.floorDiv(p.y(),16),Math.floorDiv(p.z(),16));}
 private static Cell add(Cell a,Cell b){return new Cell(a.x()+b.x(),a.y()+b.y(),a.z()+b.z());}
 private static Vertex shift(Vertex a,Cell b){return new Vertex(a.x()+b.x(),a.y()+b.y(),a.z()+b.z(),a.u(),a.v());}
 private static Vertex vertex(float[] data,int i,int j,int turns,Cell offset){
  int k=i+j*3;var p=LeviathanGeometry.rotate(new LeviathanGeometry.Point(data[k],data[k+1],data[k+2]),turns);
  return new Vertex(p.x()+offset.x(),p.y()+offset.y(),p.z()+offset.z(),j==0||j==3?0:1,j<2?1:0);
 }
 private static Cell containing(Quad q){
  int[] s=new int[3];
  for(int i=0;i<3;i++){
   double lo=Math.min(Math.min(q.a.axis(i),q.b.axis(i)),Math.min(q.c.axis(i),q.d.axis(i)));
   double hi=Math.max(Math.max(q.a.axis(i),q.b.axis(i)),Math.max(q.c.axis(i),q.d.axis(i)));
   int first=(int)Math.floor(lo/16),last=hi==lo?first:Math.max(first,(int)Math.ceil(hi/16)-1);
   if(first!=last)return null;s[i]=first;
  }
  return new Cell(s[0],s[1],s[2]);
 }
 private static Cell nearest(Map<Cell,List<Cell>> index,Cell section,Quad q){
  var candidates=index.get(section);if(candidates==null)return null;
  double x=(q.a.x()+q.b.x()+q.c.x()+q.d.x())*.25,y=(q.a.y()+q.b.y()+q.c.y()+q.d.y())*.25,z=(q.a.z()+q.b.z()+q.c.z()+q.d.z())*.25;
  Cell best=null;double distance=Double.POSITIVE_INFINITY;
  for(var h:candidates){double dx=x-h.x()-.5,dy=y-h.y()-.5,dz=z-h.z()-.5,d=dx*dx+dy*dy+dz*dz;if(d<distance){best=h;distance=d;}}
  // Keep lighting sample close to the geometry. Actual terrain light parity is a separate runtime gate.
  return distance<=6.25?best:null;
 }
 private record Owned(Cell host,Quad quad){}
 static Plan build(List<Group> groups,int turns,boolean ground,Cell offset){
  turns=Math.floorMod(turns,4);
  Map<Cell,List<Cell>> index=new HashMap<>();Set<Cell> unique=new HashSet<>();
  for(var c:LeviathanBlueprint.proxies(turns,ground))unique.add(add(new Cell(c.x(),c.y(),c.z()),offset));
  for(var r:LeviathanBlueprint.required(turns,ground)){var c=r.cell();unique.add(add(new Cell(c.x(),c.y(),c.z()),offset));}
  unique.stream().sorted(Comparator.comparingInt(Cell::x).thenComparingInt(Cell::y).thenComparingInt(Cell::z)).forEach(h->index.computeIfAbsent(section(h),k->new ArrayList<>()).add(h));
  Map<Cell,List<Surface>> result=new HashMap<>();Set<Face> fallback=new HashSet<>();
  int eligible=0,baked=0,emitted=0,preserved=0,clipped=0;double eligibleArea=0,bakedArea=0;
  for(var g:groups)for(int i=0;i<g.data().length;i+=15){
   Face id=new Face(g.name(),g.material(),i/15);boolean cover=g.name().startsWith("cover_");
   if(!fixedExterior(g.name())&&!cover){fallback.add(id);continue;}
   eligible++;float[] a=g.data();double x=a[i+12],y=a[i+13],z=a[i+14];
   double nx=switch(turns){case 0->x;case 1->-z;case 2->-x;default->z;},nz=switch(turns){case 0->z;case 1->x;case 2->-z;default->-x;};
   var q=new Quad(vertex(a,i,0,turns,offset),vertex(a,i,1,turns,offset),vertex(a,i,2,turns,offset),vertex(a,i,3,turns,offset),g.material(),nx,y,nz);
   double area=q.area();eligibleArea+=area;var sec=containing(q);var staged=new ArrayList<Owned>();
   if(sec!=null){
    var h=nearest(index,sec,q);if(h!=null)staged.add(new Owned(h,q.local(h)));
   }else{
    var pieces=new ArrayList<Piece>();pieces.addAll(split(new Triangle(q.a,q.b,q.c,q.material,nx,y,nz),16));pieces.addAll(split(new Triangle(q.c,q.d,q.a,q.material,nx,y,nz),16));
    for(var p:pieces){
     var t=p.triangle();var origin=new Cell(p.cell().x()*16,p.cell().y()*16,p.cell().z()*16);
     var a0=shift(t.a(),origin);var b=shift(t.b(),origin);var c=shift(t.c(),origin);
     var fragment=new Quad(a0,b,c,c,q.material,nx,y,nz);var h=nearest(index,p.cell(),fragment);
     if(h==null){staged.clear();break;}staged.add(new Owned(h,fragment.local(h)));
    }
   }
   double actual=staged.stream().mapToDouble(p->p.quad.area()).sum();
   if(staged.isEmpty()||Math.abs(actual-area)>Math.max(1e-7,area*1e-7)){fallback.add(id);continue;}
   baked++;bakedArea+=actual;emitted+=staged.size();if(sec==null)clipped++;else preserved++;
   for(var p:staged)result.computeIfAbsent(p.host,k->new ArrayList<>()).add(new Surface(id,cover,p.quad));
  }
  result.replaceAll((k,v)->List.copyOf(v));
  return new Plan(Map.copyOf(result),Set.copyOf(fallback),eligible,baked,emitted,preserved,clipped,eligibleArea,bakedArea);
 }
}
