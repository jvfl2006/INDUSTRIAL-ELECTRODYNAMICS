package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;
import java.util.*;
/** Sparse game-space structural blueprint. Does not place blocks or claim chunks. */
public final class LeviathanBlueprint {
 public enum Part{SUPERVISOR,FOUNDATION,BEARING,HP_BODY,LP_BODY,HP_ROTOR,LP_ROTOR,COUPLING,INLET,EXHAUST}
 public enum Finding{PRESENT,MISSING,WRONG_PART,UNLOADED}
 public record Cell(int x,int y,int z){
  public Cell rotated(int turns){
   return switch(Math.floorMod(turns,4)){
    case 0->this;
    case 1->new Cell(LeviathanGeometry.WIDTH-1-z,y,x);
    case 2->new Cell(LeviathanGeometry.LENGTH-1-x,y,LeviathanGeometry.WIDTH-1-z);
    default->new Cell(z,y,LeviathanGeometry.LENGTH-1-x);
   };
  }
 }
 public interface WorldView{boolean loaded(Cell cell);Part part(Cell cell);}
 public record Required(Cell cell,Part part){}
 public record Inspection(int present,int missing,int wrong,int unloaded,List<Required> unresolved){
  public Inspection{unresolved=List.copyOf(unresolved);}
  public boolean formed(){return missing==0&&wrong==0&&unloaded==0;}
 }
 private static final List<Required> REQUIRED=create();
 private static final List<Cell> OCCUPIED=occupied();
 private static List<Required> create(){
  var map=new LinkedHashMap<Cell,Part>();
  for(int x=0;x<LeviathanGeometry.LENGTH;x++)for(int z:new int[]{1,9})put(map,x,0,z,Part.FOUNDATION);
  put(map,0,1,5,Part.SUPERVISOR);
  for(double x:LeviathanGeometry.BEARINGS)put(map,Math.min((int)x,41),5,5,Part.BEARING);
  for(var body:LeviathanGeometry.BODIES){
   int center=(int)body.center();
   put(map,center,5,5,body.doubleFlow()?Part.LP_ROTOR:Part.HP_ROTOR);
   for(int x=(int)body.from();x<(int)body.to();x++){
    put(map,x,5,body.doubleFlow()?1:3,body.doubleFlow()?Part.LP_BODY:Part.HP_BODY);
    put(map,x,5,body.doubleFlow()?9:7,body.doubleFlow()?Part.LP_BODY:Part.HP_BODY);
   }
   if(body.doubleFlow())put(map,center,1,5,Part.EXHAUST);
  }
  put(map,5,10,5,Part.INLET);put(map,42,5,5,Part.COUPLING);
  return map.entrySet().stream().map(e->new Required(e.getKey(),e.getValue())).toList();
 }
 private static void put(Map<Cell,Part> m,int x,int y,int z,Part part){
  if(m.putIfAbsent(new Cell(x,y,z),part)!=null)throw new IllegalStateException("overlapping blueprint");
 }
 /** Conservative voxel envelope for the virtual model; required cells are excluded. */
 private static List<Cell> occupied(){
  var cells=new LinkedHashSet<Cell>();
  for(int x=0;x<LeviathanGeometry.LENGTH;x++){
   for(int z=1;z<=9;z++)if(z==1||z==9||x%2==0)cells.add(new Cell(x,0,z));
   cells.add(new Cell(x,5,5));
  }
  for(var b:LeviathanGeometry.BODIES){
   for(int x=(int)b.from();x<(int)b.to();x++)for(int y=1;y<11;y++)for(int z=0;z<11;z++){
    double dy=y+.5-LeviathanGeometry.AXIS_Y,dz=z+.5-LeviathanGeometry.AXIS_Z;
    if(Math.hypot(dy,dz)<=b.radius()+.55)cells.add(new Cell(x,y,z));
    if(b.doubleFlow()&&y<=2&&Math.abs(dz)<=b.radius()*.66)cells.add(new Cell(x,y,z));
   }
   for(int x:new int[]{(int)b.from(),(int)b.to()-1})
    for(int y=0;y<=3;y++)for(int z=2;z<=8;z++)cells.add(new Cell(x,y,z));
   if(b.doubleFlow()){
    int center=(int)b.center();
    cells.remove(new Cell(center,0,5)); // underside exhaust connection
    for(int y=9;y<=10;y++)cells.add(new Cell(center,y,5));
   }
  }
  for(double anchor:LeviathanGeometry.BEARINGS){
   int x=Math.min((int)anchor,41);
   for(int a=Math.max(0,x-1);a<=Math.min(42,x+1);a++)for(int z=4;z<=6;z++)for(int y=0;y<=6;y++)cells.add(new Cell(a,y,z));
  }
  for(int x=5;x<=37;x++)for(int z=5;z<=6;z++)cells.add(new Cell(x,10,z));
  for(int y=7;y<=10;y++)for(int z=4;z<=6;z++)cells.add(new Cell(5,y,z));
  for(var r:REQUIRED)cells.remove(r.cell());
  return List.copyOf(cells);
 }
 private static final List<List<Required>> ROTATED_REQUIRED=java.util.stream.IntStream.range(0,4).mapToObj(q->REQUIRED.stream().map(r->new Required(r.cell().rotated(q),r.part())).toList()).toList();
 private static final List<List<Cell>> ROTATED_OCCUPIED=java.util.stream.IntStream.range(0,4).mapToObj(q->OCCUPIED.stream().map(c->c.rotated(q)).toList()).toList();
 /** New one-block deployment uses a ground-level cabinet outside the casing.
  * Legacy saves retain their original origin and required cells. */
 public static Cell origin(int turns,boolean ground){return (ground?new Cell(0,0,0):new Cell(0,1,5)).rotated(turns);}
 private static final List<List<Required>> GROUND_REQUIRED=java.util.stream.IntStream.range(0,4).mapToObj(q->ROTATED_REQUIRED.get(q).stream().map(r->r.part()==Part.SUPERVISOR?new Required(origin(q,true),Part.SUPERVISOR):r).toList()).toList();
 private static final List<List<Cell>> GROUND_PROXIES=java.util.stream.IntStream.range(0,4).mapToObj(q->{
  var cells=new LinkedHashSet<>(ROTATED_OCCUPIED.get(q));cells.add(origin(q,false));cells.remove(origin(q,true));return List.copyOf(cells);
 }).toList();
 public static List<Required> required(int turns,boolean ground){return ground?GROUND_REQUIRED.get(Math.floorMod(turns,4)):required(turns);}
 public static List<Cell> proxies(int turns,boolean ground){return ground?GROUND_PROXIES.get(Math.floorMod(turns,4)):proxies(turns);}
 public static List<Cell> proxies(int turns){return ROTATED_OCCUPIED.get(Math.floorMod(turns,4));}
 public static List<Required> required(int turns){return ROTATED_REQUIRED.get(Math.floorMod(turns,4));}
 public static Inspection inspect(int turns,WorldView world){return inspect(turns,false,world);}
 public static Inspection inspect(int turns,boolean ground,WorldView world){
  int present=0,missing=0,wrong=0,unloaded=0;var unresolved=new ArrayList<Required>();
  for(var r:required(turns,ground)){
   if(!world.loaded(r.cell())){unloaded++;unresolved.add(r);continue;}
   var found=world.part(r.cell());
   if(found==r.part())present++;
   else{unresolved.add(r);if(found==null)missing++;else wrong++;}
  }
  return new Inspection(present,missing,wrong,unloaded,unresolved);
 }
}
