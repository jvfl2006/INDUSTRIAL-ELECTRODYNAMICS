package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.patryk3211.powergrid.electricity.WorldNetworks;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import com.mojang.logging.LogUtils;

/** Maintenance-only exclusive takeover of the actual dimension solve slot.
 * Legacy topology stays intact as rollback. No native gameplay activation
 * until loaded controls, entity conversion and world effects are ready. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class NativeAuthorityRuntime {
    private static final Map<ServerLevel,Session> sessions=new IdentityHashMap<>();
    private static final Map<ServerLevel,NativeAuthoritySavedData> committed=new IdentityHashMap<>();
    private static final Map<ServerLevel,Set<UUID>> published=new IdentityHashMap<>();
    private record DeviceKey(UUID token,long pos,String kind,int terminals){}
    private record EdgeKey(UUID id,EmbeddedWorldSnapshot.Endpoint a,EmbeddedWorldSnapshot.Endpoint b){}
    private record Signature(Set<DeviceKey> devices,Set<EdgeKey> cables){}
    private static final class Session {
        final ExclusiveGridAuthority trial=new ExclusiveGridAuthority();
        Signature signature;
        WorldNetworks graph;
    }
    private NativeAuthorityRuntime(){}
    private static void check(ServerLevel level){if(!level.getServer().isSameThread())throw new IllegalStateException("server thread required");}
    private static boolean eligible(String kind){
        if(kind.equals("source"))return true;
        try{var k=LabKind.valueOf(kind);return k.resistive()||k.passive()||k.meter();}
        catch(IllegalArgumentException ex){return false;}
    }
    private static void noPlayers(ServerLevel level){
        if(!level.players().isEmpty())throw new IllegalStateException("maintenance trial requires a dimension without players");
    }
    private static Signature signature(ServerLevel level,WorldNetworks graph){
        noPlayers(level);
        if(WorldDischargeEngine.hasActive(level)||ConventionalContacts.hasActive(level)||ElectricalContactEngine.hasActive(level))throw new IllegalStateException("transient legacy electrical effects active");
        if(!PersistentGridRuntime.enabled())throw new IllegalStateException("persistent legacy catalogue disabled");
        var entries=PersistentGridRuntime.migrationEntries(level);
        var parts=EmbeddedWorldBridge.savedParts(level);
        if(entries.isEmpty()||parts.isEmpty()||entries.size()>128||parts.size()>256)
            throw new IllegalStateException("trial requires 1-128 devices and 1-256 cables");
        var audit=EmbeddedTopologyAudit.inspect(entries,parts);if(audit.problems()!=0)throw new IllegalStateException(audit.summary());
        var byPos=new HashMap<Long,DeviceKey>();var ds=new HashSet<DeviceKey>();var cs=new HashSet<EdgeKey>();
        for(var e:entries){
            if(!eligible(e.type()))throw new IllegalStateException("world adapter not validated: "+e.type());
            var d=new DeviceKey(e.token(),e.pos(),e.type(),EmbeddedPersistentGridDevice.terminals(e.type()));ds.add(d);byPos.put(d.pos(),d);
        }
        for(var c:parts){
            if(c.installation()==null)throw new IllegalStateException("missing exact hanging cable installation: "+c.id());
            cs.add(new EdgeKey(c.id(),c.a(),c.b()));
        }
        var represented=Collections.newSetFromMap(new IdentityHashMap<org.patryk3211.powergrid.electricity.sim.ElectricalNetwork,Boolean>());
        for(var e:graph.globalExternalNodes.entrySet()){
            if(!(e.getKey() instanceof BlockWireEndpoint b))throw new IllegalStateException("foreign or junction endpoint");
            var d=byPos.get(b.getPos().asLong());
            if(d==null||b.getTerminal()<0||b.getTerminal()>=d.terminals())throw new IllegalStateException("unrepresented legacy endpoint "+b);
            var n=e.getValue().getNetwork();if(n!=null)represented.add(n);
        }
        for(var n:graph.subnetworks)if(!n.isEmpty()&&!represented.contains(n))throw new IllegalStateException("unrepresented legacy solver island");
        return new Signature(Set.copyOf(ds),Set.copyOf(cs));
    }
    static String request(ServerLevel level,int ticks,int substeps){
        check(level);noPlayers(level);if(PersistentGridRuntime.apiGraph(level)==null)throw new IllegalStateException("legacy graph has not initialized");if(suppressed(level))throw new IllegalStateException("wait until next server tick before requesting another trial");
        var s=sessions.computeIfAbsent(level,k->new Session());s.trial.request(ticks,substeps);s.signature=null;s.graph=null;
        EmbeddedWorldBridge.clear(level);
        NativeAuthorityJournal.open(level).update(s.trial,level.getGameTime());
        return "IED exclusive maintenance takeover requested at next legacy solve slot; no live gameplay conversion";
    }
    static String status(ServerLevel level){
        check(level);var durable=committed.get(level);
        if(durable!=null&&durable.owns())return "IED durable authority | "+(durable.healthy()?"NATIVE":"QUARANTINED")+" | total ticks="+durable.totalTicks()+" | generation="+durable.generation()+" | "+durable.failure();var s=sessions.get(level);
        if(s==null){var saved=NativeAuthorityJournal.open(level).record();return "Legacy owns live graph | last trial journal="+saved.getString("Phase")+" solved="+saved.getInt("Solved");}
        return "IED authority trial "+s.trial.phase()+" | solved="+s.trial.solved()+" | remaining="+s.trial.remaining()+" | legacy suppressed this tick="+s.trial.suppressed(level.getServer().getTickCount())+" | "+s.trial.detail();
    }
    static String cancel(ServerLevel level){
        check(level);var s=sessions.get(level);if(s!=null){s.trial.cancel("cancelled by administrator");NativeAuthorityJournal.open(level).update(s.trial,level.getGameTime());}return status(level);
    }
    public static boolean suppressed(Level level){
        if(!(level instanceof ServerLevel l)||!l.getServer().isSameThread())return false;
        var durable=committed.get(l);if(durable!=null&&durable.owns())return true;
        var s=sessions.get(l);return s!=null&&s.trial.suppressed(l.getServer().getTickCount());
    }
    static EmbeddedPermanentGrid active(ServerLevel level){
        var durable=committed.get(level);if(durable!=null&&durable.owns())return durable.grid();
        var s=sessions.get(level);return s==null?null:s.trial.activeGrid(level.getServer().getTickCount());
    }
    public static boolean beforeLegacyTick(WorldNetworks graph){
        if(!(graph.world instanceof ServerLevel level))return false;
        check(level);var durable=committed.get(level);
        if(durable!=null&&durable.owns()){advanceCommitted(level,durable);return true;}
        var s=sessions.get(level);if(s==null)return false;
        long tick=level.getServer().getTickCount();s.trial.retire(tick);
        if(!s.trial.requested()&&!s.trial.suppressed(tick))return false;
        var oldPhase=s.trial.phase();int oldSolved=s.trial.solved();
        boolean skip=s.trial.intercept(tick,()->{
            var input=PersistentGridRuntime.migrationEntries(level);var parts=EmbeddedWorldBridge.savedParts(level);
            try(var capture=EmbeddedWorldSnapshot.buildAll(input,parts)){return capture.grid().save();}
        },()->{
            var now=signature(level,graph);
            if(s.signature==null){s.signature=now;s.graph=graph;}
            else if(s.graph!=graph||!s.signature.equals(now))throw new IllegalStateException("legacy topology changed during takeover");
        },ModdedConfigs.server().electricity.wireOverheating.get());
        if(oldPhase!=s.trial.phase()||oldSolved!=s.trial.solved()){
            try{NativeAuthorityJournal.open(level).update(s.trial,level.getGameTime());}
            catch(RuntimeException ex){s.trial.invalidate("journal failure");LogUtils.getLogger().error("IED authority journal failed",ex);}
        }
        return skip;
    }
    // Real durable cutover is presently available only to the disposable CI world.
    // Do not expose it as a production command until world controls/effects and
    // legacy cable conversion are complete.
    static NativeAuthoritySavedData commitSmoke(ServerLevel level){
        check(level);
        if(!NativeAuthoritySmokeFixture.permitted(level)||!"1".equals(System.getenv("IED_AUTHORITY_SMOKE")))
            throw new IllegalStateException("persistent activation restricted to disposable CI");
        if(suppressed(level))throw new IllegalStateException("cannot commit inside prior native solve tick");
        var s=sessions.get(level);
        if(s==null||s.trial.phase()!=ExclusiveGridAuthority.Phase.COMPLETE)throw new IllegalStateException("successful exclusive trial required");
        signature(level,s.graph);
        var durable=committed.computeIfAbsent(level,NativeAuthoritySavedData::open);
        try(var capture=EmbeddedWorldSnapshot.buildAll(PersistentGridRuntime.migrationEntries(level),EmbeddedWorldBridge.savedParts(level))){
            durable.commit(capture.grid().save(),UUID.randomUUID(),level.getServer().getTickCount());
        }
        // One SavedData envelope carries marker and graph; invalid data cannot
        // silently reopen the old solver. Minecraft's normal save I/O still applies.
        level.getDataStorage().save();
        convertSmokeCables(level,durable);
        return durable;
    }
    private static void convertSmokeCables(ServerLevel level,NativeAuthoritySavedData data){
        try{
            var grid=data.grid();var candidates=new LinkedHashMap<org.patryk3211.powergrid.electricity.wire.HangingWireEntity,NativeHangingCableEntity>();
            for(var id:grid.physicalCableIds()){
                var view=grid.cableView(id).orElseThrow();var entity=level.getEntity(id);
                if(!(entity instanceof org.patryk3211.powergrid.electricity.wire.HangingWireEntity old))throw new IllegalStateException("fixture cable not resident "+id);
                candidates.put(old,NativeHangingCableEntity.create(level,view));
            }
            // All replacements constructed/validated before the first old view is discarded.
            // Native graph is already authoritative and retains every physical edge.
            for(var entry:candidates.entrySet()){
                var old=entry.getKey();var next=entry.getValue();old.discard();
                if(!level.tryAddFreshEntityWithPassengers(next))throw new IllegalStateException("native cable spawn rejected "+next.getUUID());
                bindNativeCable(level,next);if(!next.attached())throw new IllegalStateException("native cable lease not attached");
            }
            publishNativeGeometry(level,data);
        }catch(RuntimeException|LinkageError ex){data.fail("fixture cable conversion: "+ex.getMessage());throw ex;}
    }
    static void bindNativeCable(ServerLevel level,NativeHangingCableEntity entity){
        var data=committed.get(level);if(data==null||!data.healthy())return;
        try{entity.attach(data.cableOwner());}catch(RuntimeException ex){data.fail("native cable view identity: "+ex.getMessage());}
    }
    /** Server-thread installation boundary for a committed native graph. The caller
     * must validate player permission, inventory and terminal geometry before use.
     * No legacy cable factory or legacy network mutation is involved. */
    static boolean installNativeCable(ServerLevel level,NativeCableViewState state){
        check(level);var data=committed.get(level);
        if(data==null||!data.healthy())return false;
        var owner=data.cableOwner();
        if(level.getEntity(state.id())!=null)return false;
        var entity=NativeHangingCableEntity.create(level,state);
        boolean installed=false;
        try{
            installed=owner.install(state,()->{
                if(!level.tryAddFreshEntityWithPassengers(entity))return false;
                entity.attach(owner);return entity.attached();
            });
            if(installed&&data.healthy())publishNativeGeometry(level,data);
            return installed&&data.healthy();
        }finally{
            if(!installed&&!entity.isRemoved())entity.discard();
        }
    }
    private static void publishNativeGeometry(ServerLevel level,NativeAuthoritySavedData data){
        var previous=published.computeIfAbsent(level,k->new HashSet<>());var next=new HashSet<UUID>();
        var grid=data.grid();if(grid!=null)for(var id:grid.physicalCableIds()){
            var physical=grid.physicalCable(id).orElseThrow();
            if(physical.visual()!=null&&!physical.thermal().conductorFailed()){
                io.github.jvfl2006.industrialelectrodynamics.visual.CableVisualServer.upsert(level,physical.visual());next.add(id);
            }
        }
        for(var id:previous)if(!next.contains(id))io.github.jvfl2006.industrialelectrodynamics.visual.CableVisualServer.remove(level,id);
        previous.clear();previous.addAll(next);
    }
    static NativeAuthoritySavedData durable(ServerLevel level){return committed.get(level);}
    static boolean durableOwns(Level level){
        if(!(level instanceof ServerLevel l)||!l.getServer().isSameThread())return false;
        var data=committed.get(l);return data!=null&&data.owns();
    }
    // Explicit placement and block replacement hooks. Preview admission remains
    // restricted to the validated simple families and disposable committed world.
    static void placed(ServerLevel level,IedElectricBlockEntity view){
        check(level);var data=committed.get(level);
        if(data==null||!data.owns()||!data.healthy())return;
        try{
            if(!NativeAuthoritySmokeFixture.permitted(level))throw new IllegalStateException("native placement outside disposable preview");
            var type=DeviceIdentity.type(view);
            if(type==null||!eligible(type)||view.isRemoved()||level.getBlockEntity(view.getBlockPos())!=view)
                throw new IllegalStateException("unsupported native placement");
            long pos=view.getBlockPos().asLong();var id=DeviceIdentity.token(view);
            var existing=data.grid().deviceAt(pos);
            if(existing.isPresent()){
                if(!existing.get().equals(id)||!data.grid().deviceSpec(id).orElseThrow().type().equals(type))throw new IllegalStateException("placement identity conflict");
                data.deviceViews().attach(pos,new NativeDeviceViewOwner.View<>(id,view));return;
            }
            var state=DeviceStateCapture.capture(view,null);
            if(!state.getBoolean("IEDFootprintVerified"))throw new IllegalStateException("unverified new native device footprint");
            data.createDevice(new EmbeddedPermanentGrid.Device(id,pos,type,state));
            data.deviceViews().attach(pos,new NativeDeviceViewOwner.View<>(id,view));view.setChanged();
        }catch(RuntimeException|LinkageError ex){data.fail("native placement: "+ex.getMessage());}
    }
    static void removing(ServerLevel level,IedElectricBlockEntity view){
        check(level);var data=committed.get(level);
        if(data==null||!data.healthy())return;
        try{
            if(!NativeAuthoritySmokeFixture.permitted(level))throw new IllegalStateException("native removal outside disposable preview");
            long pos=view.getBlockPos().asLong();var id=data.grid().deviceAt(pos).orElseThrow(()->new IllegalStateException("removed device absent from native graph"));
            var spec=data.grid().deviceSpec(id).orElseThrow();
            if(!DeviceIdentity.matchesView(view,id,spec.type()))throw new IllegalStateException("removed device identity mismatch");
            if(!data.grid().incidentCables(id).isEmpty())throw new IllegalStateException("connected native device removal not yet supported");
            data.deviceViews().detach(pos,id,view);
            data.removeIsolatedDevice(id);
        }catch(RuntimeException|LinkageError ex){data.fail("native removal: "+ex.getMessage());}
    }
    static EmbeddedPermanentGrid.Device controlTarget(ServerLevel level,IedElectricBlockEntity view){
        check(level);
        var data=committed.get(level);
        if(data==null||!data.healthy())throw new IllegalStateException("native authority not writable");
        var pos=view.getBlockPos();
        if(!level.hasChunkAt(pos)||level.getBlockEntity(pos)!=view)throw new IllegalStateException("stale native device view");
        var id=data.grid().deviceAt(pos.asLong()).orElseThrow(()->new IllegalStateException("device absent from native graph"));
        var spec=data.grid().deviceSpec(id).orElseThrow();
        if(!DeviceIdentity.matchesView(view,id,spec.type())||!data.deviceViews().matches(pos.asLong(),id,view))throw new IllegalStateException("native device identity or resident lease mismatch");
        return spec;
    }
    /** All resident commands use the same exclusive routing and identity gate.
     * Returning false is permitted only when native authority is not active.
     * A fenced but unavailable native model is an error, never a legacy write. */
    private static boolean command(ServerLevel level,IedElectricBlockEntity view,
            java.util.function.Predicate<String> typeCheck,
            java.util.function.BiConsumer<NativeAuthoritySavedData,UUID> action){
        if(!suppressed(level))return false;
        var spec=controlTarget(level,view);
        if(!typeCheck.test(spec.type()))throw new IllegalArgumentException("unsupported native control for "+spec.type());
        action.accept(committed.get(level),spec.id());return true;
    }
    private static <T> T read(ServerLevel level,IedElectricBlockEntity view,
            java.util.function.BiFunction<EmbeddedPermanentGrid,UUID,T> action){
        if(!suppressed(level))return null;
        var spec=controlTarget(level,view);
        return Objects.requireNonNull(action.apply(committed.get(level).grid(),spec.id()));
    }
    static CompoundTag livePanel(ServerLevel level,IedElectricBlockEntity view){
        return read(level,view,EmbeddedPermanentGrid::livePanel);
    }
    static boolean configureSource(ServerLevel level,ProgrammableSourceEntity view,io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings settings){
        return command(level,view,"source"::equals,(data,id)->data.configureSource(id,settings));
    }
    static io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings sourceSettings(ServerLevel level,ProgrammableSourceEntity view){
        return read(level,view,(grid,id)->{
            var s=grid.observeSource(id).snapshot().orElseThrow();
            return new io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings(s.enabled(),s.dcVolts(),s.acRmsVolts(),s.frequencyHz(),s.phaseDegrees(),s.resistanceOhms(),s.peakTripAmps());
        });
    }
    static boolean configureReactive(ServerLevel level,LabDeviceEntity view,double value,double resistance){
        return command(level,view,type->LabKind.valueOf(type).passive(),(data,id)->data.configureReactive(id,value,resistance));
    }
    static boolean configureResistor(ServerLevel level,LabDeviceEntity view,double resistance){
        return command(level,view,type->LabKind.valueOf(type).resistive(),(data,id)->data.configureResistor(id,resistance));
    }
    private static void verifyCommitted(ServerLevel level,NativeAuthoritySavedData data){
        if(!NativeAuthoritySmokeFixture.permitted(level))throw new IllegalStateException("durable preview outside disposable CI; production adapters not ready");
        noPlayers(level);
        var grid=data.grid();if(grid==null)return;
        var resident=new LinkedHashMap<Long,NativeDeviceViewOwner.View<IedElectricBlockEntity>>();
        for(var d:grid.deviceSpecs()){
            var fp=PersistentGridFootprint.read(d.state());
            if(fp.master()!=d.position()||fp.verify(level)==PersistentGridFootprint.Status.BROKEN)
                throw new IllegalStateException("native device footprint changed at "+d.position());
            var pos=net.minecraft.core.BlockPos.of(d.position());
            if(level.hasChunkAt(pos)){
                if(!(level.getBlockEntity(pos) instanceof IedElectricBlockEntity view)||!DeviceIdentity.matchesView(view,d.id(),d.type()))
                    throw new IllegalStateException("native device identity changed at "+pos);
                resident.put(d.position(),new NativeDeviceViewOwner.View<>(d.id(),view));
            }
        }
        // Publish residency only after validating the entire loaded footprint.
        // Missing chunks detach views; they do not remove devices or cables.
        data.deviceViews().reconcile(resident);
    }
    private static void advanceCommitted(ServerLevel level,NativeAuthoritySavedData data){
        if(!data.healthy())return;
        try{verifyCommitted(level,data);if(data.advance(level.getServer().getTickCount(),128,ModdedConfigs.server().electricity.wireOverheating.get()))publishNativeGeometry(level,data);}
        catch(RuntimeException|LinkageError ex){data.fail("world validation: "+ex.getMessage());}
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void load(LevelEvent.Load e){
        if(e.getLevel() instanceof ServerLevel l){var data=NativeAuthoritySavedData.open(l);committed.put(l,data);}
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void start(TickEvent.LevelTickEvent ev){
        if(ev.phase!=TickEvent.Phase.START||!(ev.level instanceof ServerLevel l))return;
        var data=committed.get(l);if(data!=null&&data.owns())advanceCommitted(l,data);
    }
    @SubscribeEvent public static void end(TickEvent.LevelTickEvent ev){
        if(ev.phase!=TickEvent.Phase.END||!(ev.level instanceof ServerLevel l))return;
        var durable=committed.get(l);if(durable!=null&&durable.owns()){
            if(durable.healthy())try{verifyCommitted(l,durable);}catch(RuntimeException|LinkageError ex){durable.fail("world validation: "+ex.getMessage());}
            return;
        }
        var s=sessions.get(l);if(s==null||!s.trial.suppressed(l.getServer().getTickCount()))return;
        try{if(!s.signature.equals(signature(l,s.graph)))throw new IllegalStateException("world changed during exclusive tick");}
        catch(RuntimeException|LinkageError ex){s.trial.invalidate("world verification: "+ex.getMessage());NativeAuthorityJournal.open(l).update(s.trial,l.getGameTime());}
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload e){
        if(e.getLevel() instanceof ServerLevel l){var s=sessions.remove(l);if(s!=null)s.trial.close();var data=committed.remove(l);if(data!=null)data.close();published.remove(l);}
    }
}
