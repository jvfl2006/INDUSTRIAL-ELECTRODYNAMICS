package io.github.jvfl2006.industrialelectrodynamics;

import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.LeviathanBlueprint;
import io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.LeviathanGeometry;
import static io.github.jvfl2006.industrialelectrodynamics.LeviathanChunkGeometry.*;

/** Immutable staging plan for the terrain renderer. Assigns only unconditional
 * exterior faces to actual structure blocks. Anything without a host remains
 * with the existing renderer, as do covers, inspection internals and animation.
 * No world lookups, client classes or mutable game state on chunk workers. */
final class LeviathanChunkMeshPlan {
 record Group(String name,int material,float[] data){}
 record Face(String group,int material,int index){}
 record Fragment(Face source,Triangle triangle){}
 record Plan(Map<Cell,List<Fragment>> terrain,List<Face> fallback,int sourceQuads,int eligibleQuads,int bakedQuads,double sourceArea,double bakedArea){}
 private LeviathanChunkMeshPlan(){}

 static List<Group> read(InputStream stream)throws IOException {
  try(var input=new DataInputStream(new BufferedInputStream(new GZIPInputStream(stream)))){
   if(input.readInt()!=0x4c565431)throw new IOException("mesh magic");
   int count=input.readInt();if(count<1||count>512)throw new IOException("mesh groups");
   int total=0;var groups=new ArrayList<Group>(count);
   for(int i=0;i<count;i++){
    String name=input.readUTF();int material=input.readUnsignedByte(),quads=input.readInt();
    if(material>=18||quads<0||quads>300000||(total+=quads)>350000)throw new IOException("mesh bounds");
    float[] data=new float[quads*15];
    for(int j=0;j<data.length;j++){data[j]=input.readFloat();if(!Float.isFinite(data[j]))throw new IOException("nonfinite mesh");}
    groups.add(new Group(name,material,data));
   }
   if(input.read()!=-1)throw new IOException("trailing mesh data");
   return List.copyOf(groups);
  }
 }
 static boolean fixedExterior(String name){
  return !name.startsWith("inside_")&&!name.startsWith("cover_")&&!name.startsWith("rotating_")&&!name.startsWith("valve_stem");
 }
 private static Vertex vertex(float[] data,int i,int j,int turns){
  int k=i+j*3;var p=LeviathanGeometry.rotate(new LeviathanGeometry.Point(data[k],data[k+1],data[k+2]),turns);
  return new Vertex(p.x(),p.y(),p.z(),j==0||j==3?0:1,j<2?1:0);
 }
 private static Cell cell(LeviathanBlueprint.Cell c){return new Cell(c.x(),c.y(),c.z());}
 static Plan build(List<Group> groups,int turns,boolean ground){
  turns=Math.floorMod(turns,4);
  Set<Cell> hosts=new HashSet<>();
  for(var c:LeviathanBlueprint.proxies(turns,ground))hosts.add(cell(c));
  for(var r:LeviathanBlueprint.required(turns,ground))hosts.add(cell(r.cell()));
  Map<Cell,List<Fragment>> terrain=new HashMap<>();var fallback=new ArrayList<Face>();
  int total=0,eligible=0,baked=0;double sourceArea=0,bakedArea=0;
  for(var g:groups){
   var a=g.data();if(a.length%15!=0)throw new IllegalArgumentException("invalid quad data");
   for(int i=0;i<a.length;i+=15){
    total++;Face face=new Face(g.name(),g.material(),i/15);
    if(!fixedExterior(g.name())){fallback.add(face);continue;}
    eligible++;
    double x=a[i+12],y=a[i+13],z=a[i+14];
    double nx=switch(turns){case 0->x;case 1->-z;case 2->-x;default->z;};
    double nz=switch(turns){case 0->z;case 1->x;case 2->-z;default->-x;};
    Vertex v0=vertex(a,i,0,turns),v1=vertex(a,i,1,turns),v2=vertex(a,i,2,turns),v3=vertex(a,i,3,turns);
    var t0=new Triangle(v0,v1,v2,g.material(),nx,y,nz);
    var t1=new Triangle(v2,v3,v0,g.material(),nx,y,nz);
    double area=t0.area()+t1.area();sourceArea+=area;
    var pieces=new ArrayList<Piece>();pieces.addAll(split(t0,1));pieces.addAll(split(t1,1));
    double actual=pieces.stream().mapToDouble(p->p.triangle().area()).sum();
    // Atomic quad ownership: never bake half a face and draw the whole face as fallback.
    if(pieces.isEmpty()||Math.abs(area-actual)>Math.max(1e-7,area*1e-7)||pieces.stream().anyMatch(p->!hosts.contains(p.cell()))){fallback.add(face);continue;}
    baked++;bakedArea+=actual;
    for(var p:pieces)terrain.computeIfAbsent(p.cell(),k->new ArrayList<>()).add(new Fragment(face,p.triangle()));
   }
  }
  terrain.replaceAll((cell,fragments)->List.copyOf(fragments));
  return new Plan(Map.copyOf(terrain),List.copyOf(fallback),total,eligible,baked,sourceArea,bakedArea);
 }
}
