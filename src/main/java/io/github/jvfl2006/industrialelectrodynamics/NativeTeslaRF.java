package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;

/** Native RF world adapter: reserve through the authoritative coil, settle
 * exactly once before checkpoint publication, emit only the settled energy. */
final class NativeTeslaRF {
    private record Target(Object key,DischargeTargetResolver.Target view){}
    private record Lease(BlockPos master,TeslaStructure.Layout layout,Vec3 origin,Vec3 end,Target target,RFDischarge.Mode mode){}
    private record Emission(UUID device,Lease lease,double joules){}
    private static final class Channel {
        final RFDischarge rf=new RFDischarge();
        Lease lease;
        Target target;
        double delivered;long deliveryTick=Long.MIN_VALUE;
    }
    private static final class State {
        final Map<UUID,Channel> channels=new HashMap<>();
        final List<Emission> pending=new ArrayList<>();
    }
    private static final Map<ServerLevel,State> worlds=new WeakHashMap<>();
    private NativeTeslaRF(){}
    static void unload(ServerLevel l){worlds.remove(l);}
    static double lastDelivered(ServerLevel l,UUID id){
        var s=worlds.get(l);var c=s==null?null:s.channels.get(id);return c==null||c.deliveryTick!=l.getGameTime()?0:c.delivered;
    }
    private static boolean validLayout(ServerLevel l,EmbeddedPermanentGrid grid,UUID id,BlockPos master,TeslaStructure.Layout layout){
        return validLayout(l,grid.deviceSpec(id).orElse(null),master,layout);
    }
    private static boolean validLayout(ServerLevel l,EmbeddedPermanentGrid.Device d,BlockPos master,TeslaStructure.Layout layout){
        return d!=null&&d.type().equals("tesla")&&d.position()==master.asLong()
            &&PersistentGridFootprint.read(d.state()).verify(l)==PersistentGridFootprint.Status.COMPLETE
            &&NativeLoadedWorld.loaded(l,layout.top())&&TeslaStructure.valid(l,layout)
            &&master.equals(TeslaStructure.owner(l,layout.center()));
    }
    private static double score(ServerLevel l,Vec3 a,Target t){
        return DischargeRanking.score(a.distanceTo(t.view().point()),DischargeTargetResolver.coupling(l,t.view()),DischargeTargetResolver.returnQuality(t.view()));
    }
    private static boolean clear(ServerLevel l,Vec3 a,Target t){
        var v=t.view();var end=v.point();
        return NativeLoadedWorld.loaded(l,BlockPos.containing(end))&&a.distanceTo(end)>=.015&&a.distanceToSqr(end)<=36
            &&DischargeTargetResolver.clear(l,a,end,v.kind()==DischargeTargetResolver.Kind.TERMINAL||v.kind()==DischargeTargetResolver.Kind.METAL?BlockPos.containing(end):null);
    }
    private static Target select(ServerLevel l,EmbeddedPermanentGrid grid,List<NativeWorldConductors.Port> ports,Vec3 a,BlockPos master,TeslaStructure.Layout layout,Channel c,double field,boolean wet){
        double reach=RFDischarge.reach(field,wet);if(reach<.015)return null;
        var candidates=new ArrayList<Target>();
        for(var p:ports){
            var d=grid.deviceSpec(p.terminal().device()).orElse(null);
            if(d==null||d.position()==master.asLong()||a.distanceToSqr(p.point())>reach*reach)continue;
            candidates.add(new Target(p.terminal(),new DischargeTargetResolver.Target(BlockPos.containing(p.point()),p.terminal().index(),p.point(),DischargeTargetResolver.Kind.TERMINAL,ConductiveStructure.Return.UNKNOWN)));
        }
        var top=layout.top();int range=(int)Math.ceil(reach);
        for(var p:BlockPos.betweenClosed(top.offset(-range,-range,-range),top.offset(range,range,range))){
            if(!NativeLoadedWorld.loaded(l,p)||p.equals(master)||p.equals(top)||l.getBlockState(p).getBlock() instanceof TeslaModuleBlock||!ConductiveStructure.isMetal(l,p))continue;
            var end=DischargeTargetResolver.surface(l,p,a);if(end==null||a.distanceToSqr(end)>reach*reach)continue;
            candidates.add(new Target(p.immutable(),new DischargeTargetResolver.Target(p.immutable(),-1,end,DischargeTargetResolver.Kind.METAL,ConductiveStructure.Return.UNKNOWN)));
        }
        int count=0;
        for(var e:l.getEntitiesOfClass(LivingEntity.class,new AABB(a,a).inflate(reach),EntityArcTarget::eligible)){
            if(++count>32)break;
            var end=EntityArcTarget.point(e,a);candidates.add(new Target(e.getUUID(),new DischargeTargetResolver.Target(BlockPos.containing(end),-1,end,DischargeTargetResolver.Kind.ENTITY,ConductiveStructure.Return.UNKNOWN,e.getId())));
        }
        var search=new ConductiveStructure.Search(l);
        Target best=null,previous=null;double bestScore=Double.POSITIVE_INFINITY;
        for(var t:candidates.stream().sorted(Comparator.comparingDouble(t->a.distanceToSqr(t.view().point()))).limit(48).toList()){
            var d=a.distanceTo(t.view().point());boolean same=c.target!=null&&c.target.key().equals(t.key());
            if(!(same?c.rf.canHold(field,d,wet,t.key()):c.rf.canStart(field,d,wet))||!clear(l,a,t))continue;
            if(t.view().kind()==DischargeTargetResolver.Kind.METAL){
                var v=t.view();t=new Target(t.key(),new DischargeTargetResolver.Target(v.block(),-1,v.point(),v.kind(),search.classify(v.block())));
            }
            if(same&&(previous==null||score(l,a,t)<score(l,a,previous)))previous=t;
            double q=score(l,a,t);if(q<bestScore){bestScore=q;best=t;}
        }
        return previous!=null&&(best==null||bestScore>=score(l,a,previous)*.7)?previous:best;
    }
    static void prepare(ServerLevel l,EmbeddedPermanentGrid grid,List<NativeWorldConductors.Port> ports){
        var s=worlds.computeIfAbsent(l,k->new State());s.pending.clear();
        var active=new HashSet<UUID>();
        for(var d:grid.deviceSpecs()){
            if(!d.type().equals("tesla")||grid.suspended(d.id()))continue;
            var n=grid.deviceState(d.id()).getCompound("IEDTesla");
            if(!n.getBoolean("formed")||!n.getBoolean("enabled"))continue;
            var master=BlockPos.of(d.position());
            var layout=new TeslaStructure.Layout(BlockPos.of(n.getLong("center")),n.getInt("radius"),n.getInt("sections"));
            if(!validLayout(l,grid,d.id(),master,layout))continue;
            active.add(d.id());var c=s.channels.computeIfAbsent(d.id(),k->new Channel());c.lease=null;
            var a=Vec3.atCenterOf(layout.top()).add(0,.51,0);boolean wet=l.isRainingAt(layout.top().above());
            var panel=grid.acceptedPanel(d.id());double field=RFDischarge.field(panel.getDouble("stored"));
            var target=select(l,grid,ports,a,master,layout,c,field,wet);c.target=target;
            var mode=target==null?RFDischarge.freeMode(field):RFDischarge.Mode.ARC;
            Vec3 end=target==null?null:target.view().point();
            if(target==null){
                double length=RFDischarge.freeLength(field,mode),angle=l.getGameTime()*.47+layout.top().asLong()%29;
                for(int i=0;i<4&&length>0;i++){
                    double q=angle+i*Math.PI*.5;var candidate=a.add(Math.cos(q)*length,length*.24,Math.sin(q)*length);
                    if(DischargeTargetResolver.clear(l,a,candidate,null)){end=candidate;break;}
                }
            }
            if(end==null)mode=RFDischarge.Mode.CHARGING;
            c.rf.select(mode,target==null?null:target.key());
            double limit=new TeslaDesign(layout.radius(),layout.secondary(),n.getInt("p"),n.getInt("s"),n.getDouble("trim")).config(n.getDouble("power")).inputLimitW();
            double demand=end==null?0:c.rf.demandW(limit,field,a.distanceTo(end),wet,target==null?1:DischargeTargetResolver.coupling(l,target.view())*DischargeTargetResolver.returnQuality(target.view()));
            if(demand>0){grid.armTeslaRF(d.id(),demand);c.lease=new Lease(master,layout,a,end,target,mode);}
            if(l.getGameTime()%4==1)LabNetwork.hum(l,master,a,(float)panel.getDouble("amplitude"));
        }
        s.channels.keySet().retainAll(active);
    }
    static void settle(ServerLevel l,EmbeddedPermanentGrid grid){
        var validated=validate(l,id->grid.deviceSpec(id).orElse(null),grid::suspended);
        if(!validated.isEmpty())accept(l,grid.settleTeslaRF(validated));
    }
    static Map<UUID,Boolean> validate(ServerLevel l,EmbeddedPermanentGrid.WorldSolveFrame frame){
        return validate(l,frame.specs()::get,frame.suspended()::contains);
    }
    private static Map<UUID,Boolean> validate(ServerLevel l,java.util.function.Function<UUID,EmbeddedPermanentGrid.Device> spec,java.util.function.Predicate<UUID> suspended){
        var s=worlds.get(l);if(s==null)return Map.of();
        var validated=new LinkedHashMap<UUID,Boolean>();
        for(var entry:s.channels.entrySet()){
            var id=entry.getKey();var c=entry.getValue();var lease=c.lease;
            if(spec.apply(id)==null||suspended.test(id)||lease==null){c.rf.observe(0,.05);continue;}
            boolean valid=validLayout(l,spec.apply(id),lease.master(),lease.layout())&&(lease.target()==null?DischargeTargetResolver.clear(l,lease.origin(),lease.end(),null):clear(l,lease.origin(),lease.target()));
            if(valid&&lease.target()!=null){
                var target=lease.target();
                if(target.view().kind()==DischargeTargetResolver.Kind.ENTITY)valid=l.getEntity(target.view().entityId()) instanceof LivingEntity e&&e.getUUID().equals(target.key())&&EntityArcTarget.eligible(e);
                else if(target.view().kind()==DischargeTargetResolver.Kind.METAL)valid=ConductiveStructure.isMetal(l,target.view().block());
                else if(target.key() instanceof EmbeddedPermanentGrid.Terminal t)valid=spec.apply(t.device())!=null;
            }
            validated.put(id,valid);
        }
        return Map.copyOf(validated);
    }
    static void accept(ServerLevel l,Map<UUID,Double> result){
        var s=worlds.get(l);if(s==null)return;
        for(var entry:result.entrySet()){
            var id=entry.getKey();var c=s.channels.get(id);var lease=c.lease;double j=entry.getValue();
            c.rf.observe(j,.05);c.lease=null;
            if(j>0)s.pending.add(new Emission(id,lease,j));
        }
    }
    static void deliver(ServerLevel l,EmbeddedPermanentGrid grid){
        var s=worlds.get(l);if(s==null)return;
        for(var e:s.pending){
            var p=e.lease();var channel=s.channels.get(e.device());if(channel!=null){channel.delivered=e.joules();channel.deliveryTick=l.getGameTime();}
            var target=p.target()==null?null:p.target().view();
            if(p.mode()==RFDischarge.Mode.CORONA)ArcEffects.corona(l,p.end(),e.joules(),(int)l.getGameTime());
            else {
                double retained=HighVoltageWorld.absorb(l,target,e.joules());
                ArcEffects.emit(l,p.master(),p.origin(),p.end(),e.joules()-retained,(int)l.getGameTime(),true,target!=null&&target.kind()==DischargeTargetResolver.Kind.ENTITY?target.entityId():-1,true);
            }
        }
        s.pending.clear();
    }
}


