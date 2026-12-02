package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.patryk3211.powergrid.electricity.GlobalElectricNetworks;
import org.patryk3211.powergrid.electricity.base.*;
import org.patryk3211.powergrid.electricity.sim.node.*;
import org.patryk3211.powergrid.electricity.sim.solver.IOuterHook;
import org.patryk3211.powergrid.electricity.wire.*;
import java.util.*;
/** Unified passive conventional contact adapter. All electrical values are
 * game calibration, never a biological or safety model. One node per entity;
 * distinct contacted terminals and cable endpoints are deduplicated. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class ConventionalContacts {
 private static final int MAX_ENTITIES=256,MAX_PORTS=8,MAX_WIRES_PER_TICK=256;
 private static final Map<ServerLevel,World> WORLDS=new WeakHashMap<>();
 private static final class World {
  final Map<UUID,Body> bodies=new HashMap<>();
  final Map<UUID,Set<BlockWireEndpoint>> found=new HashMap<>();
  final Map<Integer,HangingWireEntity> wires=new LinkedHashMap<>();
  int cursor;double joules;int active,ports;long scans;
 }
 private static World world(ServerLevel l){return WORLDS.computeIfAbsent(l,k->new World());}
 private static final class Branch extends MonitoredResistance implements IOuterHook {
  private double j;private final SignalSampler sampler=new SignalSampler();private double hz=Double.NaN;
  Branch(IElectricNode a,IElectricNode b,double r){super(r,a,b);}
  @Override public void postUpperSolve(){if(getNetwork()==null||!isConverged())return;double v=potentialDifference(),i=current(),dt=getNetwork().getDeltaTime();var sample=sampler.add(v,i,dt);synchronized(this){j+=GridProtection.dissipated(v,i,dt);if(sample!=null)hz=sample.frequency();}}
  synchronized double drain(){double e=j;j=0;return e;}
  synchronized double frequency(){return hz;}
 }
 private static final class Body {
  final FloatingNode node=new FloatingNode();final Map<BlockWireEndpoint,Branch> ports=new HashMap<>();Branch ground;
  ExposureProfile.Gear gear;ContactPhysics.Path path=ContactPhysics.Path.HAND_GROUND;
  void deliver(ServerLevel l,LivingEntity e,World w){
   double energy=0,body=0,hz=Double.NaN;
   for(var b:ports.values()){double j=b.drain();energy+=j;body+=ExposureProfile.bodyShare(j,gear,false,path);if(Double.isFinite(b.frequency()))hz=b.frequency();}
   if(ground!=null){double j=ground.drain();energy+=j;body+=ExposureProfile.bodyShare(j,gear,true,path);}
   w.joules+=energy;
   if(e!=null&&energy>0)ElectricalContactEngine.contact(l,e,energy,body,hz,path,gear);
  }
  void clear(ServerLevel l){
   var global=GlobalElectricNetworks.getWorldNetworks(l);var n=node.getNetwork();
   for(var b:ports.values())b.remove();ports.clear();if(ground!=null){ground.remove();ground=null;}
   if(n!=null){node.remove();global.scheduleIslandDiscovery(n);global.setDirty();}
  }
  void refresh(ServerLevel l,Set<BlockWireEndpoint> wanted,LivingEntity e,double soil){
   gear=SafetyGear.profile(e);path=wanted.size()>1?ContactPhysics.Path.HAND_HAND:ContactPhysics.Path.HAND_GROUND;
   var global=GlobalElectricNetworks.getWorldNetworks(l);
   for(var it=ports.entrySet().iterator();it.hasNext();){var p=it.next();var b=p.getValue();
    if(!wanted.contains(p.getKey())||!p.getKey().isValid(l)||p.getKey().getNode(l)!=b.getNode1()||b.getNetwork()==null||b.getNetwork()!=node.getNetwork()){
     var n=b.getNetwork();b.remove();global.scheduleIslandDiscovery(n);it.remove();
    }}
   double resistance=ExposureProfile.resistance(gear,false,path,1);
   for(var p:wanted){if(ports.containsKey(p)){var branch=ports.get(p);if(branch.getResistance()!=resistance)branch.setResistance(resistance);continue;}
    if(!p.isValid(l)||p.getNode(l)==null)continue;
    var net=global.prepareForConnection(p,node);if(net==null)continue;
    var branch=new Branch(p.getNode(l),node,resistance);net.addWire(branch);ports.put(p,branch);global.setDirty();
   }
   if(soil>0&&!ports.isEmpty()&&node.getNetwork()!=null){
    double resistanceEarth=ExposureProfile.resistance(gear,true,path,Math.sqrt(soil));
    if(ground==null||ground.getNetwork()!=node.getNetwork()){if(ground!=null)ground.remove();ground=new Branch(node,null,resistanceEarth);node.getNetwork().addWire(ground);}
    else if(ground.getResistance()!=resistanceEarth)ground.setResistance(resistanceEarth);
   }else if(ground!=null){var n=ground.getNetwork();ground.remove();ground=null;global.scheduleIslandDiscovery(n);}
  }
 }
 private static void add(World w,LivingEntity e,BlockWireEndpoint p){
  if(!w.found.containsKey(e.getUUID())&&w.found.size()>=MAX_ENTITIES)return;
  var set=w.found.computeIfAbsent(e.getUUID(),k->new LinkedHashSet<>());if(set.size()<MAX_PORTS)set.add(p);
 }
 @SubscribeEvent public static void join(EntityJoinLevelEvent ev){if(ev.getLevel() instanceof ServerLevel l&&ev.getEntity() instanceof HangingWireEntity wire)world(l).wires.put(wire.getId(),wire);}
 @SubscribeEvent public static void leave(EntityLeaveLevelEvent ev){if(ev.getLevel() instanceof ServerLevel l&&ev.getEntity() instanceof HangingWireEntity){var w=WORLDS.get(l);if(w!=null)w.wires.remove(ev.getEntity().getId());}}
 @SubscribeEvent public static void unload(LevelEvent.Unload ev){if(ev.getLevel() instanceof ServerLevel l){var w=WORLDS.remove(l);if(w!=null)for(var b:w.bodies.values())b.clear(l);}}
 @SubscribeEvent public static void living(LivingEvent.LivingTickEvent ev){
  var e=ev.getEntity();if(!(e.level() instanceof ServerLevel l)||!EntityArcTarget.eligible(e))return;
  // Local collision queries only, not a global block or terrain scan.
  var box=e.getBoundingBox().inflate(.13);int checked=0;
  for(var p:BlockPos.betweenClosed(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ))){
   if(++checked>64)break;if(!l.hasChunkAt(p))continue;
   var electric=IElectric.getAt(l,p);if(electric==null)continue;
   var master=LargeEquipmentAssembly.master(l,p);
   if(l.getBlockEntity(master) instanceof GridEntity grid&&(grid.gridKind()==GridKind.GROUND||grid.gridKind()==GridKind.MESH))continue;
   var state=l.getBlockState(p);
   for(int i=0;i<Math.min(16,electric.terminalCount());i++){
    var placement=electric.terminal(state,i);if(placement==null)continue;
    boolean touching=false;
    if(placement instanceof TerminalBoundingBox terminal){for(var shape:terminal.getShape().toAabbs())if(shape.move(p).intersects(box)){touching=true;break;}}
    else touching=box.contains(IElectric.getTerminalPos(l,p,i));
    if(touching){var endpoint=new BlockWireEndpoint(master.immutable(),i);if(endpoint.isValid(l))add(world(l),e,endpoint);}
   }
  }
 }
 static void movingConductors(ServerLevel l,GridEntity g){
  if(!g.gridKind().airSwitch)return;var w=world(l);
  for(int i=0;i<2;i++){
   var ep=new BlockWireEndpoint(g.getBlockPos(),i);var pts=DischargeConductors.points(l,ep);
   if(pts.size()<2)continue;Vec3 a=pts.get(1),b=pts.get(pts.size()-1);
   for(var e:l.getEntitiesOfClass(LivingEntity.class,new AABB(a,b).inflate(.15),EntityArcTarget::eligible)){
    var box=e.getBoundingBox().inflate(.12);
    if(box.contains(a)||box.contains(b)||box.clip(a,b).isPresent())add(w,e,ep);
   }
  }
 }
 private static void cable(ServerLevel l,World w,HangingWireEntity wire){
  if(!wire.isAlive()||wire.isInsulated()||wire.getWire()==null||wire.terminalPos1==null||wire.terminalPos2==null)return;
  if(!(wire.getEndpoint1() instanceof BlockWireEndpoint a)||!(wire.getEndpoint2() instanceof BlockWireEndpoint b)||!a.isValid(l)||!b.isValid(l))return;
  var points=new ArrayList<Vec3>();points.add(wire.terminalPos1);
  if(wire.curveParams!=null&&!wire.curveParams.isVertical())wire.curveParams.runForPoints(48,(x,y,z)->points.add(wire.position().add(x,y,z)));
  points.add(wire.terminalPos2);
  // Catenary samples may be in the opposite direction; sort along the span.
  Vec3 axis=wire.terminalPos2.subtract(wire.terminalPos1);
  points.sort(Comparator.comparingDouble(v->v.subtract(wire.terminalPos1).dot(axis)));
  AABB bounds=new AABB(points.get(0),points.get(0));for(var p:points)bounds=bounds.minmax(new AABB(p,p));
  int checked=0;for(var e:l.getEntitiesOfClass(LivingEntity.class,bounds.inflate(.15),EntityArcTarget::eligible)){
   if(++checked>32)break;var box=e.getBoundingBox().inflate(.12);
   boolean touching=false;
   for(int i=1;i<points.size();i++){var p=points.get(i-1);var q=points.get(i);if(box.contains(p)||box.contains(q)||box.clip(p,q).isPresent()){touching=true;break;}}
   if(touching){Vec3 center=e.getBoundingBox().getCenter();add(w,e,center.distanceToSqr(wire.terminalPos1)<=center.distanceToSqr(wire.terminalPos2)?a:b);}
  }
 }
 @SubscribeEvent public static void tick(TickEvent.LevelTickEvent ev){
  if(ev.phase!=TickEvent.Phase.END||!(ev.level instanceof ServerLevel l))return;
  var w=WORLDS.get(l);if(w==null)return;
  var wires=new ArrayList<>(w.wires.values());int size=wires.size();
  if(size>0){int count=Math.min(size,MAX_WIRES_PER_TICK);for(int i=0;i<count;i++)cable(l,w,wires.get((w.cursor+i)%size));w.cursor=(w.cursor+count)%size;w.scans+=count;}
  for(var it=w.bodies.entrySet().iterator();it.hasNext();){var p=it.next();var body=p.getValue();
   var e=l.getEntity(p.getKey()) instanceof LivingEntity living&&EntityArcTarget.eligible(living)?living:null;
   body.deliver(l,e,w);var wanted=w.found.get(p.getKey());
   if(e==null||wanted==null||wanted.isEmpty()){body.clear(l);it.remove();}
  }
  for(var p:w.found.entrySet()){
   if(!(l.getEntity(p.getKey()) instanceof LivingEntity e)||!EntityArcTarget.eligible(e))continue;
   double soil=EarthNetwork.feet(l,e);
   if(soil<=0&&p.getValue().size()<2){var old=w.bodies.remove(p.getKey());if(old!=null)old.clear(l);continue;}
   if(!w.bodies.containsKey(p.getKey())&&w.bodies.size()>=MAX_ENTITIES)continue;
   var body=w.bodies.computeIfAbsent(p.getKey(),k->new Body());body.refresh(l,p.getValue(),e,soil);
  }
  w.active=w.bodies.size();w.ports=w.bodies.values().stream().mapToInt(b->b.ports.size()).sum();w.found.clear();
 }
 static String report(ServerLevel l){var w=WORLDS.get(l);return w==null?"Contacts: none":String.format(Locale.ROOT,"Contact entities %d | ports %d | hanging wires %d | scans %d | solved contact energy %.4f J",w.active,w.ports,w.wires.size(),w.scans,w.joules);}
}
