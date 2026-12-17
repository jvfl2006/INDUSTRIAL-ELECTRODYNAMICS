package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;

/** Native world bridge. The graph owns every transient electrical load;
 * geometry is checked before solving and only solved energy is delivered.
 * No legacy branch or second simulation. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class NativeWorldEffects {
    private record Target(NativeWorldConductors.Port port,BlockPos earth,UUID entity){}
    private record Link(UUID id,NativeWorldConductors.Port from,Target to,Vec3 end){}
    private static final class State{
        final Set<UUID> observed=new LinkedHashSet<>();
        final Map<UUID,Link> arcs=new LinkedHashMap<>();
        final Map<UUID,EmbeddedTransientEffects.ContactSpec> contacts=new HashMap<>();
        EmbeddedTransientEffects.Frame last=new EmbeddedTransientEffects.Frame(List.of(),List.of());
        int cursor,contactCursor;
        final java.util.ArrayDeque<Vec3> lightning=new java.util.ArrayDeque<>();
        final LinkedHashSet<UUID> observedLightning=new LinkedHashSet<>();
        List<NativeWorldConductors.Port> moving=List.of();
    }
    private static final Map<ServerLevel,State> WORLDS=new WeakHashMap<>();
    private static State state(ServerLevel l){return WORLDS.computeIfAbsent(l,k->new State());}
    private NativeWorldEffects(){}
    static void unload(ServerLevel l){WORLDS.remove(l);NativeTeslaRF.unload(l);}
    static EmbeddedTransientEffects.Frame lastFrame(ServerLevel l){return state(l).last;}
    @SubscribeEvent public static void living(LivingEvent.LivingTickEvent event){
        var e=event.getEntity();
        if(e.level() instanceof ServerLevel l&&NativeAuthorityRuntime.durableOwns(l)&&EntityArcTarget.eligible(e)){
            var s=state(l);if(s.observed.size()<256)s.observed.add(e.getUUID());
        }
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void lightning(net.minecraftforge.event.entity.EntityJoinLevelEvent event){
        if(!(event.getLevel() instanceof ServerLevel level)||!(event.getEntity() instanceof net.minecraft.world.entity.LightningBolt bolt)
            ||event.loadedFromDisk()||!level.isThundering()||!NativeAuthorityRuntime.durableOwns(level))return;
        var s=state(level);if(!s.observedLightning.add(bolt.getUUID()))return;
        while(s.observedLightning.size()>256)s.observedLightning.remove(s.observedLightning.iterator().next());
        if(s.lightning.size()<16)s.lightning.addLast(bolt.position());
    }
    private static boolean sky(ServerLevel level,Vec3 point){
        var block=BlockPos.containing(point);return NativeLoadedWorld.loaded(level,block)&&level.canSeeSky(block.above());
    }
    private static NativeWorldConductors.Port rodPort(ServerLevel level,Vec3 strike,List<NativeWorldConductors.Port> ports){
        // A vanilla upright rod struck by vanilla lightning may be electrically
        // coupled to an IED terminal immediately beneath it. The rod is not
        // an invisible wire; the terminal must actually be below its block.
        var hit=BlockPos.containing(strike);
        for(var pos:List.of(hit,hit.below())){
            var bs=NativeLoadedWorld.state(level,pos);
            if(bs==null||!bs.is(net.minecraft.world.level.block.Blocks.LIGHTNING_ROD)
                ||bs.getValue(net.minecraft.world.level.block.LightningRodBlock.FACING)!=net.minecraft.core.Direction.UP)continue;
            var below=pos.below();
            return ports.stream().filter(p->BlockPos.containing(p.point()).equals(below)
                ||p.anchor().equals(below)&&p.point().distanceToSqr(pos.getCenter())<=2.25)
                .min(Comparator.comparingDouble(p->p.point().distanceToSqr(pos.getCenter()))).orElse(null);
        }
        return null;
    }
    private static NativeWorldConductors.Port shieldPort(ServerLevel level,EmbeddedPermanentGrid grid,Vec3 point,
                                                           LightningEarthPath earth,NativeWorldConductors.Port candidate){
        // Existing bare cable can be installed as an overhead grounded shield.
        // Geometry is a bounded interception heuristic, not a certified protection zone.
        NativeWorldConductors.Port best=null;double score=Double.POSITIVE_INFINITY;
        for(var id:grid.physicalCableIds()){
            var view=NativeWorldConductors.cable(level,grid,id);if(view==null||!NativeWorldConductors.exposed(view))continue;
            var spec=grid.cableSpec(id).orElse(null);if(spec==null)continue;
            if(earth.resistance(spec.a()).isEmpty()&&earth.resistance(spec.b()).isEmpty())continue;
            for(var segment:NativeWorldConductors.segments(level,view)){
                var p=NativeWorldConductors.closest(segment.a(),segment.b(),point);
                double dx=p.x-point.x,dz=p.z-point.z,horizontal=dx*dx+dz*dz;
                if(horizontal>9||p.y<candidate.point().y+1||p.y<point.y-.5||p.y>point.y+12||!sky(level,p))continue;
                var t=NativeWorldConductors.cableTerminal(spec,view.visual(),p);
                if(earth.resistance(t).isEmpty())continue;
                double d=horizontal+(p.y-point.y)*(p.y-point.y)*.1;
                if(d<score){score=d;best=new NativeWorldConductors.Port(t,p,BlockPos.containing(p));}
            }
        }
        return best;
    }
    private static void strike(ServerLevel level,EmbeddedPermanentGrid grid,State s,List<NativeWorldConductors.Port> ports){
        while(!s.lightning.isEmpty()){
            var point=s.lightning.removeFirst();var hitBlock=BlockPos.containing(point);
            if(!NativeLoadedWorld.loaded(level,hitBlock))continue;
            // Candidate positions come from the same loaded terminal/cable geometry as the arc engine.
            var near=ports.stream().filter(p->p.point().distanceToSqr(point)<=144
                &&NativeLoadedWorld.loaded(level,p.anchor())&&NativeLoadedWorld.loaded(level,BlockPos.containing(p.point()))
                &&level.canSeeSky(BlockPos.containing(p.point()).above()))
                .sorted(java.util.Comparator.comparingDouble(p->p.point().distanceToSqr(point))).toList();
            var rod=rodPort(level,point,ports);
            // A direct strike is allowed to hit an intact insulated cable too.
            // Human contact/arc exposure rules are deliberately unchanged.
            NativeWorldConductors.Port directCable=null;double cableDistance=2.25;
            for(var id:grid.physicalCableIds()){
                var view=NativeWorldConductors.cable(level,grid,id);if(view==null||view.physical().thermal().conductorFailed())continue;
                var edge=grid.cableSpec(id).orElse(null);if(edge==null)continue;
                var aabb=new AABB(view.visual().a(),view.visual().b()).inflate(2+view.visual().a().distanceTo(view.visual().b())*.25);
                if(!aabb.contains(point))continue;
                for(var segment:NativeWorldConductors.segments(level,view)){
                    var p=NativeWorldConductors.closest(segment.a(),segment.b(),point);
                    double d=p.distanceToSqr(point);if(d>=cableDistance||!sky(level,p))continue;
                    cableDistance=d;directCable=new NativeWorldConductors.Port(NativeWorldConductors.cableTerminal(edge,view.visual(),p),p,BlockPos.containing(p));
                }
            }
            if(near.isEmpty()&&rod==null&&directCable==null)continue;
            var first=rod!=null?rod:directCable!=null&&(near.isEmpty()||cableDistance<near.get(0).point().distanceToSqr(point))?directCable:near.get(0);
            var earth=grid.lightningEarthPath();
            var shield=rod==null?shieldPort(level,grid,point,earth,first):null;
            if(shield!=null){grid.stageLightning(shield.terminal(),null,true);continue;}
            boolean direct=rod!=null||first.point().distanceToSqr(point)<=2.25;
            var a=first.terminal();
            if(grid.effectGrounded(a)){grid.stageLightning(a,null,direct);continue;}
            // No arbitrary grounding of a floating installation: represent only a
            // differential induced disturbance where a distinct return is present.
            for(var candidate:near){
                if(candidate.terminal().equals(a)||candidate.point().distanceToSqr(first.point())<.25
                    ||!grid.effectConnected(a,candidate.terminal()))continue;
                grid.stageLightning(a,candidate.terminal(),false);break;
            }
        }
    }
    private static boolean contacts(ServerLevel level,EmbeddedPermanentGrid grid,State state,List<NativeWorldConductors.Port> conductors){
        var wanted=new HashMap<UUID,EmbeddedTransientEffects.ContactSpec>();
        // Loaded entity collision queries complement LivingTickEvent: a
        // resident entity must not disappear from the electrical world merely
        // because its vanilla AI tick is suspended.
        for(int i=0;i<Math.min(128,conductors.size())&&state.observed.size()<256;i++){
            var p=conductors.get(Math.floorMod(state.contactCursor++,conductors.size())).point();
            for(var e:level.getEntitiesOfClass(LivingEntity.class,new AABB(p,p).inflate(1),EntityArcTarget::eligible)){
                if(state.observed.size()>=256)break;state.observed.add(e.getUUID());
            }
        }
        for(var id:state.observed){
            if(!(level.getEntity(id) instanceof LivingEntity e)||!EntityArcTarget.eligible(e))continue;
            var box=e.getBoundingBox().inflate(.13);var ports=new LinkedHashSet<EmbeddedPermanentGrid.Terminal>();int checked=0;
            for(var p:BlockPos.betweenClosed(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ))){
                if(++checked>64||ports.size()>=8)break;
                var bs=NativeLoadedWorld.state(level,p);if(bs==null||!(bs.getBlock() instanceof IedTerminalProvider provider))continue;
                for(int i=0;i<Math.min(16,provider.terminalCount())&&ports.size()<8;i++){
                    if(!NativeEffectGeometry.touches(provider.nativeTerminal(bs,i),p,box))continue;
                    var port=NativeWorldConductors.terminal(level,p,i);if(port==null)continue;
                    var d=grid.deviceSpec(port.terminal().device()).orElseThrow();
                    if(!d.type().equals("grid:GROUND")&&!d.type().equals("grid:MESH"))ports.add(port.terminal());
                }
            }
            checked=0;
            for(var cable:level.getEntitiesOfClass(NativeHangingCableEntity.class,box.inflate(.15))){
                if(++checked>32||ports.size()>=8)break;
                var view=NativeWorldConductors.cable(level,grid,cable.getUUID());if(view==null||!NativeWorldConductors.exposed(view))continue;
                var spec=grid.cableSpec(cable.getUUID()).orElse(null);if(spec==null)continue;
                for(var segment:NativeWorldConductors.segments(level,view))if(NativeWorldConductors.intersects(segment,box)){
                    ports.add(NativeWorldConductors.cableTerminal(spec,view.visual(),NativeWorldConductors.closest(segment.a(),segment.b(),box.getCenter())));break;
                }
            }
            // Moving switch blades may extend beyond the block containing a
            // terminal; consult the same loaded native mechanism geometry.
            for(var point:state.moving){
                if(ports.size()>=8)break;
                if(box.contains(point.point()))ports.add(point.terminal());
            }
            double soil=EarthNetwork.feet(level,e);
            var gear=SafetyGear.profile(e);
            if(!ports.isEmpty()){
                double ground=ports.stream().anyMatch(grid::effectGrounded)?soil:0;
                if(ports.size()>1||ground>0){
                    var path=ports.size()>1?ContactPhysics.Path.HAND_HAND:ContactPhysics.Path.HAND_GROUND;
                    wanted.put(id,new EmbeddedTransientEffects.ContactSpec(id,List.copyOf(ports),path,gear,ground,1,false));
                    continue;
                }
            }
            // A finite, verified earth return is also required for step
            // exposure; never ground a floating circuit as a convenience.
            if(soil<=0||!e.onGround())continue;
            EmbeddedPermanentGrid.Terminal step=null;double coupling=0;
            var feet=e.position();double yaw=Math.toRadians(e.getYRot()),stride=Math.max(.12,Math.min(.65,e.getBbWidth()*.45));
            for(var p:BlockPos.betweenClosed(BlockPos.containing(feet.add(-3,-2,-3)),BlockPos.containing(feet.add(3,2,3)))){
                var d=grid.deviceAt(p.asLong()).flatMap(grid::deviceSpec).orElse(null);
                if(d==null||!d.type().equals("grid:GROUND")&&!d.type().equals("grid:MESH")||!NativeLoadedWorld.loaded(level,p))continue;
                var t=new EmbeddedPermanentGrid.Terminal(d.id(),0);if(!grid.effectGrounded(t))continue;
                if(d.type().equals("grid:GROUND")&&!GroundElectrodeState.read(grid.deviceState(d.id()).getCompound("IEDGrid")).valid())continue;
                var center=p.getCenter();double dx=feet.x-center.x,dz=feet.z-center.z;
                if(Math.hypot(dx,dz)>=2.4)continue;
                double sx=stride*Math.cos(yaw),sz=stride*Math.sin(yaw);
                double q=GroundField.stepCoupling(Math.hypot(dx+sx,dz+sz),Math.hypot(dx-sx,dz-sz),1,d.type().equals("grid:MESH"));
                if(q>Math.max(1e-4,coupling)){coupling=q;step=t;}
            }
            if(step!=null)wanted.put(id,new EmbeddedTransientEffects.ContactSpec(id,List.of(step),ContactPhysics.Path.STEP,gear,soil,coupling,false));
        }
        for(var entry:state.contacts.entrySet())if(!Objects.equals(entry.getValue(),wanted.get(entry.getKey())))grid.removeContactEffect(entry.getKey());
        var groups=new LinkedHashMap<UUID,List<EmbeddedPermanentGrid.Terminal>>();
        for(var entry:wanted.entrySet())groups.put(entry.getKey(),entry.getValue().ports());
        boolean changed=grid.stageWorldConnections(NativeMetalContacts.scan(level,grid,conductors),groups);
        for(var spec:wanted.values())grid.stageWorldContact(spec);
        state.contacts.clear();state.contacts.putAll(wanted);state.observed.clear();return changed;
    }
    private static List<NativeWorldConductors.Port> ports(ServerLevel l,EmbeddedPermanentGrid grid){
        var out=new ArrayList<NativeWorldConductors.Port>();
        for(var device:grid.deviceSpecs()){
            if(out.size()>=4096)break;
            if(device.type().equals(NativeCableJunction.TYPE))continue;
            var pos=BlockPos.of(device.position());var bs=NativeLoadedWorld.state(l,pos);
            if(bs==null||!(bs.getBlock() instanceof IedTerminalProvider provider))continue;
            for(int j=0;j<Math.min(32,provider.terminalCount())&&out.size()<4096;j++){
                var p=NativeWorldConductors.terminal(l,pos,j);if(p!=null){
                    out.add(p);
                    if(bs.getBlock() instanceof NativeGridBlock g&&g.kind.airSwitch){
                        int motion=bs.getValue(EquipmentMotionProperties.MOTION);
                        for(var point:NativeWorldConductors.movingPoints(l,pos,j,motion))
                            if(out.size()<4096&&NativeLoadedWorld.loaded(l,BlockPos.containing(point)))out.add(new NativeWorldConductors.Port(p.terminal(),point,BlockPos.containing(point)));
                    }
                }
            }
        }
        for(var id:grid.physicalCableIds()){
            if(out.size()>=4096)break;
            var view=NativeWorldConductors.cable(l,grid,id);if(view==null||!NativeWorldConductors.exposed(view))continue;
            var cable=grid.cableSpec(id).orElseThrow();var segs=NativeWorldConductors.segments(l,view);
            int stride=Math.max(1,(segs.size()+31)/32);
            for(int j=0;j<segs.size()&&out.size()<4096;j+=stride){
                var seg=segs.get(j);var p=seg.a().lerp(seg.b(),.5);var terminal=NativeWorldConductors.cableTerminal(cable,view.visual(),p);
                out.add(new NativeWorldConductors.Port(terminal,p,BlockPos.containing(p)));
            }
        }return out;
    }
    private static ArcPhysics.Gap gap(ServerLevel l,Vec3 a,Vec3 b){
        return new ArcPhysics.Gap(1,a.distanceTo(b),l.isRainingAt(BlockPos.containing(a).above())||l.isRainingAt(BlockPos.containing(b).above()),false,1);
    }
    private static boolean path(ServerLevel l,NativeWorldConductors.Port from,Vec3 end,BlockPos allowed){
        double length=from.point().distanceTo(end);
        return length>=.015&&length<=6&&DischargeTargetResolver.clear(l,from.point(),end,allowed);
    }
    private static Link refresh(ServerLevel l,EmbeddedPermanentGrid grid,List<NativeWorldConductors.Port> ports,Link link,boolean starting){
        var from=link.from();if(!ports.contains(from)||!starting&&!grid.acceptedArc(link.id()))return null;
        var to=link.to();Vec3 end;double r=0;BlockPos allowed=null;EmbeddedPermanentGrid.Terminal dest=null;
        if(to.port()!=null){
            var port=to.port();if(!ports.contains(port)||from.terminal().equals(port.terminal())||!grid.effectConnected(from.terminal(),port.terminal()))return null;
            if(from.terminal().device().equals(port.terminal().device())){
                var d=grid.deviceSpec(from.terminal().device()).orElseThrow();
                if(d.type().startsWith("grid:")&&GridKind.valueOf(d.type().substring(5)).airSwitch)return null;
            }
            dest=port.terminal();end=port.point();allowed=BlockPos.containing(end);
        }else{
            if(!grid.effectGrounded(from.terminal()))return null;
            if(to.entity()!=null){
                if(!(l.getEntity(to.entity()) instanceof LivingEntity e)||!EntityArcTarget.eligible(e))return null;
                double q=EarthNetwork.feet(l,e);if(q<=0)return null;var gear=SafetyGear.profile(e);
                r=ExposureProfile.resistance(gear,false,ContactPhysics.Path.HAND_GROUND,1)+ExposureProfile.resistance(gear,true,ContactPhysics.Path.HAND_GROUND,Math.sqrt(q));
                end=EntityArcTarget.point(e,from.point());
            }else{
                if(to.earth()==null||!NativeLoadedWorld.loaded(l,to.earth()))return null;
                double q=EarthNetwork.at(l,to.earth());if(q<=0&&ConductiveStructure.isMetal(l,to.earth()))q=EarthNetwork.connectedMetal(l,to.earth());
                if(q<=0)return null;r=2/Math.max(.05,q);end=DischargeTargetResolver.surface(l,to.earth(),from.point());allowed=to.earth();if(end==null)return null;
            }
        }
        if(!path(l,from,end,allowed))return null;
        var g=gap(l,from.point(),end);
        if(starting){var peak=grid.acceptedEffectPeak(from.terminal(),dest);if(peak.isEmpty()||!ArcPhysics.canStrike(peak.getAsDouble(),g))return null;}
        try{grid.stageWorldArc(new EmbeddedTransientEffects.ArcSpec(link.id(),from.terminal(),dest,g,r));}
        catch(IllegalArgumentException ex){return null;}
        return new Link(link.id(),from,to,end);
    }
    private static void arcs(ServerLevel l,EmbeddedPermanentGrid grid,State state,List<NativeWorldConductors.Port> ports){
        for(var it=state.arcs.entrySet().iterator();it.hasNext();){
            var e=it.next();var next=refresh(l,grid,ports,e.getValue(),false);
            if(next==null){grid.removeArcEffect(e.getKey());it.remove();}else e.setValue(next);
        }
        if(ports.isEmpty())return;
        // Bounded terminal scan every tick; retain the former average earth-scan budget.
        for(int i=0;i<Math.min(12,ports.size())&&state.arcs.size()<64;i++){
            var from=ports.get(Math.floorMod(state.cursor++,ports.size()));
            if(state.arcs.values().stream().anyMatch(a->a.from().terminal().equals(from.terminal())))continue;
            var candidates=new ArrayList<Target>();
            ports.stream().filter(p->!from.terminal().equals(p.terminal())&&p.point().distanceToSqr(from.point())<=36&&grid.effectConnected(from.terminal(),p.terminal()))
                .sorted(Comparator.<NativeWorldConductors.Port>comparingInt(p->p.terminal().device().equals(from.terminal().device())?0:1)
                    .thenComparingDouble(p->p.point().distanceToSqr(from.point()))).limit(24).forEach(p->candidates.add(new Target(p,null,null)));
            var ground=grid.acceptedEffectPeak(from.terminal(),null);
            if(i<3&&ground.isPresent()&&Math.abs(ground.getAsDouble())>=250){
                double reach=DischargeDynamics.airReach(Math.abs(ground.getAsDouble()),l.isRainingAt(BlockPos.containing(from.point()).above()));
                if(reach>=.015){
                    var start=BlockPos.containing(from.point());int range=Math.min(6,(int)Math.ceil(reach));var earth=new ArrayList<BlockPos>();
                    for(var p:BlockPos.betweenClosed(start.offset(-range,-range,-range),start.offset(range,range,range))){
                        if(!NativeLoadedWorld.loaded(l,p)||Vec3.atCenterOf(p).distanceToSqr(from.point())>(reach+.87)*(reach+.87))continue;
                        if(EarthNetwork.at(l,p)>0||ConductiveStructure.isMetal(l,p))earth.add(p.immutable());
                    }
                    earth.stream().sorted(Comparator.comparingDouble(p->Vec3.atCenterOf(p).distanceToSqr(from.point()))).limit(12).forEach(p->candidates.add(new Target(null,p,null)));
                    int checked=0;for(var e:l.getEntitiesOfClass(LivingEntity.class,new AABB(from.point(),from.point()).inflate(reach),EntityArcTarget::eligible)){
                        if(++checked>16)break;candidates.add(new Target(null,null,e.getUUID()));
                    }
                }
            }
            for(var target:candidates){
                var next=refresh(l,grid,ports,new Link(UUID.randomUUID(),from,target,from.point()),true);
                if(next!=null){state.arcs.put(next.id(),next);break;}
            }
        }
    }
    static void prepare(ServerLevel l,EmbeddedPermanentGrid grid){
        var s=state(l);var ports=ports(l,grid);
        s.moving=ports.stream().filter(p->{var d=grid.deviceSpec(p.terminal().device()).orElse(null);return d!=null&&d.type().startsWith("grid:")&&GridKind.valueOf(d.type().substring(5)).airSwitch;}).toList();
        boolean topologyChanged=contacts(l,grid,s,ports);
        if(topologyChanged){
            // Arc geometry and voltage belong to the last accepted topology.
            // Revalidate against the next accepted interval rather than forcing
            // an owner barrier or carrying arcs across a split island.
            for(var id:s.arcs.keySet())grid.removeArcEffect(id);
            s.arcs.clear();
        }else arcs(l,grid,s,ports);
        grid.monitorEffectTerminals(ports.stream().map(NativeWorldConductors.Port::terminal).distinct().toList());
        NativeTeslaRF.prepare(l,grid,ports);
        // Apply after other world topology/effect preparation; no later topology
        // rebuild should detach the event before its single logical solve.
        if(!topologyChanged)strike(l,grid,s,ports);
    }
    static void deliver(ServerLevel l,EmbeddedPermanentGrid grid){
        var frame=grid.drainEffects();
        NativeTeslaRF.deliver(l,grid);
        NativeWorldConductors.deliverDeviceEffects(l,grid);
        deliverDetached(l,frame);
    }
    // World delivery only: the electrical frame was produced by the grid owner.
    static void deliverDetached(ServerLevel l,EmbeddedTransientEffects.Frame frame){
        var s=state(l);s.last=frame;
        for(var sample:frame.contacts())if(l.getEntity(sample.entity()) instanceof LivingEntity e&&EntityArcTarget.eligible(e))
            ElectricalContactEngine.contact(l,e,sample.joules(),sample.bodyJ(),sample.hz(),sample.path(),sample.gear());
        for(var sample:frame.arcs()){
            var link=s.arcs.get(sample.id());if(link==null)continue;
            var entity=link.to().entity()==null?null:l.getEntity(link.to().entity());
            if(sample.emits())ArcEffects.emit(l,link.from().anchor(),link.from().point(),link.end(),sample.channelJ(),(int)l.getGameTime(),true,entity==null?-1:entity.getId());
            if(sample.returnJ()>0&&entity instanceof LivingEntity e&&EntityArcTarget.eligible(e)){
                var gear=SafetyGear.profile(e);var path=ContactPhysics.Path.HAND_GROUND;
                ElectricalContactEngine.contact(l,e,sample.returnJ(),ExposureProfile.bodyShare(sample.returnJ(),gear,false,path),Double.NaN,path,gear);
            }
            if(!sample.live())s.arcs.remove(sample.id());
        }
    }
}

