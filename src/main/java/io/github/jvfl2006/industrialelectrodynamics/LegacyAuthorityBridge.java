package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.server.level.ServerLevel;
import org.patryk3211.powergrid.electricity.WorldNetworks;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import com.mojang.logging.LogUtils;

/** Transitional PG-only boundary: legacy capture, temporary trial, conversion
 * of resident fixture cables and inherited overheating configuration. Not
 * the owner of a durably committed IED graph. */
public final class LegacyAuthorityBridge {
    private static final Map<ServerLevel,Session> sessions=new IdentityHashMap<>();
    private record DeviceKey(UUID token,long pos,String kind,int terminals){}
    private record EdgeKey(UUID id,EmbeddedWorldSnapshot.Endpoint a,EmbeddedWorldSnapshot.Endpoint b){}
    private record Signature(Set<DeviceKey> devices,Set<EdgeKey> cables){}
    private static final class Session {
        final ExclusiveGridAuthority trial=new ExclusiveGridAuthority();
        Signature signature;
        WorldNetworks graph;
    }
    private LegacyAuthorityBridge(){}
    private static final ThreadLocal<org.patryk3211.powergrid.electricity.wire.BaseWireEntity> RETIRING=new ThreadLocal<>();
    /** Only suppress legacy auto-splicing for the exact entity being projected
     * into the already committed native graph. Normal gameplay is unchanged. */
    public static boolean retiringJunctionHolder(org.patryk3211.powergrid.electricity.wire.BaseWireEntity holder){return RETIRING.get()==holder;}
    private static void retireLegacy(org.patryk3211.powergrid.electricity.wire.BaseWireEntity entity){
        if(RETIRING.get()!=null)throw new IllegalStateException("nested legacy retirement");
        RETIRING.set(entity);try{entity.discard();}finally{RETIRING.remove();}
    }
    static void installRegistration(){
        LabNetwork.installLegacyPanel(new LegacyPanelDispatch());
        ElectricalReadBackend.installLegacy(new ElectricalReadBackend.Legacy(){
            public io.github.jvfl2006.industrialelectrodynamics.api.RuntimeReadAccess read(ServerLevel l){return new PowerGridReadAccess(l);}
            public java.util.List<String> cables(ServerLevel l,net.minecraft.world.phys.Vec3 origin){return IndustrialCableRuntime.report(l,origin);}
            public String contacts(ServerLevel l){return ConventionalContacts.report(l);}
        });
        var eventBus=net.minecraftforge.common.MinecraftForge.EVENT_BUS;
        eventBus.register(NativeShockEvents.class);
        eventBus.register(IndustrialCableRuntime.class);
        eventBus.register(ConventionalContacts.class);
        eventBus.register(WorldDischargeEngine.class);
        eventBus.register(PersistentGridRuntime.class);
        eventBus.register(NativeAuthoritySmokeFixture.class);
        eventBus.register(DM300Runtime.class);
        DM300Backend.install(new DM300Backend.Legacy(){
            public boolean selectClamp(net.minecraft.server.level.ServerPlayer p,net.minecraft.world.item.ItemStack s){return DM300Runtime.selectClamp(p,s);}
            public boolean selectProbe(net.minecraft.server.level.ServerPlayer p,net.minecraft.world.item.ItemStack s,net.minecraft.core.BlockPos pos,net.minecraft.world.phys.Vec3 hit){return DM300Runtime.selectLegacyProbe(p,s,pos,hit);}
            public net.minecraft.world.phys.Vec3 leadPoint(net.minecraft.world.level.Level l,net.minecraft.core.BlockPos pos,int i){return DM300Runtime.legacyLeadPoint(l,pos,i);}
            public void invalidate(net.minecraft.server.level.ServerPlayer p){DM300Runtime.invalidate(p);}
        });
        IedHangingCableEntity.installRegistration();
        IedLargeEquipmentSection.installLegacyFactory(LargeEquipmentSection::create);
        SourceViewFactory.installLegacy(ProgrammableSourceBlock::new,ProgrammableSourceEntity::new);
        LeadChargerViewFactory.installLegacy(LeadChargerBlock::new,LeadChargerEntity::new);
        CabinetViewFactory.installLegacy(PhaseBlock::new,PhaseEntity::new,ConverterBlock::new,ConverterEntity::new,ProtectionBlock::new,ProtectionEntity::new);
        GridViewFactory.installLegacy(GridBlock::new,GridEntity::new);
        TransformerViewFactory.installLegacy(TransformerBlock::new,TransformerEntity::new);
        TeslaViewFactory.installLegacy(TeslaBlock::new,TeslaEntity::new);
        TransformerConductorViewFactory.installLegacy(TransformerConductorBlock::new,TransformerConductorEntity::new);
        WindingViewFactory.installLegacy(LinkedCoilBlock::new,LinkedCoilEntity::new,SupervisorBlock::new,SupervisorEntity::new);
        LabDeviceViewFactory.installLegacy(kind->kind.resistive()?new ResistorBlock(LabDeviceViewFactory.properties(kind),kind):kind.leadBattery()?new BatteryCaseBlock(LabDeviceViewFactory.properties(kind),kind):new LabDeviceBlock(LabDeviceViewFactory.properties(kind),kind),LabDeviceEntity::new);
        IedCableItemFactories.install(org.patryk3211.powergrid.electricity.wire.WireItem::new,IndustrialCableItem::new);
    }
    static void install(){
        NativeAuthorityRuntime.installCompatibility(new AuthorityCompatibility(){
            @Override public String request(ServerLevel l,int ticks,int substeps){return LegacyAuthorityBridge.request(l,ticks,substeps);}
            @Override public String status(ServerLevel l){return LegacyAuthorityBridge.status(l);}
            @Override public String cancel(ServerLevel l){return LegacyAuthorityBridge.cancel(l);}
            @Override public boolean suppressed(ServerLevel l){return LegacyAuthorityBridge.suppressed(l);}
            @Override public EmbeddedPermanentGrid active(ServerLevel l){return LegacyAuthorityBridge.active(l);}
            @Override public NativeAuthoritySavedData commitSmoke(ServerLevel l){return LegacyAuthorityBridge.commitSmoke(l);}
            @Override public boolean overheating(){return LegacyAuthorityBridge.overheating();}
            @Override public void reconcileCables(ServerLevel l,NativeAuthoritySavedData owner){LegacyAuthorityBridge.reconcileCables(l,owner);}
            @Override public float wireCutThreshold(){return ModdedConfigs.server().electricity.wireCutDamageCurrentThreshold.getF();}
            @Override public void end(ServerLevel l){LegacyAuthorityBridge.end(l);}
            @Override public void topologyChanged(ServerLevel l){LegacyTopologyObserver.changed(l);}
            @Override public String topologyStatus(ServerLevel l){return LegacyTopologyObserver.status(l);}
            @Override public void observeTopology(ServerLevel l){LegacyTopologyObserver.tick(l);}
            @Override public void sectionRemoved(ServerLevel l,net.minecraft.core.BlockPos master,net.minecraft.core.BlockPos section){PersistentGridRuntime.sectionRemoved(l,master,section);}
            @Override public void unload(ServerLevel l){LegacyTopologyObserver.unload(l);LegacyAuthorityBridge.unload(l);}
        });
    }
    private static void check(ServerLevel level){if(!level.getServer().isSameThread())throw new IllegalStateException("server thread required");}
    static boolean overheating(){return ModdedConfigs.server().electricity.wireOverheating.get();}
    private static Signature signature(ServerLevel level,WorldNetworks graph){
        NativeAuthorityRuntime.noPlayers(level);
        if(WorldDischargeEngine.hasActive(level)||ConventionalContacts.hasActive(level)||ElectricalContactEngine.hasActive(level))throw new IllegalStateException("transient legacy electrical effects active");
        if(!PersistentGridRuntime.enabled())throw new IllegalStateException("persistent legacy catalogue disabled");
        var entries=PersistentGridRuntime.migrationEntries(level);
        var parts=EmbeddedWorldBridge.savedParts(level);
        if(entries.isEmpty()||parts.isEmpty()||entries.size()>128||parts.size()>256)
            throw new IllegalStateException("trial requires 1-128 devices and 1-256 cables");
        var audit=EmbeddedTopologyAudit.inspect(entries,parts);if(audit.problems()!=0)throw new IllegalStateException(audit.summary());
        var byPos=new HashMap<Long,DeviceKey>();var ds=new HashSet<DeviceKey>();var cs=new HashSet<EdgeKey>();
        for(var e:entries){
            if(!NativeAuthorityRuntime.eligible(e.type()))throw new IllegalStateException("world adapter not validated: "+e.type());
            var d=new DeviceKey(e.token(),e.pos(),e.type(),EmbeddedPersistentGridDevice.terminals(e.type()));ds.add(d);byPos.put(d.pos(),d);
        }
        for(var c:parts){
            if(c.installation()==null)throw new IllegalStateException("missing exact hanging cable installation: "+c.id());
            cs.add(new EdgeKey(c.id(),c.a(),c.b()));
        }
        var represented=Collections.newSetFromMap(new IdentityHashMap<org.patryk3211.powergrid.electricity.sim.ElectricalNetwork,Boolean>());
        var junctions=EmbeddedWorldSnapshot.junctions(parts);
        if(entries.size()+junctions.size()>128)throw new IllegalStateException("trial device and junction limit");
        for(var d:junctions.values())ds.add(new DeviceKey(d.id(),d.position(),d.type(),1));
        for(var e:graph.globalExternalNodes.entrySet()){
            var endpoint=LegacyCableInstallationCapture.endpoint(e.getKey());
            if(endpoint==null)throw new IllegalStateException("foreign endpoint");
            if(endpoint.junction()!=null){
                var d=junctions.get(endpoint.junction());
                if(d==null||!NativeCableJunction.point(d).equals(endpoint.point()))throw new IllegalStateException("unrepresented legacy junction "+endpoint.junction());
            }else{
                var d=byPos.get(endpoint.pos());
                if(d==null||endpoint.terminal()<0||endpoint.terminal()>=d.terminals())throw new IllegalStateException("unrepresented legacy endpoint "+endpoint);
            }
            var n=e.getValue().getNetwork();if(n!=null)represented.add(n);
        }
        for(var n:graph.subnetworks)if(!n.isEmpty()&&!represented.contains(n))throw new IllegalStateException("unrepresented legacy solver island");
        return new Signature(Set.copyOf(ds),Set.copyOf(cs));
    }
    static String request(ServerLevel level,int ticks,int substeps){
        check(level);NativeAuthorityRuntime.noPlayers(level);if(PersistentGridRuntime.apiGraph(level)==null)throw new IllegalStateException("legacy graph has not initialized");if(NativeAuthorityRuntime.suppressed(level))throw new IllegalStateException("wait until next server tick before requesting another trial");
        var s=sessions.computeIfAbsent(level,k->new Session());s.trial.request(ticks,substeps);s.signature=null;s.graph=null;
        EmbeddedWorldBridge.clear(level);
        NativeAuthorityJournal.open(level).update(s.trial,level.getGameTime());
        return "IED exclusive maintenance takeover requested at next legacy solve slot; no live gameplay conversion";
    }
    static String status(ServerLevel level){
        check(level);var s=sessions.get(level);
        if(s==null){var saved=NativeAuthorityJournal.open(level).record();return "Legacy owns live graph | last trial journal="+saved.getString("Phase")+" solved="+saved.getInt("Solved");}
        return "IED authority trial "+s.trial.phase()+" | solved="+s.trial.solved()+" | remaining="+s.trial.remaining()+" | legacy suppressed this tick="+s.trial.suppressed(level.getServer().getTickCount())+" | "+s.trial.detail();
    }
    static String cancel(ServerLevel level){
        check(level);var s=sessions.get(level);if(s!=null){s.trial.cancel("cancelled by administrator");NativeAuthorityJournal.open(level).update(s.trial,level.getGameTime());}return status(level);
    }
    static boolean suppressed(ServerLevel level){
        var s=sessions.get(level);return s!=null&&s.trial.suppressed(level.getServer().getTickCount());
    }
    static EmbeddedPermanentGrid active(ServerLevel level){
        var s=sessions.get(level);return s==null?null:s.trial.activeGrid(level.getServer().getTickCount());
    }
    public static boolean beforeLegacyTick(WorldNetworks graph){
        if(!(graph.world instanceof ServerLevel level))return false;
        check(level);if(NativeAuthorityRuntime.fenceLegacy(level))return true;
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
        },overheating());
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
        if(!NativePreviewPolicy.permitted(level)||!"1".equals(System.getenv("IED_AUTHORITY_SMOKE")))
            throw new IllegalStateException("persistent activation restricted to disposable CI");
        if(NativeAuthorityRuntime.suppressed(level))throw new IllegalStateException("cannot commit inside prior native solve tick");
        var s=sessions.get(level);
        if(s==null||s.trial.phase()!=ExclusiveGridAuthority.Phase.COMPLETE)throw new IllegalStateException("successful exclusive trial required");
        signature(level,s.graph);
        var durable=NativeAuthorityRuntime.openCommitted(level);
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
        try{reconcileCables(level,data);NativeAuthorityRuntime.publishNativeGeometry(level,data);}
        catch(RuntimeException|LinkageError ex){data.fail("legacy cable conversion: "+ex.getMessage());throw ex;}
    }
    /** All unloaded edges stay in SavedData. When their exact old visual entity
     * becomes resident, replace only that view and never construct another
     * electrical branch. Retired IDs are removed without item drops. */
    static void reconcileCables(ServerLevel level,NativeAuthoritySavedData data){
        check(level);if(!data.healthy()||!NativePreviewPolicy.permitted(level))return;
        var grid=data.grid();var candidates=new LinkedHashMap<org.patryk3211.powergrid.electricity.wire.WireEntity,NativeHangingCableEntity>();
        var retired=new ArrayList<org.patryk3211.powergrid.electricity.wire.BaseWireEntity>();
        var lateStubs=new LinkedHashMap<org.patryk3211.powergrid.electricity.wire.WireEntity,EmbeddedWorldSnapshot.Part>();
        for(var entity:IndustrialCableRuntime.residentLegacyCables(level)){
            if(entity.isRemoved())continue;var id=entity.getUUID();
            if(data.retiredCable(id)){retired.add(entity);continue;}
            if(!(entity instanceof org.patryk3211.powergrid.electricity.wire.WireEntity old))
                throw new IllegalStateException("unsupported legacy cable view "+id);
            var stub=old.getEndpoint1()==null||old.getEndpoint2()==null?LegacyCableInstallationCapture.stub(old):null;
            var found=grid.cableView(id);
            if(found.isEmpty()){
                if(stub==null||stub.installation()==null)throw new IllegalStateException("legacy cable missing from committed graph "+id);
                lateStubs.put(old,stub);continue;
            }
            var view=found.get();
            var a=stub!=null?stub.a():LegacyCableInstallationCapture.endpoint(old.getEndpoint1());
            var b=stub!=null?stub.b():LegacyCableInstallationCapture.endpoint(old.getEndpoint2());
            if(a==null||b==null)throw new IllegalStateException("unsupported legacy cable endpoint "+id);
            var install=view.installation();
            var x=a.installation();var y=b.installation();
            for(var e:List.of(a,b))if(e.junction()!=null){
                var d=grid.deviceSpec(e.junction()).orElseThrow();
                if(!NativeCableJunction.point(d).equals(e.point()))throw new IllegalStateException("legacy junction coordinate mismatch "+id);
            }
            var material=IndustrialCableRuntime.captureProfile(old);
            if(!install.a().equals(x)||!install.b().equals(y)||old.getWireCount()!=install.count()||material==null
                ||!NativeCableViewState.compatible(material,view.physical().thermal().profile()))
                throw new IllegalStateException("legacy cable installation identity mismatch "+id);
            if(old instanceof org.patryk3211.powergrid.electricity.wire.BlockWireEntity routed){
                var visual=LegacyRoutedGeometry.capture(routed);if(visual==null||!visual.route().equals(view.visual().route()))throw new IllegalStateException("legacy routed geometry mismatch "+id);
            }else if(!(old instanceof org.patryk3211.powergrid.electricity.wire.HangingWireEntity)||view.visual().routed())throw new IllegalStateException("legacy cable form mismatch "+id);
            candidates.put(old,NativeHangingCableEntity.create(level,view));
        }
        // Validate every resident replacement before touching any old entity.
        // Unloaded entities have no entry in the resident map and need no ticket.
        // Previously unloaded open stubs have no connected legacy graph edge.
        // Admit only exact original open ends; checkpoint before retiring the view.
        for(var entry:lateStubs.entrySet()){
            data.importLegacyStub(entry.getValue());
            candidates.put(entry.getKey(),NativeHangingCableEntity.create(level,grid.cableView(entry.getValue().id()).orElseThrow()));
        }
        for(var entity:retired)retireLegacy(entity);
        for(var entry:candidates.entrySet()){
            var old=entry.getKey();var next=entry.getValue();retireLegacy(old);
            if(!level.tryAddFreshEntityWithPassengers(next))throw new IllegalStateException("native cable view spawn rejected "+next.getUUID());
            NativeAuthorityRuntime.bindNativeCable(level,next);if(!next.attached())throw new IllegalStateException("native cable lease not attached");
        }
    }
    static void end(ServerLevel l){
        var s=sessions.get(l);if(s==null||!s.trial.suppressed(l.getServer().getTickCount()))return;
        try{if(!s.signature.equals(signature(l,s.graph)))throw new IllegalStateException("world changed during exclusive tick");}
        catch(RuntimeException|LinkageError ex){s.trial.invalidate("world verification: "+ex.getMessage());NativeAuthorityJournal.open(l).update(s.trial,l.getGameTime());}
    }
    static void unload(ServerLevel l){var s=sessions.remove(l);if(s!=null)s.trial.close();}
}
