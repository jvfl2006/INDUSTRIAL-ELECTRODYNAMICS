package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.LivingEntity;
import org.patryk3211.powergrid.electricity.base.IElectric;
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
  final BlockPos anchor;final Set<BlockPos> cells;final List<BlockPos> ordered;final SurfaceEnergy energy;final AABB bounds;int cursor;
  Entry(BlockPos anchor,Set<BlockPos> cells){this.anchor=anchor;this.cells=cells;ordered=cells.stream().sorted(Comparator.comparingLong(BlockPos::asLong)).toList();energy=new SurfaceEnergy(SurfaceEnergy.capacityForSurface(exposedFaces(cells)));AABB box=new AABB(anchor);for(var p:cells)box=box.minmax(new AABB(p));bounds=box;}
 }
 private static final class State {
  final Map<BlockPos,Entry> entries=new LinkedHashMap<>();final Map<BlockPos,Entry> index=new HashMap<>();
  double input,secondary,loss,contact,transferred;
  void remove(Entry e){loss+=e.energy.withdraw(Double.MAX_VALUE);entries.remove(e.anchor);for(var p:e.cells)index.remove(p,e);}
 }
 private static int exposedFaces(Set<BlockPos> cells){int count=0;for(var p:cells)for(Direction d:Direction.values())if(!cells.contains(p.relative(d)))count++;return Math.max(1,count);}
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
 private static Entry group(ServerLevel l,State s,BlockPos pos){
  var e=s.index.get(pos);if(e!=null)return e;
  if(s.entries.size()>=LIMIT)return null;
  var c=ConductiveStructure.component(l,pos);if(!isolated(l,c))return null;
  for(var p:c.cells())if(s.index.containsKey(p))return null;
  var anchor=c.cells().stream().min(Comparator.comparingLong(BlockPos::asLong)).orElseThrow();
  e=new Entry(anchor,c.cells());s.entries.put(anchor,e);for(var p:c.cells())s.index.put(p,e);return e;
 }
 static double absorb(ServerLevel l,DischargeTargetResolver.Target target,double j){
  if(target==null||target.kind()!=DischargeTargetResolver.Kind.METAL||!Double.isFinite(j)||j<=0||target.returnPath()==ConductiveStructure.Return.UNKNOWN)return 0;
  var s=state(l);var e=group(l,s,target.block());if(e==null)return 0;
  var profile=ElectricalMaterialRegistry.profile(l.getBlockState(target.block()));
  var d=e.energy.deposit(j,.35*profile.coupling);s.input+=d.accepted();return d.accepted();
 }
 static double stored(ServerLevel l,BlockPos p){var s=WORLDS.get(l);if(s==null)return 0;var e=s.index.get(p);return e==null?0:e.energy.stored();}
 static String report(ServerLevel l){var s=WORLDS.get(l);if(s==null)return "Surface energy: no active groups";double stored=0;for(var e:s.entries.values())stored+=e.energy.stored();return String.format(Locale.ROOT,"Surface groups %d | retained %.2f J | received %.2f J | secondary %.2f J | contact %.2f J | transfer %.2f J | leakage %.2f J | residual %.6f J",s.entries.size(),stored,s.input,s.secondary,s.contact,s.transferred,s.loss,s.input-stored-s.secondary-s.contact-s.loss);}
 static String inspect(ServerLevel l,BlockPos p){
  var s=WORLDS.get(l);var e=s==null?null:s.index.get(p);
  if(!ConductiveStructure.isMetal(l,p))return String.format(Locale.ROOT,"Earth quality %.2f (game units)",EarthNetwork.at(l,p));
  var c=ConductiveStructure.component(l,p);var path=new ConductiveStructure.Search(l).classify(p);
  double capacity=c.cells().isEmpty()?0:SurfaceEnergy.capacityForSurface(exposedFaces(c.cells()));
  return String.format(Locale.ROOT,"Group %d blocks | %s | complete %s | retained %.2f J / %.2f J | C index %.2f | V index %.3f",c.cells().size(),path,c.complete(),e==null?0:e.energy.stored(),capacity,2*capacity/9,e==null?0:e.energy.field());
 }
 private static double ground(ServerLevel l,Entry e){double q=0;for(var p:e.cells)q=Math.max(q,EarthNetwork.metal(l,p));return q;}
 private static boolean touches(ServerLevel l,Entry e,LivingEntity entity){
  var b=entity.getBoundingBox().inflate(.08);
  // Bound the work even for unusual modded giant entities.
  int checked=0;
  for(var p:BlockPos.betweenClosed(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ))){
   if(++checked>128)break;if(!e.cells.contains(p))continue;
   for(var shape:l.getBlockState(p).getCollisionShape(l,p).toAabbs())if(shape.move(p).intersects(b))return true;
  }return false;
 }
 private static void contacts(ServerLevel l,State s,Entry e){
  int checked=0;for(var entity:l.getEntitiesOfClass(LivingEntity.class,e.bounds.inflate(.12),EntityArcTarget::eligible)){
   if(++checked>16||e.energy.stored()<.01)break;
   if(!touches(l,e,entity))continue;
   double returnQuality=EarthNetwork.feet(l,entity);
   // Do not treat standing on the same floating conductor as earth.
   if(returnQuality<=0)continue;
   var gear=SafetyGear.profile(entity);
   double j=e.energy.withdraw(e.energy.stored()*.12*returnQuality);
   s.contact+=j;ElectricalContactEngine.surface(l,entity,j,gear);
  }
 }
 private record Jump(BlockPos from,BlockPos to,Vec3 a,Vec3 b,boolean terminal,double score){}
 private static Jump jump(ServerLevel l,State s,Entry e){
  double reach=Math.min(2,e.energy.field()),best=Double.POSITIVE_INFINITY;Jump result=null;
  if(reach<.25)return null;
  // Rotate over the whole group: no anchor bias, 8 origins per update.
  int count=Math.min(8,e.ordered.size());
  for(int i=0;i<count;i++){
   BlockPos p=e.ordered.get((e.cursor+i)%e.ordered.size());
   boolean exposed=false;for(Direction d:Direction.values()){var n=p.relative(d);if(l.hasChunkAt(n)&&!e.cells.contains(n)&&l.isEmptyBlock(n)){exposed=true;break;}}
   if(!exposed)continue;
   for(var q:BlockPos.betweenClosed(p.offset(-3,-3,-3),p.offset(3,3,3))){
    if(e.cells.contains(q)||!l.hasChunkAt(q))continue;
    boolean terminal=l.getBlockEntity(q) instanceof GridEntity g&&g.groundedElectrode();
    if(!terminal&&!ConductiveStructure.isMetal(l,q))continue;
    var other=s.index.get(q);if(other==e)continue;
    double difference=e.energy.field()-(other==null?0:other.energy.field());
    if(difference<=.25)continue;
    Vec3 a=DischargeTargetResolver.surface(l,p,Vec3.atCenterOf(q));
    if(a==null)continue;
    Vec3 b=terminal?IElectric.getTerminalPos(l,q,0):DischargeTargetResolver.surface(l,q,a);
    if(b==null)continue;
    a=DischargeTargetResolver.surface(l,p,b);if(a==null)continue;
    double distance=a.distanceTo(b);if(distance<.05||distance>reach||distance>=difference)continue;
    Vec3 outside=a.add(b.subtract(a).normalize().scale(.025));
    if(!DischargeTargetResolver.clear(l,outside,b,q))continue;
    double cost=DischargeRanking.score(distance,1,terminal?1:.75);
    if(cost<best){best=cost;result=new Jump(p.immutable(),q.immutable(),a,b,terminal,cost);}
   }
  }
  e.cursor=(e.cursor+count)%e.ordered.size();return result;
 }
 @SubscribeEvent public static void tick(TickEvent.LevelTickEvent event){
  if(event.phase!=TickEvent.Phase.END||!(event.level instanceof ServerLevel l))return;
  var s=WORLDS.get(l);if(s==null)return;long tick=l.getGameTime();if(tick%4!=0)return;
  // Validate all old groups before allowing transfers; split/merge dissipates
  // old reserve instead of duplicating it.
  for(var e:new ArrayList<>(s.entries.values())){
   var c=ConductiveStructure.component(l,e.anchor);
   if(!isolated(l,c)||!c.cells().equals(e.cells))s.remove(e);
  }
  for(var e:new ArrayList<>(s.entries.values())){
   contacts(l,s,e);
   double soil=ground(l,e);boolean wet=l.isRainingAt(e.anchor.above());double decay=SurfaceEnergy.leakageSeconds(soil,ElectricalMaterialRegistry.profile(l.getBlockState(e.anchor)).leakage,wet);
   s.loss+=e.energy.dissipate(.2,decay);
   if(e.energy.stored()<.01){s.remove(e);continue;}
  }
  var ready=s.entries.values().stream().filter(e->e.energy.field()>=.5).toList();
  var received=new HashSet<Entry>();
  for(var e:ready){
   if(received.contains(e)||e.energy.field()<.5)continue;
   var target=jump(l,s,e);if(target==null)continue;
   var other=target.terminal()?null:group(l,s,target.to());
   if(!target.terminal()&&other==null)continue;
   if(other==e)continue;
   double retained=0,channelJ;
   if(other==null)channelJ=e.energy.dischargeToReference(target.a().distanceTo(target.b())*.65);
   else {var transfer=e.energy.equalize(other.energy);retained=transfer.retained();channelJ=transfer.dissipated();if(retained>0)received.add(other);}
   s.transferred+=retained;s.secondary+=channelJ;
   if(channelJ>0)ArcEffects.emit(l,e.anchor,target.a(),target.b(),channelJ,(int)tick,true);
  }
 }
}
