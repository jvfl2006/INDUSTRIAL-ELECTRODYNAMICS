package io.github.jvfl2006.industrialelectrodynamics;
import java.nio.file.*;
import java.util.*;
import static io.github.jvfl2006.industrialelectrodynamics.LeviathanChunkGeometry.*;
import static io.github.jvfl2006.industrialelectrodynamics.LeviathanChunkMeshPlan.*;

public final class LeviathanSectionMeshPlanAudit {
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 public static void main(String[] args)throws Exception{
  int lod=Integer.parseInt(args[1]);List<Path> paths;
  try(var files=Files.list(Path.of(args[0]))){paths=files.filter(p->p.getFileName().toString().endsWith("_"+lod+".bin.gz")).sorted().toList();}
  check(paths.size()==9,"nine mesh sections");
  var inputs=new ArrayList<List<Group>>();for(var p:paths)inputs.add(read(Files.newInputStream(p)));
  for(boolean ground:new boolean[]{false,true})for(int turns=0;turns<4;turns++)for(var offset:List.of(new Cell(0,0,0),new Cell(15,15,15),new Cell(7,11,3),new Cell(-17,-1,-9))){
   long eligible=0,baked=0,emitted=0,preserved=0,clipped=0,covers=0;double area=0,bakedArea=0;
   for(var groups:inputs){
    var plan=LeviathanSectionMeshPlan.build(groups,turns,ground,offset);
    Map<Face,Double> areas=new HashMap<>();int count=0;
    for(var entry:plan.hosts().entrySet()){
     var h=entry.getKey();int[] origin={Math.floorDiv(h.x(),16)*16,Math.floorDiv(h.y(),16)*16,Math.floorDiv(h.z(),16)*16};
     for(var s:entry.getValue()){
      var q=s.quad();count++;if(s.cover())covers++;
      check(!plan.fallback().contains(s.source()),"duplicate fallback");
      check(s.cover()==s.source().group().startsWith("cover_"),"cover state mismatch");
      check(s.cover()||fixedExterior(s.source().group()),"hidden or animated mesh in terrain");
      check(q.material()==s.source().material(),"material mismatch");
      for(var v:List.of(q.a(),q.b(),q.c(),q.d())){
       double[] pos={v.x()+h.x(),v.y()+h.y(),v.z()+h.z()};
       for(int axis=0;axis<3;axis++)check(pos[axis]>=origin[axis]-1e-8&&pos[axis]<=origin[axis]+16+1e-8,"section leakage");
       check(v.u()>=-1e-8&&v.u()<=1+1e-8&&v.v()>=-1e-8&&v.v()<=1+1e-8,"UV range");
      }
      check(q.area()>0,"zero area");areas.merge(s.source(),q.area(),Double::sum);
     }
    }
    for(var g:groups)for(int i=0;i<g.data().length/15;i++){
     var f=new Face(g.name(),g.material(),i);
     check(areas.containsKey(f)^plan.fallback().contains(f),"source ownership");
     if(areas.containsKey(f)){
      var a=g.data();int k=i*15;
      var p0=new Vertex(a[k],a[k+1],a[k+2],0,0);var p1=new Vertex(a[k+3],a[k+4],a[k+5],0,0);var p2=new Vertex(a[k+6],a[k+7],a[k+8],0,0);var p3=new Vertex(a[k+9],a[k+10],a[k+11],0,0);
      double expected=new Triangle(p0,p1,p2,0,0,0,0).area()+new Triangle(p2,p3,p0,0,0,0,0).area();
      check(Math.abs(areas.get(f)-expected)<=Math.max(1e-7,expected*1e-7),"area conservation");
     }
    }
    check(count==plan.emitted()&&areas.size()==plan.baked()&&plan.preserved()+plan.clipped()==plan.baked(),"counts");
    eligible+=plan.eligible();baked+=plan.baked();emitted+=plan.emitted();preserved+=plan.preserved();clipped+=plan.clipped();area+=plan.eligibleArea();bakedArea+=plan.bakedArea();
   }
   check(baked>0&&covers>0,"closed geometry missing");
   System.out.printf(Locale.ROOT,"IED_LEVIATHAN_SECTION_PLAN lod=%d ground=%s turns=%d offset=%s eligible=%d baked=%d emitted=%d preserved=%d clipped=%d cover_pieces=%d coverage=%.4f expansion=%.4f area_coverage=%.4f%n",lod,ground,turns,offset,eligible,baked,emitted,preserved,clipped,covers,(double)baked/eligible,(double)emitted/baked,bakedArea/area);
  }
  System.out.println("IED_LEVIATHAN_SECTION_PLAN_PASS lod="+lod);
 }
}
