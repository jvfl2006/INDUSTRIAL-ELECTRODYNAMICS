package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import java.nio.charset.StandardCharsets;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.patryk3211.powergrid.electricity.WorldNetworks;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.IWireEndpoint;
import org.patryk3211.powergrid.electricity.sim.special.TransmissionLinePart;
import org.slf4j.LoggerFactory;

/** Transitional, explicitly requested, isolated copy of real block/cable topology.
 * No writeback, no physical effects and no replacement of native circuit ownership.
 * A session runs at most 200 actual server ticks per explicit command.
 */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class EmbeddedWorldBridge {
    private static final Map<ServerLevel,Session> SESSIONS=new IdentityHashMap<>();
    private static final class Session {
        final EmbeddedWorldSnapshot.Capture capture;
        final long capturedAt;
        int remaining,substeps;
        long lastTick=Long.MIN_VALUE;
        String error="";
        Session(EmbeddedWorldSnapshot.Capture capture,long time){this.capture=capture;capturedAt=time;}
    }
    private EmbeddedWorldBridge(){}
    private static void check(ServerLevel level){
        if(!level.getServer().isSameThread())throw new IllegalStateException("wrong server thread");
    }
    private static Session session(ServerLevel level){
        check(level);var s=SESSIONS.get(level);
        if(s==null)throw new IllegalStateException("capture a connected IED circuit first");
        return s;
    }
    private static EmbeddedWorldSnapshot.Endpoint endpoint(IWireEndpoint e){
        return LegacyCableInstallationCapture.endpoint(e);
    }
    static WorldTopologySavedData.Endpoint topologyEndpoint(IWireEndpoint e){
        return e instanceof BlockWireEndpoint b&&b.getTerminal()>=0
            ?new WorldTopologySavedData.Endpoint(b.getPos().asLong(),b.getTerminal()):null;
    }
    static UUID partId(TransmissionLinePart p){
        UUID id=null;
        if(p.persistentOwnerId instanceof WorldNetworks.SimpleId simple)id=simple.id();
        else if(p.persistentOwnerId instanceof WorldNetworks.ComplexId complex)
            id=UUID.nameUUIDFromBytes(("IED:PG:complex:"+complex.id()+":"+complex.sub()).getBytes(StandardCharsets.UTF_8));
        return id;
    }
    static PhysicalCableSnapshot physicalSnapshot(TransmissionLinePart p,UUID id){
        io.github.jvfl2006.industrialelectrodynamics.physics.RemoteCableThermal.State thermal=null;
        if(p.owner!=null){
            if(IndustrialCableRuntime.captureProfile(p.owner)!=null&&p.owner instanceof CableThermalView v)thermal=v.ied$captureThermal();
        }else if(p instanceof PersistentCablePart v)thermal=v.ied$apiThermal();
        if(thermal==null||!Double.isFinite(p.getResistance())||p.getResistance()<=0)return null;
        var visual=p instanceof io.github.jvfl2006.industrialelectrodynamics.visual.CableVisualPart v?v.ied$visualSnapshot():null;
        if(visual!=null&&!id.equals(visual.id()))visual=null;
        return new PhysicalCableSnapshot(id,p.getResistance(),thermal,visual);
    }
    private static EmbeddedWorldSnapshot.Part part(TransmissionLinePart p){
        UUID id=partId(p);
        boolean supported=false;
        io.github.jvfl2006.industrialelectrodynamics.physics.RemoteCableThermal.State thermal=null;
        if(p.owner!=null){
            supported=IndustrialCableRuntime.captureProfile(p.owner)!=null
                && !p.owner.getPersistentData().getBoolean(IndustrialCableRuntime.CONDUCTOR_FAILED);
            if(supported&&p.owner instanceof CableThermalView view)thermal=view.ied$captureThermal();
        }else if(p instanceof PersistentCablePart view){
            thermal=view.ied$apiThermal();supported=thermal!=null&&!thermal.conductorFailed();
        }
        double r=p.getResistance();
        var visual=p instanceof io.github.jvfl2006.industrialelectrodynamics.visual.CableVisualPart v?v.ied$visualSnapshot():null;
        if(visual!=null&&!Objects.equals(id,visual.id()))visual=null;
        var part=new EmbeddedWorldSnapshot.Part(id,endpoint(p.getEndpoint1()),endpoint(p.getEndpoint2()),r,
            supported&&thermal!=null&&!thermal.conductorFailed()&&Double.isFinite(r)&&r>0,thermal,visual);
        var saved=p.owner!=null?LegacyCableInstallationCapture.capture(p):p instanceof PersistentCablePart view?view.ied$installation():null;
        return EmbeddedWorldSnapshot.withInstallation(part,saved);
    }
    static List<EmbeddedWorldSnapshot.Part> savedParts(ServerLevel level){
        check(level);
        var view=PersistentGridRuntime.apiGraph(level);
        if(!(view instanceof EmbeddedWorldGraphView source))throw new IllegalStateException("native saved graph unavailable");
        var parts=new ArrayList<EmbeddedWorldSnapshot.Part>();
        for(var p:source.ied$worldBridgeParts())parts.add(part(p));
        var ids=new HashSet<UUID>();for(var p:parts)ids.add(p.id());
        for(var entity:IndustrialCableRuntime.residentLegacyCables(level)){
            if(entity.isRemoved()||ids.contains(entity.getUUID()))continue;
            var stub=LegacyCableInstallationCapture.stub(entity);
            if(stub==null||stub.installation()==null)throw new IllegalStateException("unrepresented resident legacy cable "+entity.getUUID());
            parts.add(stub);ids.add(stub.id());
        }
        // Stable ordering for the diagnostic, independent of hash iteration of PG parts.
        parts.sort(Comparator.comparing(p->p.id()==null?"":p.id().toString()));
        return List.copyOf(parts);
    }
    static EmbeddedTopologyAudit.Result preflight(ServerLevel level){
        check(level);
        return EmbeddedTopologyAudit.inspect(PersistentGridRuntime.embeddedWorldEntries(level),savedParts(level));
    }
    static String prepareCheckpoint(ServerLevel level){
        check(level);
        // Explicit migration rehearsal. Preserve the live graph and any prior
        // checkpoint if construction or restoration fails.
        try(var next=EmbeddedWorldSnapshot.buildAll(PersistentGridRuntime.migrationEntries(level),savedParts(level))){
            var saved=next.grid().save();
            try(var restored=EmbeddedGridSavedData.load(saved)){
                if(restored.quarantined())throw new IllegalStateException(restored.error());
                if(!saved.equals(restored.save(new net.minecraft.nbt.CompoundTag())))
                    throw new IllegalStateException("native checkpoint round-trip changed state");
            }
            EmbeddedMigrationCheckpoint.open(level).replace(saved);
            var g=next.grid().status();
            return "IED migration checkpoint prepared | devices="+g.devices()+" cables="+g.cables()
                +" islands="+g.islands()+" | native hanging installation metadata="+next.parts().values().stream().filter(p->p.installation()!=null).count()+"/"+g.cables()+" | not activated; legacy owns live circuits";
        }
    }
    static String capture(ServerLevel level,BlockPos seed){
        check(level);
        if(NativeAuthorityRuntime.suppressed(level))throw new IllegalStateException("exclusive authority active");
        var next=EmbeddedWorldSnapshot.build(seed.asLong(),PersistentGridRuntime.embeddedWorldEntries(level),savedParts(level));
        var previous=SESSIONS.put(level,new Session(next,level.getGameTime()));
        if(previous!=null)previous.capture.close();
        return status(level);
    }
    static String run(ServerLevel level,int ticks,int substeps){
        if(NativeAuthorityRuntime.suppressed(level))throw new IllegalStateException("exclusive authority active");
        var s=session(level);
        if(ticks<1||ticks>200||substeps<1||substeps>256)throw new IllegalArgumentException("bounded run: 1-200 ticks, 1-256 substeps");
        if(!s.error.isEmpty()||s.capture.grid().status().faulted())throw new IllegalStateException("capture again after failure");
        if(s.remaining>0)throw new IllegalStateException("run already active");
        s.remaining=ticks;s.substeps=substeps;return status(level);
    }
    static String status(ServerLevel level){
        var s=session(level);var g=s.capture.grid().status();
        return "IED isolated WORLD COPY | captured tick "+s.capturedAt+" | devices="+g.devices()+" cables="+g.cables()
            +" islands="+g.islands()+" resident views="+g.residentViews()+" solved ticks="+g.solvedTicks()
            +" remaining="+s.remaining+" | "+(s.error.isEmpty()?"no writeback; frozen topology/checkpoint inputs":s.error);
    }
    static String observeDevice(ServerLevel level,BlockPos pos){
        var s=session(level);var id=s.capture.positions().get(pos.asLong());
        if(id==null)throw new IllegalArgumentException("position not in captured component");
        var observation=s.capture.grid().observeDevice(id);
        return "IED isolated model | "+observation.kind()+" | "+observation.residency()+" | "+observation.origin()
            +" | numbers="+observation.numbers()+" | flags="+observation.flags()+" | text="+observation.text();
    }
    static String configureSource(ServerLevel level,BlockPos pos,double dc,double rms,double hz,double phase,double ohms,double trip,boolean enabled){
        var s=session(level);var id=s.capture.positions().get(pos.asLong());
        if(id==null)throw new IllegalArgumentException("position not in captured component");
        s.capture.grid().configureSource(id,new io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings(enabled,dc,rms,hz,phase,ohms,trip));
        return "IED isolated source settings applied; live world unchanged";
    }
    static String commandTesla(ServerLevel level,BlockPos pos,boolean enable){
        var s=session(level);var id=s.capture.positions().get(pos.asLong());
        if(id==null)throw new IllegalArgumentException("position not in captured component");
        s.capture.grid().commandTesla(id,enable);
        return "IED isolated Tesla command applied; no world discharge target";
    }
    static String commandSwitch(ServerLevel level,BlockPos pos,boolean close,boolean reset,double amps){
        var s=session(level);var id=s.capture.positions().get(pos.asLong());
        if(id==null)throw new IllegalArgumentException("position not in captured component");
        s.capture.grid().commandSwitch(id,close,reset,amps);
        return "IED isolated switch command applied; live world unchanged";
    }
    static String configureResistor(ServerLevel level,BlockPos pos,double ohms){
        var s=session(level);var id=s.capture.positions().get(pos.asLong());
        if(id==null)throw new IllegalArgumentException("position not in captured component");
        s.capture.grid().configureResistor(id,ohms);
        return "IED isolated resistor settings applied; live world unchanged";
    }
    static String voltage(ServerLevel level,BlockPos p,int a,int b){
        var s=session(level);var id=s.capture.positions().get(p.asLong());
        if(id==null)throw new IllegalArgumentException("position not in captured component");
        var value=s.capture.grid().voltage(new EmbeddedPermanentGrid.Terminal(id,a),new EmbeddedPermanentGrid.Terminal(id,b));
        return value.isPresent()?String.format(Locale.ROOT,"IED isolated copy %s terminals %d-%d: %+.9f V instantaneous",p,a,b,value.getAsDouble())
            :"IED isolated copy: no converged sample";
    }
    static String cables(ServerLevel level,BlockPos pos){
        var s=session(level);long p=pos.asLong();
        if(!s.capture.positions().containsKey(p))throw new IllegalArgumentException("position not in captured component");
        var out=new ArrayList<String>();
        var matches=s.capture.parts().values().stream().filter(c->c.a().pos()==p||c.b().pos()==p).sorted(Comparator.comparing(c->c.id().toString())).toList();
        for(var c:matches.stream().limit(12).toList()){
            var sample=s.capture.grid().cableCurrent(c.id());
            var heat=s.capture.grid().cableThermal(c.id());
            var last=s.capture.grid().lastThermalSample(c.id());
            out.add(c.id()+" | initial R="+c.resistance()+" ohm | "+(sample.isPresent()?String.format(Locale.ROOT,"%+.6f A",sample.getAsDouble()):last.map(v->String.format(Locale.ROOT,"last solved tick %d: %+.6f A at R=%.8f ohm",v.tick(),v.amps(),v.resistance())).orElse("no converged sample"))
                +heat.map(h->String.format(Locale.ROOT," | %.2f C | model R=%.8f ohm | insulation failed=%s | conductor failed=%s",h.temperature(),h.resistance(),h.insulationFailed(),h.conductorFailed())).orElse(" | no thermal state"));
        }
        return "IED isolated cables ("+matches.size()+", showing "+out.size()+")\n"+String.join("\n",out);
    }
    static String current(ServerLevel level,UUID id){
        var s=session(level);var value=s.capture.grid().cableCurrent(id);
        return value.isPresent()?String.format(Locale.ROOT,"IED isolated cable %s: %+.9f A instantaneous",id,value.getAsDouble()):"IED isolated copy: no converged cable sample";
    }
    private static EmbeddedPermanentGrid.Terminal instrumentTerminal(Session s,BlockPos pos,int index){
        var device=s.capture.positions().get(pos.asLong());
        if(device==null)throw new IllegalArgumentException("position not captured");
        return new EmbeddedPermanentGrid.Terminal(device,index);
    }
    static String connectDM300(ServerLevel level,UUID id,String modeName,BlockPos red,int redIndex,BlockPos black,int blackIndex,UUID clamp){
        var s=session(level);var mode=DM300Mode.valueOf(modeName.toUpperCase(Locale.ROOT));
        s.capture.grid().connectInstrument(id,new EmbeddedDM300Session.Spec(mode,red==null?null:instrumentTerminal(s,red,redIndex),black==null?null:instrumentTerminal(s,black,blackIndex),clamp,false,1,1));
        return "IED isolated DM300 "+mode+" connected; live world unchanged";
    }
    static String readDM300(ServerLevel level,UUID id){
        return session(level).capture.grid().readInstrument(id).map(v->"IED isolated DM300 | "+v).orElse("IED isolated DM300 disconnected");
    }
    static String stopDM300(ServerLevel level,UUID id){
        session(level).capture.grid().disconnectInstrument(id);return "IED isolated DM300 disconnected";
    }
    static String monitor(ServerLevel level,UUID id){
        var s=session(level);s.capture.grid().monitorCable(id);
        return "IED isolated meter enabled for "+id+"; requires a completed one-second solved window.";
    }
    static String meter(ServerLevel level,UUID id){
        var s=session(level);var reading=s.capture.grid().meterReading(id);
        if(reading.isEmpty())return "IED isolated meter: no completed converged window";
        var r=reading.get();var m=r.values();
        return String.format(Locale.ROOT,"IED isolated meter | completed tick %d | %.4f V RMS | %.4f A RMS | DC %.4f V / %.4f A | %.4f W | %.4f VA | PF %.5f | Hz %s",
            r.tick(),m.rmsVolts(),m.rmsAmps(),m.meanVolts(),m.meanAmps(),m.activeWatts(),m.apparentVA(),m.powerFactor(),
            Double.isFinite(r.frequency())?String.format(Locale.ROOT,"%.3f",r.frequency()):"unresolved");
    }
    static String stopMonitor(ServerLevel level,UUID id){
        session(level).capture.grid().stopMonitor(id);return "IED isolated meter stopped";
    }
    static void clear(ServerLevel level){
        check(level);var s=SESSIONS.remove(level);if(s!=null)s.capture.close();
    }
    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent ev){
        if(ev.phase!=TickEvent.Phase.END||!(ev.level instanceof ServerLevel l)||!l.getServer().isSameThread())return;
        if(NativeAuthorityRuntime.suppressed(l))return;
        var s=SESSIONS.get(l);if(s==null||s.remaining<=0)return;
        long time=l.getGameTime();if(time<=s.lastTick)return;
        s.lastTick=time;
        try{
            for(var e:s.capture.positions().entrySet())s.capture.grid().viewPresent(e.getValue(),
                PersistentGridRuntime.embeddedViewPresent(l,e.getKey(),e.getValue()));
            s.capture.grid().tick(time,s.substeps,org.patryk3211.powergrid.collections.ModdedConfigs.server().electricity.wireOverheating.get());s.remaining--;
        }catch(RuntimeException|LinkageError ex){
            s.remaining=0;s.error="isolated run failed: "+ex.getClass().getSimpleName();
            LoggerFactory.getLogger(EmbeddedWorldBridge.class).error("IED isolated world copy failed; live PG circuits untouched",ex);
        }
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload ev){
        if(ev.getLevel() instanceof ServerLevel l)clear(l);
    }
}
