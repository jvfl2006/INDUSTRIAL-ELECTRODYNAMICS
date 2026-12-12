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
 public static List<Required> required(int turns){return REQUIRED.stream().map(r->new Required(r.cell().rotated(turns),r.part())).toList();}
 public static Inspection inspect(int turns,WorldView world){
  int present=0,missing=0,wrong=0,unloaded=0;var unresolved=new ArrayList<Required>();
  for(var r:required(turns)){
   if(!world.loaded(r.cell())){unloaded++;unresolved.add(r);continue;}
   var found=world.part(r.cell());
   if(found==r.part())present++;
   else{unresolved.add(r);if(found==null)missing++;else wrong++;}
  }
  return new Inspection(present,missing,wrong,unloaded,unresolved);
 }
}
