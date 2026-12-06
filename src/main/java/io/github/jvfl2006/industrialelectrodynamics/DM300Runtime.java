package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.physics.DM300Math;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.patryk3211.powergrid.electricity.base.IElectric;
import org.patryk3211.powergrid.electricity.sim.AbstractElectricWire;
import org.patryk3211.powergrid.electricity.sim.ElectricalNetwork;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
import org.patryk3211.powergrid.electricity.wire.*;

/** Server-authoritative portable measurement sessions. Probe branches are ephemeral. */
public final class DM300Runtime {
    private static final int MAX_SESSIONS=128;
    private static final AtomicLong SERIALS=new AtomicLong();
    private static final Map<UUID,Session> sessions=new ConcurrentHashMap<>();
    private record Input(ServerLevel level,ElectricalNetwork network,IElectricNode red,IElectricNode black,
                         AbstractElectricWire clamp,IElectricNode clampNode,UUID clampId,boolean reverse,
                         BlockWireEndpoint redEndpoint,BlockWireEndpoint blackEndpoint){
        boolean sameTarget(Input b){return level==b.level&&red==b.red&&black==b.black&&Objects.equals(clampId,b.clampId)&&reverse==b.reverse;}
        Input withNetwork(ElectricalNetwork n){return new Input(level,n,red,black,clamp,clampNode,clampId,reverse,redEndpoint,blackEndpoint);}
    }
    private record Publication(DM300Math.Reading value,long sample,long serial){}
    private static final class Session {
        final ItemStack stack;final int slot;final DM300Mode mode;volatile Input input;final DM300ProbeLink probe;
        private DM300Math math;private DM300Math.Reading reading;private long updated,sequence,serial;private boolean closed,hasSamples;
        final int createdTick;
        Session(ItemStack stack,int slot,DM300Mode mode,Input input,int tick){
            this.stack=stack;this.slot=slot;this.mode=mode;createdTick=tick;
            probe=mode.probes?DM300ProbeLink.create(input.level,input.redEndpoint,input.blackEndpoint,mode):null;
            this.input=probe==null?input:input.withNetwork(probe.branch.getNetwork());
            reset();
        }
        private void reset(){math=new DM300Math(mode.spectralHarmonics(),mode==DM300Mode.DUTY);reading=null;hasSamples=false;updated=sequence=0;serial=SERIALS.incrementAndGet();}
        synchronized void rebind(Input in){
            var n=probe==null?in.network:probe.branch.getNetwork();in=in.withNetwork(n);
            if(input.network!=n||input.clamp!=in.clamp||input.clampNode!=in.clampNode)reset();
            input=in;
        }
        synchronized void close(){closed=true;if(probe!=null)probe.close();}
        synchronized void sample(ElectricalNetwork n){
            var in=input;if(closed||n!=in.network||mode.activeTest())return;
            if(!n.isConverged()){if(hasSamples)reset();return;}
            if(mode.shunt()&&(probe==null||!probe.branch.ready()))return;
            if(probe!=null&&probe.branch.failed())return;
            if(in.red!=null&&(in.red.getNetwork()!=n||in.black.getNetwork()!=n)){if(hasSamples)reset();return;}
            if(in.clamp!=null&&(in.clampNode==null||in.clampNode.getNetwork()!=n||!in.clamp.isConverged())){if(hasSamples)reset();return;}
            double v=in.red==null?0:in.red.getVoltage()-in.black.getVoltage();
            int direction=in.clamp!=null&&in.clamp.getNode2()==in.clampNode?-1:1;
            double i=mode.shunt()?probe.branch.amps():in.clamp==null?0:in.clamp.current()*direction*(in.reverse?-1:1);
            double dt=n.getDeltaTime();if(!Double.isFinite(v)||!Double.isFinite(i)||!Double.isFinite(dt)||dt<=0||dt>.25){if(hasSamples)reset();return;}
            hasSamples=true;var r=math.add(v,i,dt);
            if(r!=null){reading=r;updated=System.nanoTime();sequence++;}
        }
        synchronized Publication latest(){return new Publication(System.nanoTime()-updated>1_500_000_000L?null:reading,sequence,serial);}
        synchronized long serial(){return serial;}
    }
    private DM300Runtime(){}
    private static void release(UUID id){var old=sessions.remove(id);if(old!=null)old.close();}
    static void invalidate(ServerPlayer p){release(p.getUUID());NativeDM300Runtime.release(p.getUUID());}
    public static void sample(ElectricalNetwork network){for(var s:sessions.values())if(s.input.network==network)s.sample(network);}
    private static ItemStack held(ServerPlayer p){return p.getMainHandItem().getItem() instanceof DM300Item?p.getMainHandItem():p.getOffhandItem();}
    private static int heldSlot(ServerPlayer p){return p.getMainHandItem().getItem() instanceof DM300Item?p.getInventory().selected:40;}
    private static BlockWireEndpoint endpoint(ServerPlayer p,CompoundTag t,String name){
        if(!t.contains(name,10))return null;var tag=t.getCompound(name);var pos=BlockPos.of(tag.getLong("pos"));int id=tag.getInt("terminal");
        var l=p.serverLevel();if(id<0||id>=32||!l.hasChunkAt(pos))return null;
        if(tag.contains("block")&&!tag.getString("block").equals(net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(l.getBlockState(pos).getBlock()).toString()))return null;
        var electric=IElectric.getAt(l,pos);if(electric==null||id>=electric.terminalCount())return null;
        var ep=new BlockWireEndpoint(pos,id);if(!ep.isValid(l)||!DM300LeadGeometry.reachable(p.getEyePosition(),ep.getExactPosition(l)))return null;
        var behaviour=ep.getElectricBehaviour(l);return behaviour!=null&&!behaviour.isPaused()?ep:null;
    }
    private static List<DischargeConductors.Segment> segments(WireEntity w){
        var list=new ArrayList<DischargeConductors.Segment>();
        if(w instanceof HangingWireEntity h&&h.terminalPos1!=null&&h.terminalPos2!=null){
            var points=new ArrayList<Vec3>();points.add(h.terminalPos1);
            if(h instanceof IedHangingCableEntity&&h.getWireEntry()!=null){
                var entry=h.getWireEntry();var curve=new io.github.jvfl2006.industrialelectrodynamics.visual.CableCurve(h.terminalPos1,h.terminalPos2,entry.horizontalCoefficient(),entry.verticalCoefficient(),entry.wireThickness());
                if(!curve.isVertical())curve.runForPoints(32,(x,y,z)->points.add(h.position().add(x,y,z)));
            }else if(h.curveParams!=null&&!h.curveParams.isVertical())h.curveParams.runForPoints(32,(x,y,z)->points.add(h.position().add(x,y,z)));
            points.add(h.terminalPos2);var axis=h.terminalPos2.subtract(h.terminalPos1);
            points.sort(Comparator.comparingDouble(v->v.subtract(h.terminalPos1).dot(axis)));
            for(int j=1;j<points.size();j++)list.add(new DischargeConductors.Segment(points.get(j-1),points.get(j)));
        }else if(w instanceof BlockWireEntity b){for(var s:b.segments){if(s.start!=null)list.add(new DischargeConductors.Segment(s.start,s.start.add(s.vector())));if(list.size()>=256)break;}}
        return list;
    }
    private static boolean reachable(ServerPlayer p,WireEntity w){
        if(!w.isAlive())return false;var eye=p.getEyePosition();
        for(var s:segments(w))if(DM300LeadGeometry.reachable(eye,DischargeConductors.closest(s.a(),s.b(),eye)))return true;
        return false;
    }
    private static WireEntity aimed(ServerPlayer p){
        Vec3 eye=p.getEyePosition(),end=eye.add(p.getLookAngle().scale(DM300LeadGeometry.MAX_REACH));
        var hit=p.pick(DM300LeadGeometry.MAX_REACH,1,false);if(hit.getType()!=HitResult.Type.MISS)end=hit.getLocation();
        var l=p.serverLevel();WireEntity best=null;double score=Double.POSITIVE_INFINITY;
        int checked=0;
        for(var w:l.getEntitiesOfClass(WireEntity.class,new AABB(eye,end).inflate(.35),WireEntity::isAlive)){
            if(++checked>128)break;
            for(var s:segments(w)){int steps=Math.max(1,Math.min(128,(int)Math.ceil(s.a().distanceTo(s.b())/.06)));
                for(int k=0;k<=steps;k++){
                    Vec3 v=s.a().lerp(s.b(),k/(double)steps),point=DischargeConductors.closest(eye,end,v);
                    if(v.distanceToSqr(point)>.12*.12)continue;
                    double d=eye.distanceToSqr(point);if(d<score){score=d;best=w;}
                }
            }
        }return best;
    }
    static boolean selectClamp(ServerPlayer p,ItemStack stack){
        if(p.isSpectator()||!DM300Item.mode(stack).clamp)return false;
        if(NativeAuthorityRuntime.durableOwns(p.level()))return NativeDM300Runtime.selectClamp(p,stack);
        var w=aimed(p);return w!=null&&select(p,stack,w);
    }
    static boolean selectLegacyProbe(ServerPlayer p,ItemStack s,BlockPos pos,Vec3 hit){
        var l=p.serverLevel();
        var electric=IElectric.getAt(l,pos);
        if(electric!=null){
            int index=-1;double best=.65*.65;
            for(int i=0;i<Math.min(32,electric.terminalCount());i++){
                var v=l.getBlockState(pos).getBlock() instanceof IedElectricBlock?NativeEffectGeometry.point(l,pos,i):electric.terminal(l.getBlockState(pos),i)==null?null:IElectric.getTerminalPos(l,pos,i);if(v==null)continue;
                double d=v.distanceToSqr(hit);if(d<best){best=d;index=i;}
            }
            if(index>=0){
                var master=LargeEquipmentAssembly.master(l,pos);
                var ep=new BlockWireEndpoint(master,index);
                if(ep.isValid(l)&&DM300LeadGeometry.reachable(p.getEyePosition(),ep.getExactPosition(l))){
                    var t=DM300Item.edit(s);DM300Item.dimension(p,t);var target=new CompoundTag();
                    target.putLong("pos",master.asLong());target.putInt("terminal",index);target.putString("block",net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(l.getBlockState(master).getBlock()).toString());
                    boolean black=p.isShiftKeyDown();t.put(black?"black":"red",target);p.getInventory().setChanged();
                    DM300Runtime.invalidate(p);
                    p.displayClientMessage(Component.translatable(black?"ied.dm300.black":"ied.dm300.red"),true);
                    return true;
                }
            }
        }
        return false;
    }
    static Vec3 legacyLeadPoint(net.minecraft.world.level.Level l,BlockPos pos,int id){
        var e=IElectric.getAt(l,pos);if(e==null||id>=e.terminalCount())return null;
        return IElectric.getTerminalPos(l,pos,id);
    }
    private static boolean select(ServerPlayer p,ItemStack stack,WireEntity w){
        if(!reachable(p,w))return false;var t=DM300Item.edit(stack);DM300Item.dimension(p,t);
        t.putUUID("wire",w.getUUID());t.putLong("jawUntil",p.level().getGameTime()+10);p.getInventory().setChanged();invalidate(p);
        p.displayClientMessage(Component.translatable("ied.dm300.clamp"),true);return true;
    }
    @SubscribeEvent public static void entityClick(PlayerInteractEvent.EntityInteract event){
        if(event.getEntity() instanceof ServerPlayer nativePlayer&&NativeAuthorityRuntime.durableOwns(nativePlayer.level())){
            if(event.getItemStack().getItem() instanceof DM300Item&&event.getTarget() instanceof NativeHangingCableEntity cable&&NativeDM300Runtime.selectClamp(nativePlayer,event.getItemStack(),cable)){event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);event.setCanceled(true);}return;
        }
        if(!(event.getEntity() instanceof ServerPlayer p)||!(event.getItemStack().getItem() instanceof DM300Item)||!(event.getTarget() instanceof WireEntity w)||p.isSpectator()||!DM300Item.mode(event.getItemStack()).clamp)return;
        if(aimed(p)==w&&select(p,event.getItemStack(),w)){event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);event.setCanceled(true);}
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){release(e.getEntity().getUUID());NativeDM300Runtime.release(e.getEntity().getUUID());}
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e){release(e.getEntity().getUUID());NativeDM300Runtime.release(e.getEntity().getUUID());}
    @SubscribeEvent public static void unload(net.minecraftforge.event.level.LevelEvent.Unload e){if(e.getLevel() instanceof ServerLevel l)for(var entry:sessions.entrySet())if(entry.getValue().input.level==l)release(entry.getKey());}
    private static boolean prune(ServerPlayer p,ItemStack stack,CompoundTag t){
        boolean changed=false;
        if(!p.level().dimension().location().toString().equals(t.getString("dimension"))){
            if(t.contains("red")||t.contains("black")||t.contains("wire"))changed=true;
            DM300Item.dimension(p,t);
        }
        for(String name:new String[]{"red","black"})if(t.contains(name,10)&&endpoint(p,t,name)==null){t.remove(name);changed=true;}
        if(t.hasUUID("wire")&&(!(p.serverLevel().getEntity(t.getUUID("wire")) instanceof WireEntity w)||!reachable(p,w))){t.remove("wire");changed=true;}
        if(changed){p.getInventory().setChanged();invalidate(p);}
        return changed;
    }
    private static Input input(ServerPlayer p,CompoundTag t,DM300Mode mode){
        ElectricalNetwork n=null;IElectricNode a=null,b=null,clampNode=null;AbstractElectricWire wire=null;BlockWireEndpoint red=null,black=null;UUID clampId=null;
        if(mode.probes){
            red=endpoint(p,t,"red");black=endpoint(p,t,"black");
            if(red==null||black==null)return null;a=red.getNode(p.level());b=black.getNode(p.level());
            if(a==null||b==null)return null;
            if(a.getNetwork()==b.getNetwork())n=a.getNetwork();
        }
        if(mode.clamp){
            if(!t.hasUUID("wire")||!(p.serverLevel().getEntity(t.getUUID("wire")) instanceof WireEntity w)||!reachable(p,w))return null;
            wire=w.getWire();clampId=w.getUUID();if(wire==null)return null;
            if(!(w.getEndpoint1() instanceof BlockWireEndpoint ep)||!ep.isValid(p.level()))return null;
            clampNode=ep.getNode(p.level());if(clampNode==null||clampNode.getNetwork()==null)return null;
            if(n!=null&&n!=clampNode.getNetwork())return null;n=clampNode.getNetwork();
        }
        return n==null&&!mode.probes?null:new Input(p.serverLevel(),n,a,b,wire,clampNode,clampId,t.getBoolean("reverse"),red,black);
    }
    private static void detachOld(Session s,ServerPlayer p){
        if(s==null)return;var t=DM300Item.edit(s.stack);
        if(t.contains("red")||t.contains("black")||t.contains("wire")){
            t.remove("red");t.remove("black");t.remove("wire");p.getInventory().setChanged();
        }
    }
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p))return;
        if(NativeAuthorityRuntime.durableOwns(p.level())){release(p.getUUID());NativeDM300Runtime.tick(p);return;}
        if(NativeAuthorityRuntime.suppressed(p.level())){release(p.getUUID());NativeDM300Runtime.release(p.getUUID());RuntimeTelemetry.clearMeter(p);return;}
        NativeDM300Runtime.release(p.getUUID());
        var stack=held(p);int slot=heldSlot(p);var id=p.getUUID();var old=sessions.get(id);
        if(!(stack.getItem() instanceof DM300Item)||p.isSpectator()||!p.isAlive()){
            RuntimeTelemetry.clearMeter(p);detachOld(old,p);release(id);return;
        }
        if(old!=null&&(old.stack!=stack||old.slot!=slot)){detachOld(old,p);release(id);}
        var t=DM300Item.edit(stack);
        if(!t.hasUUID("instrument")){t.putUUID("instrument",UUID.randomUUID());p.getInventory().setChanged();}
        boolean disconnected=prune(p,stack,t);var mode=DM300Item.mode(stack);int interval=20/DM300Item.rate(t);
        boolean send=disconnected||p.tickCount%interval==0;
        if(mode==DM300Mode.OFF||!mode.supported()){
            release(id);if(send)publish(p,slot,t,status(mode,mode==DM300Mode.OFF?"OFF":"NOT IMPLEMENTED"));return;
        }
        var in=input(p,t,mode);
        if(in==null){release(id);if(send)publish(p,slot,t,status(mode,disconnected?"DISCONNECTED":"CONNECT / RANGE"));return;}
        var s=sessions.get(id);
        boolean badProbe=s!=null&&mode.probes&&in.red!=in.black&&(s.probe==null?p.tickCount-s.createdTick>=20:!s.probe.valid(p.serverLevel(),in.redEndpoint,in.blackEndpoint));
        if(s==null||s.stack!=stack||s.slot!=slot||s.mode!=mode||!s.input.sameTarget(in)||badProbe){
            if(s==null&&sessions.size()>=MAX_SESSIONS){if(send)publish(p,slot,t,status(mode,"BUSY"));return;}
            release(id);s=new Session(stack,slot,mode,in,p.tickCount);sessions.put(id,s);
        }else s.rebind(in);
        if(!send)return;
        if(mode.probes&&s.probe==null&&(mode.activeTest()||mode.shunt()||in.red!=in.black)){
            publish(p,slot,t,status(mode,"PROBE CONNECTION"));return;
        }
        if(s.probe!=null&&s.probe.branch.failed()){publish(p,slot,t,status(mode,s.probe.branch.fault()));return;}
        if(mode.activeTest()){
            var test=s.probe.branch.result();var out=DM300Readout.active(mode,test.status(),test.value(),test.volts(),test.amps(),test.hz());
            out.putLong("session",s.serial());out.putLong("sample",test.timestamp());publish(p,slot,t,out);return;
        }
        var publication=s.latest();var r=publication.value();var out=status(mode,r==null?"SAMPLING":"LIVE");
        out.putLong("session",publication.serial());out.putLong("sample",publication.sample());
        if(r!=null){
            DM300Readout.passive(out,mode,r,DM300Item.ratio(t,"tp"),DM300Item.ratio(t,"tc"));
        }
        publish(p,slot,t,out);
    }
    private static void publish(ServerPlayer p,int slot,CompoundTag cfg,CompoundTag out){
        if(cfg.hasUUID("instrument"))out.putUUID("instrument",cfg.getUUID("instrument"));
        out.putDouble("tc",DM300Item.ratio(cfg,"tc"));out.putDouble("tp",DM300Item.ratio(cfg,"tp"));
        DM300Network.snapshot(p,slot,out);
        RuntimeTelemetry.meter(p,slot,out);
    }
    private static CompoundTag status(DM300Mode m,String s){var t=new CompoundTag();t.putString("mode",m.name());t.putString("status",s);return t;}
}
