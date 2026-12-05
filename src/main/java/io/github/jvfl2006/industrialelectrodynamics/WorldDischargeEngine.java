package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.patryk3211.powergrid.electricity.GlobalElectricNetworks;
import org.patryk3211.powergrid.electricity.base.*;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
import org.patryk3211.powergrid.electricity.wire.*;
/** One conventional world-level arc scheduler. Sources are actual solver ports,
 * including sampled exposed wires. No unpowered visual strike creates energy. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class WorldDischargeEngine {
 private static final int MAX_ACTIVE=64,MAX_ORIGINS=4096,SCAN_BUDGET=6;
 private static final Map<ServerLevel,State> WORLDS=new WeakHashMap<>();
 private record Key(BlockPos pos,int index,int wire){}
 private record Origin(BlockWireEndpoint endpoint,Vec3 point){}
 private record Route(DischargeTargetResolver.Target target,BlockWireEndpoint endpoint,double resistance,double score){}
 private static final class State {
  final Map<BlockPos,Long> blocks=new LinkedHashMap<>();final Map<Integer,WireEntity> wires=new LinkedHashMap<>();
  final Map<Key,Link> active=new LinkedHashMap<>();final Set<org.patryk3211.powergrid.electricity.sim.ElectricalNetwork> earth=Collections.newSetFromMap(new IdentityHashMap<>());int cursor;
 }
 private static final class Link {
  final Key key;final BlockWireEndpoint source,dest;final IElectricNode a,b;final ArcChannelWire wire;DischargeTargetResolver.Target target;Vec3 origin;int ticks;
  Link(Key k,Origin o,Route r,IElectricNode a,IElectricNode b,ArcChannelWire w){key=k;source=o.endpoint();origin=o.point();dest=r.endpoint();target=r.target();this.a=a;this.b=b;wire=w;}
  void close(ServerLevel l){var n=wire.getNetwork();if(n!=null){wire.remove();var global=GlobalElectricNetworks.getWorldNetworks(l);global.scheduleIslandDiscovery(n);global.setDirty();}}
 }
 private static State state(ServerLevel l){return WORLDS.computeIfAbsent(l,k->new State());}
 public static void observe(net.minecraft.world.level.block.entity.BlockEntity be){if(be.getLevel() instanceof ServerLevel l&&!be.isRemoved()){var s=state(l);if(s.blocks.size()<MAX_ORIGINS||s.blocks.containsKey(be.getBlockPos()))s.blocks.put(be.getBlockPos().immutable(),l.getGameTime());}}
 static boolean hasActive(ServerLevel level){var s=WORLDS.get(level);return s!=null&&!s.active.isEmpty();}
 static boolean active(Level l,BlockPos p){if(!(l instanceof ServerLevel s))return false;var w=WORLDS.get(s);return w!=null&&w.active.values().stream().anyMatch(x->x.source.getPos().equals(p));}
 @SubscribeEvent public static void join(EntityJoinLevelEvent ev){if(ev.getLevel() instanceof ServerLevel l&&ev.getEntity() instanceof WireEntity w)state(l).wires.put(w.getId(),w);}
 @SubscribeEvent public static void leave(EntityLeaveLevelEvent ev){if(ev.getLevel() instanceof ServerLevel l&&ev.getEntity() instanceof WireEntity w){var s=WORLDS.get(l);if(s!=null)s.wires.remove(w.getId());}}
 @SubscribeEvent public static void unload(LevelEvent.Unload ev){if(ev.getLevel() instanceof ServerLevel l){var s=WORLDS.remove(l);if(s!=null)for(var link:s.active.values())link.close(l);}}
 private static void references(ServerLevel l,State s){
  s.earth.clear();for(var p:s.blocks.keySet()){if(!l.hasChunkAt(p))continue;var be=l.getBlockEntity(p);
   int terminal=be instanceof ProgrammableSourceEntity src&&src.physicallyGrounded()?1:be instanceof GridEntity g&&g.groundedElectrode()?0:-1;
   if(terminal>=0){var n=node(l,new BlockWireEndpoint(p,terminal));if(n!=null)s.earth.add(n.getNetwork());}
  }
 }
 private static boolean grounded(ServerLevel l,IElectricNode n){var s=WORLDS.get(l);return s!=null&&s.earth.contains(n.getNetwork());}
 private static IElectricNode node(ServerLevel l,BlockWireEndpoint ep){
  if(ep==null||!ep.isValid(l))return null;var b=ep.getElectricBehaviour(l);if(b==null||b.isPaused())return null;var n=ep.getNode(l);return n!=null&&n.getNetwork()!=null&&n.getNetwork().isConverged()&&Double.isFinite(n.getVoltage())?n:null;
 }
 private static List<Origin> origins(ServerLevel l,State s,Key k){
  if(k.wire()!=-1){var w=s.wires.get(k.wire());if(w==null)return List.of();List<Origin> r=new ArrayList<>();for(var p:DischargeConductors.wirePoints(w)){var ep=DischargeConductors.endpoint(l,w,p);if(ep!=null)r.add(new Origin(ep,p));}return r;}
  var ep=new BlockWireEndpoint(k.pos(),k.index());return DischargeConductors.points(l,ep).stream().map(p->new Origin(ep,p)).toList();
 }
 private static boolean wet(ServerLevel l,Vec3 p){return l.isRainingAt(BlockPos.containing(p).above());}
 private static ArcPhysics.Gap gap(ServerLevel l,Vec3 a,Vec3 b){return new ArcPhysics.Gap(1,a.distanceTo(b),wet(l,a)||wet(l,b),false,1);}
 private static Route route(ServerLevel l,Key key,Origin origin,IElectricNode a,DischargeTargetResolver.Target t,boolean start){
  if(t==null)return null;BlockWireEndpoint dest=null;double resistance=0,quality=1;
  if(t.kind()==DischargeTargetResolver.Kind.TERMINAL){
   dest=new BlockWireEndpoint(t.block(),t.terminal());
   // The same switch already owns its internal arc; never duplicate that branch.
   if(dest.equals(origin.endpoint()))return null;
   if(dest.getPos().equals(origin.endpoint().getPos())&&l.getBlockEntity(dest.getPos()) instanceof GridEntity g&&g.gridKind().airSwitch)return null;
  }else if(t.kind()==DischargeTargetResolver.Kind.CABLE){
   if(t.entityId()==key.wire()||!(l.getEntity(t.entityId()) instanceof WireEntity w))return null;
   dest=DischargeConductors.endpoint(l,w,t.point());if(dest==null)return null;
  }else if(t.kind()==DischargeTargetResolver.Kind.ENTITY){
   if(!(l.getEntity(t.entityId()) instanceof LivingEntity e)||!EntityArcTarget.eligible(e))return null;
   quality=EarthNetwork.feet(l,e);if(quality<=0)return null;var gear=SafetyGear.profile(e);
   resistance=ExposureProfile.resistance(gear,false,ContactPhysics.Path.HAND_GROUND,1)+ExposureProfile.resistance(gear,true,ContactPhysics.Path.HAND_GROUND,Math.sqrt(quality));
  }else if(t.kind()==DischargeTargetResolver.Kind.METAL){
   quality=EarthNetwork.connectedMetal(l,t.block());if(quality<=0)return null;resistance=2/Math.max(.05,quality);
  }else if(t.kind()==DischargeTargetResolver.Kind.EARTH){
   quality=EarthNetwork.at(l,t.block());if(quality<=0)return null;resistance=2/Math.max(.05,quality);
  }
  IElectricNode b=dest==null?null:node(l,dest);
  if(dest!=null&&(b==null||b==a))return null;
  if(b==null&&!grounded(l,a)||b!=null&&b.getNetwork()!=a.getNetwork()&&(!grounded(l,a)||!grounded(l,b)))return null;
  double v=start?SolverVoltageHistory.peak(a,b):a.getVoltage()-(b==null?0:b.getVoltage()),d=origin.point().distanceTo(t.point());
  if(d<.015||d>6||start&&!ArcPhysics.canStrike(v,gap(l,origin.point(),t.point())))return null;
  double score=DischargeRanking.score(d,1,quality);return new Route(t,dest,resistance,score);
 }
 private static Route find(ServerLevel l,Key k,Origin o,IElectricNode n){
  double reach=DischargeDynamics.airReach(Math.abs(SolverVoltageHistory.peak(n,null))*2,wet(l,o.point()));if(reach<.015)return null;
  var t=DischargeTargetResolver.find(l,BlockPos.containing(o.point()),o.point(),reach,x->route(l,k,o,n,x,true)!=null);
  Route best=route(l,k,o,n,t,true);
  // Soil is an actual reference candidate, not an arbitrary visual target.
  BlockPos start=BlockPos.containing(o.point());
  for(int dy=0;dy<=Math.min(6,(int)Math.ceil(reach));dy++){
   var p=start.below(dy);if(!l.hasChunkAt(p)||EarthNetwork.at(l,p)<=0)continue;
   Vec3 b=DischargeTargetResolver.surface(l,p,o.point());if(b==null||!DischargeTargetResolver.clear(l,o.point(),b,p))continue;
   var candidate=route(l,k,o,n,new DischargeTargetResolver.Target(p,-1,b,DischargeTargetResolver.Kind.EARTH,ConductiveStructure.Return.EARTH_LINK),true);
   if(candidate!=null&&(best==null||candidate.score()<best.score()))best=candidate;break;
  }
  return best;
 }
 private static void open(ServerLevel l,State s,Key k,Origin o,Route r,IElectricNode a){
  if(s.active.size()>=MAX_ACTIVE)return;var b=r.endpoint()==null?null:node(l,r.endpoint());
  if(r.endpoint()!=null&&b==null)return;
  // Do not add a duplicate reverse arc between two native nodes.
  for(var v:s.active.values())if(v.a==a&&v.b==b&&b!=null||v.a==b&&v.b==a&&b!=null)return;
  double inception=SolverVoltageHistory.peak(a,b);
  var global=GlobalElectricNetworks.getWorldNetworks(l);var network=b==null?a.getNetwork():global.prepareForConnection(o.endpoint(),r.endpoint());
  if(network==null||a.getNetwork()!=network||b!=null&&b.getNetwork()!=network)return;
  var w=new ArcChannelWire(a,b,gap(l,o.point(),r.target().point()));w.returnResistance(r.resistance());w.initialVoltage(inception);
  network.addWire(w);global.setDirty();s.active.put(k,new Link(k,o,r,a,b,w));
 }
 private static boolean update(ServerLevel l,State s,Link x){
  var a=node(l,x.source);if(a!=x.a||x.wire.getNetwork()==null)return false;
  if(x.dest!=null&&node(l,x.dest)!=x.b)return false;
  Origin o=null;double best=Double.POSITIVE_INFINITY;
  for(var p:origins(l,s,x.key))if(p.endpoint().equals(x.source)){double d=p.point().distanceToSqr(x.target.point());if(d<best){best=d;o=p;}}
  if(o==null)return false;
  var t=DischargeTargetResolver.refresh(l,o.point(),x.target);var r=route(l,x.key,o,a,t,false);
  if(r==null||!Objects.equals(r.endpoint(),x.dest))return false;
  double j=x.wire.drainJ(),body=x.wire.drainReturnJ();
  x.origin=o.point();x.target=t;x.wire.gap(gap(l,x.origin,t.point()));x.wire.returnResistance(r.resistance());
  if(j>0&&x.wire.live())ArcEffects.emit(l,x.source.getPos(),x.origin,t.point(),j,(int)l.getGameTime(),true,t.kind()==DischargeTargetResolver.Kind.ENTITY?t.entityId():-1);
  if(body>0&&t.kind()==DischargeTargetResolver.Kind.ENTITY&&l.getEntity(t.entityId()) instanceof LivingEntity e){
   var gear=SafetyGear.profile(e);ElectricalContactEngine.contact(l,e,body,ExposureProfile.bodyShare(body,gear,false,ContactPhysics.Path.HAND_GROUND),Double.NaN,ContactPhysics.Path.HAND_GROUND,gear);
  }
  // Re-evaluate loaded surroundings; transfer only to a substantially better eligible path.
  if(!x.wire.live())return false;
  if(++x.ticks%10==0){var alternative=find(l,x.key,o,a);if(alternative!=null&&!Objects.equals(alternative.target(),t)&&alternative.score()<r.score()*.7)return false;}
  return true;
 }
 @SubscribeEvent public static void tick(TickEvent.LevelTickEvent ev){
  if(ev.phase!=TickEvent.Phase.END||!(ev.level instanceof ServerLevel l)||NativeAuthorityRuntime.suppressed(l))return;var s=WORLDS.get(l);if(s==null)return;long now=l.getGameTime();
  references(l,s);
  for(var it=s.active.values().iterator();it.hasNext();){var x=it.next();if(!update(l,s,x)){x.close(l);it.remove();}}
  if(now%2!=0)return;s.blocks.entrySet().removeIf(e->now-e.getValue()>40);
  List<Key> keys=new ArrayList<>();
  for(var p:s.blocks.keySet()){if(!l.hasChunkAt(p))continue;var e=IElectric.getAt(l,p);if(e==null)continue;for(int i=0;i<Math.min(32,e.terminalCount());i++){var ep=new BlockWireEndpoint(p,i);var n=node(l,ep);if(n!=null&&Math.abs(SolverVoltageHistory.peak(n,null))>=250)keys.add(new Key(p,i,-1));}}
  for(var w:s.wires.values())if(w.isAlive()&&!w.isInsulated()){if(w.getEndpoint1() instanceof BlockWireEndpoint e&&node(l,e)!=null&&Math.abs(SolverVoltageHistory.peak(node(l,e),null))>=250||w.getEndpoint2() instanceof BlockWireEndpoint f&&node(l,f)!=null&&Math.abs(SolverVoltageHistory.peak(node(l,f),null))>=250)keys.add(new Key(BlockPos.ZERO,0,w.getId()));}
  if(keys.isEmpty())return;
  for(int i=0;i<Math.min(SCAN_BUDGET,keys.size());i++){var k=keys.get(Math.floorMod(s.cursor++,keys.size()));if(s.active.containsKey(k))continue;var points=origins(l,s,k);if(points.isEmpty())continue;
   // Rotate spatial samples, rather than scanning an entire long cable every tick.
   int samples=Math.min(2,points.size());Route best=null;Origin origin=null;IElectricNode source=null;
   for(int q=0;q<samples;q++){var o=points.get(Math.floorMod((int)(now/2)+q*7,points.size()));var n=node(l,o.endpoint());if(n==null)continue;var r=find(l,k,o,n);if(r!=null&&(best==null||r.score()<best.score())){best=r;origin=o;source=n;}}
   if(best!=null)open(l,s,k,origin,best,source);
  }
 }
}
