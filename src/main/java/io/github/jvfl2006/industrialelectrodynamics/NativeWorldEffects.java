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
        int cursor;
        List<NativeWorldConductors.Port> moving=List.of();
    }
    private static final Map<ServerLevel,State> WORLDS=new WeakHashMap<>();
    private static State state(ServerLevel l){return WORLDS.computeIfAbsent(l,k->new State());}
    private NativeWorldEffects(){}
    static void unload(ServerLevel l){WORLDS.remove(l);}
    static EmbeddedTransientEffects.Frame lastFrame(ServerLevel l){return state(l).last;}
    @SubscribeEvent public static void living(LivingEvent.LivingTickEvent event){
        var e=event.getEntity();
        if(e.level() instanceof ServerLevel l&&NativeAuthorityRuntime.durableOwns(l)&&EntityArcTarget.eligible(e)){
            var s=state(l);if(s.observed.size()<256)s.observed.add(e.getUUID());
        }
    }
    private static void contacts(ServerLevel level,EmbeddedPermanentGrid grid,State state){
        var wanted=new HashMap<UUID,EmbeddedTransientEffects.ContactSpec>();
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
            if(ports.isEmpty())continue;
            // Contacts spanning solver islands are not approximated as ground.
            // Retain only verified same-island closed return paths until the
            // inter-island transient bridge is implemented.
            double soil=EarthNetwork.feet(level,e);List<EmbeddedPermanentGrid.Terminal> selected=List.of();double ground=0;
            for(var first:ports){
                var group=ports.stream().filter(p->grid.effectConnected(first,p)).toList();
                double q=grid.effectGrounded(first)?soil:0;
                if((group.size()>1||q>0)&&(group.size()>selected.size()||group.size()==selected.size()&&q>ground)){selected=group;ground=q;}
            }
            if(selected.isEmpty())continue;
            var path=selected.size()>1?ContactPhysics.Path.HAND_HAND:ContactPhysics.Path.HAND_GROUND;
            var spec=new EmbeddedTransientEffects.ContactSpec(id,selected,path,SafetyGear.profile(e),ground,1,false);
            var previous=state.contacts.get(id);if(previous!=null&&!previous.equals(spec))grid.removeContactEffect(id);
            grid.contactEffect(spec);wanted.put(id,spec);
        }
        for(var id:state.contacts.keySet())if(!wanted.containsKey(id))grid.removeContactEffect(id);
        state.contacts.clear();state.contacts.putAll(wanted);state.observed.clear();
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
            int stride=Math.max(1,(segs.size()+15)/16);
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
        var from=link.from();if(!ports.contains(from)||!starting&&!grid.hasArcEffect(link.id()))return null;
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
        if(starting){var peak=grid.effectPeak(from.terminal(),dest);if(peak.isEmpty()||!ArcPhysics.canStrike(peak.getAsDouble(),g))return null;}
        try{grid.arcEffect(new EmbeddedTransientEffects.ArcSpec(link.id(),from.terminal(),dest,g,r));}
        catch(IllegalArgumentException ex){return null;}
        return new Link(link.id(),from,to,end);
    }
    private static void arcs(ServerLevel l,EmbeddedPermanentGrid grid,State state,List<NativeWorldConductors.Port> ports){
        for(var it=state.arcs.entrySet().iterator();it.hasNext();){
            var e=it.next();var next=refresh(l,grid,ports,e.getValue(),false);
            if(next==null){grid.removeArcEffect(e.getKey());it.remove();}else e.setValue(next);
        }
        if(ports.isEmpty()||l.getGameTime()%2!=0)return;
        for(int i=0;i<Math.min(6,ports.size())&&state.arcs.size()<64;i++){
            var from=ports.get(Math.floorMod(state.cursor++,ports.size()));
            if(state.arcs.values().stream().anyMatch(a->a.from().terminal().equals(from.terminal())))continue;
            var candidates=new ArrayList<Target>();
            ports.stream().filter(p->!from.terminal().equals(p.terminal())&&p.point().distanceToSqr(from.point())<=36&&grid.effectConnected(from.terminal(),p.terminal()))
                .sorted(Comparator.comparingDouble(p->p.point().distanceToSqr(from.point()))).limit(24).forEach(p->candidates.add(new Target(p,null,null)));
            var ground=grid.effectPeak(from.terminal(),null);
            if(ground.isPresent()&&Math.abs(ground.getAsDouble())>=250){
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
        arcs(l,grid,s,ports);contacts(l,grid,s);
        grid.monitorEffectTerminals(ports.stream().map(NativeWorldConductors.Port::terminal).distinct().toList());
    }
    static void deliver(ServerLevel l,EmbeddedPermanentGrid grid){
        var s=state(l);var frame=grid.drainEffects();s.last=frame;
        NativeWorldConductors.deliverDeviceEffects(l,grid);
        for(var sample:frame.contacts())if(l.getEntity(sample.entity()) instanceof LivingEntity e&&EntityArcTarget.eligible(e))
            ElectricalContactEngine.contact(l,e,sample.joules(),sample.bodyJ(),sample.hz(),sample.path(),sample.gear());
        for(var sample:frame.arcs()){
            var link=s.arcs.get(sample.id());if(link==null)continue;
            var entity=link.to().entity()==null?null:l.getEntity(link.to().entity());
            if(sample.channelJ()>0&&sample.live())ArcEffects.emit(l,link.from().anchor(),link.from().point(),link.end(),sample.channelJ(),(int)l.getGameTime(),true,entity==null?-1:entity.getId());
            if(sample.returnJ()>0&&entity instanceof LivingEntity e&&EntityArcTarget.eligible(e)){
                var gear=SafetyGear.profile(e);var path=ContactPhysics.Path.HAND_GROUND;
                ElectricalContactEngine.contact(l,e,sample.returnJ(),ExposureProfile.bodyShare(sample.returnJ(),gear,false,path),Double.NaN,path,gear);
            }
            if(!sample.live())s.arcs.remove(sample.id());
        }
    }
}
