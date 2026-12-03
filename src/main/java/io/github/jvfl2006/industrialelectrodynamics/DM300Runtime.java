package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.physics.DM300Math;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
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
import org.patryk3211.powergrid.electricity.sim.AbstractElectricWire;
import org.patryk3211.powergrid.electricity.sim.ElectricalNetwork;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
import org.patryk3211.powergrid.electricity.wire.*;

/** Server-authoritative portable measurement sessions. Probe branches are ephemeral. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class DM300Runtime {
    private static final int MAX_SESSIONS=128;
    private static final Map<UUID,Session> sessions=new ConcurrentHashMap<>();
    private record Input(ServerLevel level,ElectricalNetwork network,IElectricNode red,IElectricNode black,AbstractElectricWire clamp,UUID clampId,boolean reverse,BlockWireEndpoint redEndpoint,BlockWireEndpoint blackEndpoint){
        boolean sameTarget(Input b){return level==b.level&&network==b.network&&red==b.red&&black==b.black&&Objects.equals(clampId,b.clampId)&&reverse==b.reverse;}
    }
    private static final class Session {
        final ItemStack stack;final int slot;final DM300Mode mode;volatile Input input;final DM300Math math;final DM300ProbeLink probe;
        private DM300Math.Reading reading;private long updated;private long sent;
        Session(ItemStack stack,int slot,DM300Mode mode,Input input){this.stack=stack;this.slot=slot;this.mode=mode;this.input=input;this.math=new DM300Math(mode.spectralHarmonics(),mode==DM300Mode.DUTY);this.probe=mode.probes?DM300ProbeLink.create(input.level,input.redEndpoint,input.blackEndpoint,mode):null;}
        void close(){if(probe!=null)probe.close();}
        synchronized void sample(ElectricalNetwork n){
            var in=input;if(n!=in.network||!n.isConverged()||mode.activeTest())return;
            if(mode.shunt()&&(probe==null||!probe.branch.ready()))return;
            if(input.red!=null&&(input.red.getNetwork()!=n||input.black.getNetwork()!=n))return;
            if(input.clamp!=null&&!input.clamp.isConverged())return;
            double v=input.red==null?0:input.red.getVoltage()-input.black.getVoltage();
            double i=mode.shunt()?probe.branch.amps():input.clamp==null?0:input.clamp.current()*(input.reverse?-1:1);
            var r=math.add(v,i,n.getDeltaTime());
            if(r!=null){reading=r;updated=System.nanoTime();}
        }
        synchronized DM300Math.Reading latest(){return System.nanoTime()-updated>1_500_000_000L?null:reading;}
    }
    private DM300Runtime(){}
    private static void release(UUID id){var old=sessions.remove(id);if(old!=null)old.close();}
    static void invalidate(ServerPlayer p){release(p.getUUID());}
    public static void sample(ElectricalNetwork network){for(var s:sessions.values())if(s.input.network==network)s.sample(network);}
    private static ItemStack held(ServerPlayer p){return p.getMainHandItem().getItem() instanceof DM300Item?p.getMainHandItem():p.getOffhandItem();}
    private static int heldSlot(ServerPlayer p){return p.getMainHandItem().getItem() instanceof DM300Item?p.getInventory().selected:40;}
    private static BlockWireEndpoint endpoint(ServerPlayer p,CompoundTag t,String name){
        if(!t.contains(name,10))return null;var tag=t.getCompound(name);var pos=BlockPos.of(tag.getLong("pos"));int id=tag.getInt("terminal");
        var l=p.serverLevel();if(id<0||id>=32||!l.hasChunkAt(pos))return null;
        var electric=org.patryk3211.powergrid.electricity.base.IElectric.getAt(l,pos);if(electric==null||id>=electric.terminalCount())return null;
        var ep=new BlockWireEndpoint(pos,id);return ep.isValid(l)&&ep.getExactPosition(l).distanceToSqr(p.getEyePosition())<=64?ep:null;
    }
    private static List<DischargeConductors.Segment> segments(WireEntity w){
        // Insulation deliberately does not prevent magnetic measurements.
        var list=new ArrayList<DischargeConductors.Segment>();
        if(w instanceof HangingWireEntity h&&h.terminalPos1!=null&&h.terminalPos2!=null){
            var points=new ArrayList<Vec3>();points.add(h.terminalPos1);
            if(h.curveParams!=null&&!h.curveParams.isVertical())h.curveParams.runForPoints(32,(x,y,z)->points.add(h.position().add(x,y,z)));
            points.add(h.terminalPos2);var axis=h.terminalPos2.subtract(h.terminalPos1);
            points.sort(Comparator.comparingDouble(v->v.subtract(h.terminalPos1).dot(axis)));
            for(int j=1;j<points.size();j++)list.add(new DischargeConductors.Segment(points.get(j-1),points.get(j)));
        }else if(w instanceof BlockWireEntity b){for(var s:b.segments){if(s.start!=null)list.add(new DischargeConductors.Segment(s.start,s.start.add(s.vector())));if(list.size()>=256)break;}}
        return list;
    }
    private static boolean reachable(ServerPlayer p,WireEntity w){
        if(!w.isAlive())return false;var eye=p.getEyePosition();
        for(var s:segments(w))if(DischargeConductors.closest(s.a(),s.b(),eye).distanceToSqr(eye)<=64)return true;
        return false;
    }
    private static WireEntity aimed(ServerPlayer p){
        Vec3 eye=p.getEyePosition(),end=eye.add(p.getLookAngle().scale(8));
        var hit=p.pick(8,1,false);if(hit.getType()!=HitResult.Type.MISS)end=hit.getLocation();
        var l=p.serverLevel();WireEntity best=null;double score=Double.POSITIVE_INFINITY;
        for(var w:l.getEntitiesOfClass(WireEntity.class,new AABB(eye,end).inflate(.35),WireEntity::isAlive)){
            for(var s:segments(w)){for(int k=0;k<=8;k++){
                Vec3 v=s.a().lerp(s.b(),k/8d),point=DischargeConductors.closest(eye,end,v);
                if(v.distanceToSqr(point)>.12*.12)continue;
                double d=eye.distanceToSqr(point);if(d<score){score=d;best=w;}
            }}
        }return best;
    }
    static boolean selectClamp(ServerPlayer p,ItemStack stack){
        if(p.isSpectator())return false;
        var w=aimed(p);if(w==null)return false;return select(p,stack,w);
    }
    private static boolean select(ServerPlayer p,ItemStack stack,WireEntity w){
        if(!reachable(p,w))return false;var t=DM300Item.edit(stack);DM300Item.dimension(p,t);
        t.putUUID("wire",w.getUUID());t.putLong("jawUntil",p.level().getGameTime()+10);p.getInventory().setChanged();invalidate(p);
        p.displayClientMessage(Component.translatable("ied.dm300.clamp"),true);return true;
    }
    @SubscribeEvent public static void entityClick(PlayerInteractEvent.EntityInteract event){
        if(!(event.getEntity() instanceof ServerPlayer p)||!(event.getItemStack().getItem() instanceof DM300Item)||!(event.getTarget() instanceof WireEntity w)||p.isSpectator()||!DM300Item.mode(event.getItemStack()).clamp)return;
        if(aimed(p)==w&&select(p,event.getItemStack(),w)){event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);event.setCanceled(true);}
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){release(e.getEntity().getUUID());}
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e){release(e.getEntity().getUUID());}
    @SubscribeEvent public static void unload(net.minecraftforge.event.level.LevelEvent.Unload e){if(e.getLevel() instanceof ServerLevel l)for(var entry:sessions.entrySet())if(entry.getValue().input.level==l)release(entry.getKey());}
    private static Input input(ServerPlayer p,CompoundTag t,DM300Mode mode){
        if(!p.level().dimension().location().toString().equals(t.getString("dimension")))return null;
        ElectricalNetwork n=null;IElectricNode a=null,b=null;AbstractElectricWire wire=null;BlockWireEndpoint red=null,black=null;UUID clampId=null;
        if(mode.probes){
            red=endpoint(p,t,"red");black=endpoint(p,t,"black");
            if(red==null||black==null)return null;a=red.getNode(p.level());b=black.getNode(p.level());
            if(a==null||b==null||a.getNetwork()==null||a.getNetwork()!=b.getNetwork())return null;n=a.getNetwork();
        }
        if(mode.clamp){
            if(!t.hasUUID("wire")||!(p.serverLevel().getEntity(t.getUUID("wire")) instanceof WireEntity w)||!reachable(p,w))return null;
            wire=w.getWire();clampId=w.getUUID();if(wire==null)return null;
            if(!(w.getEndpoint1() instanceof BlockWireEndpoint ep)||!ep.isValid(p.level()))return null;
            var node=ep.getNode(p.level());if(node==null||node.getNetwork()==null)return null;
            if(n!=null&&n!=node.getNetwork())return null;n=node.getNetwork();
        }
        return n==null?null:new Input(p.serverLevel(),n,a,b,wire,clampId,t.getBoolean("reverse"),red,black);
    }
    @SubscribeEvent public static void tick(TickEvent.PlayerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.player instanceof ServerPlayer p))return;
        var stack=held(p);int slot=heldSlot(p);var id=p.getUUID();
        if(!(stack.getItem() instanceof DM300Item)||p.isSpectator()||!p.isAlive()){release(id);return;}
        var t=DM300Item.data(stack);var mode=DM300Item.mode(stack);int interval=20/DM300Item.rate(t);
        boolean send=p.tickCount%interval==0;
        if(mode==DM300Mode.OFF||!mode.supported()){
            release(id);if(send)DM300Network.snapshot(p,slot,status(mode,mode==DM300Mode.OFF?"OFF":"NOT IMPLEMENTED"));return;
        }
        var in=input(p,t,mode);
        if(in==null){release(id);if(send)DM300Network.snapshot(p,slot,status(mode,"CONNECT / RANGE"));return;}
        var s=sessions.get(id);
        if(s==null||s.stack!=stack||s.slot!=slot||s.mode!=mode||!s.input.sameTarget(in)){
            if(s==null&&sessions.size()>=MAX_SESSIONS){if(send)DM300Network.snapshot(p,slot,status(mode,"BUSY"));return;}
            release(id);s=new Session(stack,slot,mode,in);sessions.put(id,s);
        }else s.input=in;
        if(!send)return;
        if(mode.probes&&s.probe==null&&(mode.activeTest()||mode.shunt()||in.red!=in.black)){
            DM300Network.snapshot(p,slot,status(mode,"PROBE CONNECTION"));return;
        }
        if(s.probe!=null&&s.probe.branch.failed()){DM300Network.snapshot(p,slot,status(mode,s.probe.branch.fault()));return;}
        if(mode.activeTest()){
            var test=s.probe.branch.result();var out=status(mode,test.status());
            if(test.status().equals("TEST OK")&&Double.isFinite(test.value())){out.putBoolean("valid",true);out.putDouble("value",test.value());out.putDouble("raw",test.value());}
            out.putDouble("testV",test.volts());out.putDouble("testI",test.amps());out.putDouble("testHz",test.hz());
            DM300Network.snapshot(p,slot,out);return;
        }
        var r=s.latest();var out=status(mode,r==null?"SAMPLING":"LIVE");
        if(r!=null){
            double value=mode.value(r),vr=DM300Item.ratio(t,"tp"),ir=DM300Item.ratio(t,"tc");
            double scale=switch(mode){case DCV,ACV,AC_DC_V,PEAK_V->vr;case DCA,ACA,AC_DC_I,PEAK_I->ir;case WATTS,VA,VAR,ENERGY->vr*ir;case IMPEDANCE->vr/ir;default->1;};
            boolean overload=mode.probes&&(r.peakV()>Math.sqrt(2)*1500||r.vac()>1500||Math.abs(r.vdc())>2000)||mode.clamp&&(r.peakI()>Math.sqrt(2)*2000||r.irms()>2000)||Math.abs(value)>mode.limit;
            if(mode.shunt()&&r.irms()>20)out.putString("status","FUSE");
            else if(overload)out.putString("status","OL");
            else if(!Double.isFinite(value))out.putString("status","NO SIGNAL / BANDWIDTH");
            else {out.putDouble("value",value*scale);out.putDouble("raw",value);out.putBoolean("valid",true);}
            out.putDouble("dt",r.dt());out.putInt("samples",r.samples());out.putDouble("v",r.vrms());out.putDouble("i",r.irms());
            out.putDouble("p",r.watts());out.putDouble("s",r.va());out.putInt("harmonics",r.spectral().harmonics());
        }
        DM300Network.snapshot(p,slot,out);
    }
    private static CompoundTag status(DM300Mode m,String s){var t=new CompoundTag();t.putString("mode",m.name());t.putString("status",s);return t;}
}
