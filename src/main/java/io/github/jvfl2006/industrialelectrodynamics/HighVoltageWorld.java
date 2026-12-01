package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;
/** Server-owned, transient RF surface energy. Does not inject a fictitious
 * voltage into MNA. Only complete isolated groups can retain energy.
 * Topology changes, expiry and unload dissipate the old budget; never copy
 * charge into split/merged groups. All interactions run on the server thread. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class HighVoltageWorld {
 private static final int LIMIT=64;
 private static final Map<ServerLevel,State> WORLDS=new WeakHashMap<>();
 private static final class Entry {
  final BlockPos anchor;final Set<BlockPos> cells;final SurfaceEnergy energy;
  Entry(BlockPos anchor,Set<BlockPos> cells){this.anchor=anchor;this.cells=cells;energy=new SurfaceEnergy(400*Math.sqrt(cells.size()));}
 }
 private static final class State {
  final Map<BlockPos,Entry> entries=new LinkedHashMap<>();final Map<BlockPos,Entry> index=new HashMap<>();
  double input,secondary,loss;
  void remove(Entry e){loss+=e.energy.withdraw(Double.MAX_VALUE);entries.remove(e.anchor);for(var p:e.cells)index.remove(p,e);}
 }
 private static State state(ServerLevel l){return WORLDS.computeIfAbsent(l,k->new State());}
 /** Conservative classification: any adjacent grid equipment excludes
  * storage, even if contact is ambiguous. No double model of native nodes. */
 private static boolean isolated(ServerLevel l,ConductiveStructure.Component c){
  if(!c.complete()||c.cells().isEmpty())return false;
  for(var p:c.cells())for(Direction d:Direction.values()){
   var q=p.relative(d);if(!l.hasChunkAt(q)||l.getBlockEntity(q) instanceof GridEntity)return false;
  }
  return true;
 }
 static double absorb(ServerLevel l,DischargeTargetResolver.Target target,double j){
  if(target==null||target.kind()!=DischargeTargetResolver.Kind.METAL||!Double.isFinite(j)||j<=0||target.returnPath()!=ConductiveStructure.Return.FLOATING)return 0;
  var s=state(l);var e=s.index.get(target.block());
  if(e==null){
   if(s.entries.size()>=LIMIT)return 0;
   var c=ConductiveStructure.component(l,target.block());if(!isolated(l,c))return 0;
   for(var p:c.cells())if(s.index.containsKey(p))return 0;
   var anchor=c.cells().stream().min(Comparator.comparingLong(BlockPos::asLong)).orElseThrow();
   e=new Entry(anchor,c.cells());s.entries.put(anchor,e);for(var p:c.cells())s.index.put(p,e);
  }
  var profile=ElectricalMaterialRegistry.profile(l.getBlockState(target.block()));
  var d=e.energy.deposit(j,.35*profile.coupling);s.input+=d.accepted();return d.accepted();
 }
 static double stored(ServerLevel l,BlockPos p){var s=WORLDS.get(l);if(s==null)return 0;var e=s.index.get(p);return e==null?0:e.energy.stored();}
 static String report(ServerLevel l){var s=WORLDS.get(l);if(s==null)return "Surface energy: no active groups";double stored=0;for(var e:s.entries.values())stored+=e.energy.stored();return String.format(Locale.ROOT,"Surface groups %d | retained %.2f J | received %.2f J | secondary %.2f J | leakage %.2f J | residual %.6f J",s.entries.size(),stored,s.input,s.secondary,s.loss,s.input-stored-s.secondary-s.loss);}
 @SubscribeEvent public static void tick(TickEvent.LevelTickEvent event){
  if(event.phase!=TickEvent.Phase.END||!(event.level instanceof ServerLevel l))return;
  var s=WORLDS.get(l);if(s==null)return;long tick=l.getGameTime();if(tick%4!=0)return;
  for(var e:new ArrayList<>(s.entries.values())){
   var c=ConductiveStructure.component(l,e.anchor);
   if(!isolated(l,c)||!c.cells().equals(e.cells)){s.remove(e);continue;}
   s.loss+=e.energy.dissipate(.2,2/Math.max(.1,ElectricalMaterialRegistry.profile(l.getBlockState(e.anchor)).leakage));
   if(e.energy.stored()<.01){s.remove(e);continue;}
   if(e.energy.field()<.5)continue;
   // Pick a deterministic exposed surface. Only an explicitly grounded
   // electrode can terminate this first secondary-discharge implementation.
   Vec3 a=null;
   for(Direction dir:Direction.values()){
    var q=e.anchor.relative(dir);if(!l.hasChunkAt(q)||!l.isEmptyBlock(q))continue;
    Vec3 surface=DischargeTargetResolver.surface(l,e.anchor,Vec3.atCenterOf(q));
    if(surface!=null){a=surface.add(dir.getStepX()*.04,dir.getStepY()*.04,dir.getStepZ()*.04);break;}
   }
   if(a==null)continue;
   var target=DischargeTargetResolver.find(l,e.anchor,a,Math.min(2,e.energy.field()),t->t.kind()==DischargeTargetResolver.Kind.TERMINAL&&t.returnPath()==ConductiveStructure.Return.EARTH_LINK);
   if(target==null)continue;
   double j=e.energy.withdraw(e.energy.stored()*.20);s.secondary+=j;
   // Secondary surface discharge is a game effect, not an injected MNA current.
   ArcEffects.emit(l,e.anchor,a,target.point(),j,(int)tick,false);
  }
 }
}
