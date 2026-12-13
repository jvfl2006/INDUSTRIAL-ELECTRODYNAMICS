package io.github.jvfl2006.industrialelectrodynamics;
import java.nio.file.*;
import java.util.*;
import io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.LeviathanBlueprint;
import static io.github.jvfl2006.industrialelectrodynamics.LeviathanChunkGeometry.*;
import static io.github.jvfl2006.industrialelectrodynamics.LeviathanChunkMeshPlan.*;

public final class LeviathanChunkMeshPlanAudit {
 private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 public static void main(String[] args)throws Exception{
  Path dir=Path.of(args[0]);int lod=Integer.parseInt(args[1]);
  List<Path> paths;
  try(var files=Files.list(dir)){paths=files.filter(p->p.getFileName().toString().endsWith("_"+lod+".bin.gz")).sorted().toList();}
  check(paths.size()==9,"expected all nine runtime sections");
  for(boolean ground:new boolean[]{false,true})for(int turns=0;turns<4;turns++){
   long source=0,eligible=0,baked=0,fragments=0;double area=0,bakedArea=0;
   Set<Cell> hosts=new HashSet<>();
   for(var c:LeviathanBlueprint.proxies(turns,ground))hosts.add(new Cell(c.x(),c.y(),c.z()));
   for(var r:LeviathanBlueprint.required(turns,ground)){var c=r.cell();hosts.add(new Cell(c.x(),c.y(),c.z()));}
   for(Path path:paths){
    var groups=read(Files.newInputStream(path));var plan=build(groups,turns,ground);
    Set<Face> fallback=new HashSet<>(plan.fallback()),emitted=new HashSet<>();
    check(fallback.size()==plan.fallback().size(),"duplicate fallback");
    Map<Face,Double> areas=new HashMap<>();
    for(var entry:plan.terrain().entrySet()){
     check(hosts.contains(entry.getKey()),"no terrain host");
     for(var f:entry.getValue()){
      check(fixedExterior(f.source().group()),"animated or inspection geometry escaped to terrain");
      check(!fallback.contains(f.source()),"double rendered source face");
      var t=f.triangle();check(t.material()==f.source().material(),"material mismatch");
      for(var v:List.of(t.a(),t.b(),t.c())){
       check(v.x()>=-1e-8&&v.x()<=1+1e-8&&v.y()>=-1e-8&&v.y()<=1+1e-8&&v.z()>=-1e-8&&v.z()<=1+1e-8,"cell local bounds");
       check(v.u()>=-1e-8&&v.u()<=1+1e-8&&v.v()>=-1e-8&&v.v()<=1+1e-8,"UV range");
      }
      check(t.area()>0,"degenerate fragment");emitted.add(f.source());areas.merge(f.source(),t.area(),Double::sum);fragments++;
     }
    }
    check(emitted.size()==plan.bakedQuads()&&emitted.size()+fallback.size()==plan.sourceQuads(),"lost or duplicate source");
    for(var g:groups)for(int i=0;i<g.data().length/15;i++){
     var f=new Face(g.name(),g.material(),i);
     check(fallback.contains(f)^emitted.contains(f),"face ownership "+f);
     if(emitted.contains(f)){
      float[] a=g.data();int k=i*15;var p0=new Vertex(a[k],a[k+1],a[k+2],0,0);var p1=new Vertex(a[k+3],a[k+4],a[k+5],0,0);var p2=new Vertex(a[k+6],a[k+7],a[k+8],0,0);var p3=new Vertex(a[k+9],a[k+10],a[k+11],0,0);
      double expected=new Triangle(p0,p1,p2,0,0,0,0).area()+new Triangle(p2,p3,p0,0,0,0,0).area();
      check(Math.abs(areas.get(f)-expected)<=Math.max(1e-7,expected*1e-7),"face area conservation");
     }
    }
    source+=plan.sourceQuads();eligible+=plan.eligibleQuads();baked+=plan.bakedQuads();area+=plan.sourceArea();bakedArea+=plan.bakedArea();
   }
   check(baked>0&&baked<=eligible&&eligible<=source,"empty or invalid plan");
   System.out.printf(Locale.ROOT,"IED_LEVIATHAN_TERRAIN_PLAN lod=%d ground=%s turns=%d source=%d eligible=%d baked=%d fallback=%d fragments=%d area_coverage=%.4f%n",lod,ground,turns,source,eligible,baked,source-baked,fragments,bakedArea/area);
  }
  System.out.println("IED_LEVIATHAN_TERRAIN_PLAN_PASS lod="+lod);
 }
}
