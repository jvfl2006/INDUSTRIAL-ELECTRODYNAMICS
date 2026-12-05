package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.persistence.*;
import java.io.*;
import java.util.*;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.patryk3211.powergrid.electricity.GlobalElectricNetworks;
import org.patryk3211.powergrid.electricity.WorldNetworks;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.IWireEndpoint;
import org.patryk3211.powergrid.electricity.sim.node.OwnedFloatingNode;

/** Experimental detached two-terminal devices. All ownership changes occur on the server thread.
 * No chunk ticket, no retained BlockEntity, no secondary electrical solver.
 * Enabled by default. -Died.persistentGrid=false is an emergency compatibility override.
 */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class PersistentGridRuntime {
    private static final Logger LOG=LogUtils.getLogger();
    private static final boolean ENABLED=Boolean.parseBoolean(System.getProperty("ied.persistentGrid","true"));
    private static final Map<ServerLevel,Dimension> DIMENSIONS=new IdentityHashMap<>();
    private PersistentGridRuntime(){}
    public static boolean enabled(){return ENABLED;}
    private static final class Record {
        final ComponentCatalog.Id id;final String type;final UUID token;final int terminals;
        CompoundTag state;ComponentCatalog.Lease lease;PersistentGridDevice device;
        boolean wasDetached,eligible,connected,fromDisk;
        PersistentGridFootprint cachedFootprint;
        Record(ComponentCatalog.Id id,String type,UUID token,int terminals,CompoundTag state,boolean detached){
            this.id=id;this.type=type;this.token=token;this.terminals=terminals;this.state=state;wasDetached=detached;eligible=detached;
        }
        PersistentGridFootprint footprint(){if(cachedFootprint==null)cachedFootprint=PersistentGridFootprint.read(state);return cachedFootprint;}
        boolean verified(){return state.getBoolean("IEDFootprintVerified")&&!state.getBoolean("IEDStructureInvalidated");}
        BlockPos pos(){return BlockPos.of(id.position());}
        BlockWireEndpoint endpoint(int i){return new BlockWireEndpoint(pos(),i);}
    }
    private static final class Dimension {
        final ComponentCatalogSavedData data;final Map<Long,Record> records=new HashMap<>();
        WorldNetworks apiGraph;
        boolean replayPending=true,replayDue; int replayPass; long nextReplay;
        Dimension(ServerLevel level){
            data=ComponentCatalogSavedData.open(level);
            if(data.quarantined()){LOG.error("IED persistent grid catalogue quarantined in {}",level.dimension().location());return;}
            for(var e:data.snapshot().entries()){
                try{
                    var t=decode(e.state());
                    if(e.terminals()!=PersistentGridDevice.terminals(e.type())||!t.hasUUID("Token")||!t.contains("State",10))throw new IllegalArgumentException("invalid detached record");
                    var r=new Record(e.id(),e.type(),t.getUUID("Token"),e.terminals(),t.getCompound("State"),t.getBoolean("Detached"));
                    r.fromDisk=true;
                    if(r.verified()&&r.footprint().master()==e.id().position()){r.device=PersistentGridDevice.create(r.type,r.state);r.eligible=true;}
                    records.put(e.id().position(),r);
                }catch(IllegalArgumentException ex){LOG.warn("IED rejected saved component {} at {}: {}",e.type(),BlockPos.of(e.id().position()),ex.getMessage());}
            }
            LOG.info("IED persistent grid restored {} records ({} eligible) in {}",records.size(),records.values().stream().filter(r->r.eligible).count(),level.dimension().location());
        }
    }
    private static Dimension dimension(ServerLevel l){return DIMENSIONS.computeIfAbsent(l,Dimension::new);}
    static GridGraphReadView apiGraph(ServerLevel level){
        var d=DIMENSIONS.get(level);
        return d==null||d.data.quarantined()||!((Object)d.apiGraph instanceof GridGraphReadView view)?null:view;
    }
    static Optional<io.github.jvfl2006.industrialelectrodynamics.api.DeviceReadAccess.DeviceObservation> readDetachedDevice(ServerLevel level,BlockPos pos){
        if(!ENABLED||!level.getServer().isSameThread())return Optional.empty();
        var d=DIMENSIONS.get(level);if(d==null||d.data.quarantined())return Optional.empty();
        var r=d.records.get(pos.asLong());if(r==null||r.lease!=null)return Optional.empty();
        var residency=r.device==null?io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess.Residency.CATALOG_ONLY:
            r.connected?io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess.Residency.DETACHED_CONNECTED:
            io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess.Residency.DETACHED_PENDING;
        if(r.device instanceof PersistentGridDevice.Source source)
            return Optional.of(DeviceObservationMapper.source(SourceObservationMapper.observe(source.model,residency)));
        var kind=DeviceObservationMapper.kindId(r.type);
        var panel=r.device==null?null:r.device.apiPanel();
        return Optional.of(panel!=null?DeviceObservationMapper.panel(kind,r.terminals,residency,panel):
            DeviceObservationMapper.checkpoint(kind,r.terminals,residency,r.state));
    }
    /** Copy existing checkpoint catalogue for the isolated world diagnostic.
     * Loaded records may be up to one checkpoint interval old. No capture/write
     * callbacks, native solve, or chunk loading are performed by this query. */
    static List<EmbeddedWorldSnapshot.Entry> embeddedWorldEntries(ServerLevel level){
        if(!ENABLED||!level.getServer().isSameThread())throw new IllegalStateException("catalogue unavailable");
        var d=DIMENSIONS.get(level);
        if(d==null||d.data.quarantined())throw new IllegalStateException("catalogue unavailable or quarantined");
        var entries=new ArrayList<EmbeddedWorldSnapshot.Entry>();
        for(var r:d.records.values()){
            boolean verified=r.verified()&&r.footprint().master()==r.id.position()
                &&r.footprint().verify(level)!=PersistentGridFootprint.Status.BROKEN;
            entries.add(new EmbeddedWorldSnapshot.Entry(r.token,r.id.position(),r.type,r.state,verified,r.lease!=null));
        }
        entries.sort(java.util.Comparator.comparingLong(EmbeddedWorldSnapshot.Entry::pos));
        return List.copyOf(entries);
    }
    /** Fresh migration input, not the potentially one-second-old diagnostic catalogue.
     * A missing or mismatched resident view is a blocker, not a stale fallback. */
    static List<EmbeddedWorldSnapshot.Entry> migrationEntries(ServerLevel level){
        if(!ENABLED||!level.getServer().isSameThread())throw new IllegalStateException("catalogue unavailable");
        var d=DIMENSIONS.get(level);
        if(d==null||d.data.quarantined()||d.records.size()!=d.data.snapshot().entries().size())
            throw new IllegalStateException("catalogue incomplete or quarantined");
        var entries=new ArrayList<EmbeddedWorldSnapshot.Entry>();
        for(var r:d.records.values()){
            CompoundTag state;
            if(r.lease!=null){
                if(!level.hasChunkAt(r.pos())||!(level.getBlockEntity(r.pos()) instanceof IedElectricBlockEntity view)
                    ||!r.type.equals(type(view))||!r.token.equals(token(view)))
                    throw new IllegalStateException("resident identity mismatch at "+r.pos());
                state=capture(view,r.state);
            }else state=r.device==null?r.state.copy():r.device.snapshot();
            // Footprint and invalidation metadata are retained by the existing snapshot models.
            var footprint=PersistentGridFootprint.read(state);
            boolean verified=state.getBoolean("IEDFootprintVerified")&&!state.getBoolean("IEDStructureInvalidated")
                &&footprint.master()==r.id.position()&&footprint.verify(level)!=PersistentGridFootprint.Status.BROKEN;
            entries.add(new EmbeddedWorldSnapshot.Entry(r.token,r.id.position(),r.type,state,verified,r.lease!=null));
        }
        entries.sort(java.util.Comparator.comparingLong(EmbeddedWorldSnapshot.Entry::pos));
        return List.copyOf(entries);
    }
    static List<WorldTopologySavedData.Device> topologyDevices(ServerLevel level){
        if(!level.getServer().isSameThread())throw new IllegalStateException("server thread required");
        var d=DIMENSIONS.get(level);
        if(d==null||d.data.quarantined())throw new IllegalStateException("catalogue unavailable or quarantined");
        // Never drop a rejected catalogue record from an apparently complete observation.
        if(d.records.size()!=d.data.snapshot().entries().size())
            throw new IllegalStateException("catalogue contains rejected records");
        var devices=new ArrayList<WorldTopologySavedData.Device>();
        for(var r:d.records.values())devices.add(new WorldTopologySavedData.Device(r.token,r.id.position(),r.type,r.terminals));
        return List.copyOf(devices);
    }
    static boolean embeddedViewPresent(ServerLevel level,long position,UUID token){
        var d=DIMENSIONS.get(level);if(d==null||d.data.quarantined())return false;
        var r=d.records.get(position);
        return r!=null&&r.token.equals(token)&&r.lease!=null;
    }
    /** Read-only API: never open a catalogue, bind a device, or load terrain. */
    static Optional<io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess.SourceObservation> readDetachedSource(ServerLevel level,BlockPos pos){
        if(!ENABLED||!level.getServer().isSameThread())return Optional.empty();
        var d=DIMENSIONS.get(level);if(d==null||d.data.quarantined())return Optional.empty();
        var r=d.records.get(pos.asLong());
        if(r==null||!r.type.equals("source")||r.lease!=null)return Optional.empty();
        if(r.device instanceof PersistentGridDevice.Source source)
            return Optional.of(SourceObservationMapper.observe(source.model,r.connected
                ?io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess.Residency.DETACHED_CONNECTED
                :io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess.Residency.DETACHED_PENDING));
        return Optional.of(new io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess.SourceObservation(
            io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess.Residency.CATALOG_ONLY,Optional.empty()));
    }
    /** Called before native SavedData reconstructs transmission parts; no recursive graph lookup. */
    public static void beforeGraphRead(WorldNetworks graph){
        if(ENABLED&&graph.world instanceof ServerLevel l&&l.getServer().isSameThread())dimension(l);
    }
    public static void afterGraphRead(WorldNetworks graph){
        if(ENABLED&&graph.world instanceof ServerLevel l&&l.getServer().isSameThread()){
            var d=dimension(l);d.replayPending=true;d.replayPass=0;d.nextReplay=0;
        }
    }
    private static String type(IedElectricBlockEntity e){
        if(e instanceof ProgrammableSourceEntity)return "source";
        if(e instanceof LeadChargerEntity)return "lead_charger";
        if(e instanceof TeslaEntity)return "tesla";
        if(e instanceof PhaseEntity p)return "phase:"+p.kind().name();
        if(e instanceof TransformerEntity t)return "transformer:"+(t.modular()?"modular":"compact");
        if(e instanceof ConverterEntity c)return "converter:"+c.kind().name();
        if(e instanceof ProtectionEntity p)return "protection:"+p.kind().name();
        if(e instanceof GridEntity g)return "grid:"+g.gridKind().name();
        if(e instanceof LabDeviceEntity d){
            var k=d.deviceKind();
            if(k.resistive()||k.passive()||k.battery()||k.meter())return k.name();
        }
        return null;
    }
    static boolean matchesView(IedElectricBlockEntity e,UUID id,String kind){return !e.isRemoved()&&kind.equals(type(e))&&id.equals(token(e));}
    private static UUID token(IedElectricBlockEntity e){if(e instanceof TeslaEntity tesla)return tesla.persistentGridToken();if(e instanceof LeadChargerEntity charger)return charger.persistentGridToken();if(e instanceof ProgrammableSourceEntity s)return s.persistentGridToken();if(e instanceof GridEntity g)return g.persistentGridToken();if(e instanceof PhaseEntity p)return p.persistentGridToken();if(e instanceof TransformerEntity t)return t.persistentGridToken();if(e instanceof ConverterEntity c)return c.persistentGridToken();if(e instanceof ProtectionEntity p)return p.persistentGridToken();return ((LabDeviceEntity)e).persistentGridToken();}
    private static CompoundTag capture(IedElectricBlockEntity e,CompoundTag previous){
        var t=new CompoundTag();if(e instanceof TeslaEntity tesla)tesla.writeTeslaState(t);else if(e instanceof LeadChargerEntity charger)charger.writeChargerState(t);else if(e instanceof ProgrammableSourceEntity s)s.writeSourceState(t);else if(e instanceof GridEntity g){if(g.gridKind()==GridKind.GROUND&&g.getLevel() instanceof ServerLevel level)g.refreshGroundSample(level);g.writeGridState(t);}else if(e instanceof PhaseEntity p)p.writePhaseState(t);else if(e instanceof TransformerEntity tr)tr.writeTransformerState(t);else if(e instanceof ConverterEntity c)c.writeConverterState(t);else if(e instanceof ProtectionEntity p)p.writeProtectionState(t);else ((LabDeviceEntity)e).writeDeviceState(t);
        var f=PersistentGridFootprint.of(e);var status=f.verify(e.getLevel());
        boolean verified=status==PersistentGridFootprint.Status.COMPLETE;
        if(!verified&&status==PersistentGridFootprint.Status.UNLOADED&&previous!=null&&previous.getBoolean("IEDFootprintVerified")){
            try{verified=f.equals(PersistentGridFootprint.read(previous));}catch(IllegalArgumentException ignored){}
        }
        if(e instanceof TransformerEntity tr&&tr.modular()&&(tr.coreFootprint()==null||tr.design()==null))verified=false;
        t.put("IEDFootprint",f.write());t.putBoolean("IEDFootprintVerified",verified);
        if(previous!=null&&previous.getBoolean("IEDStructureInvalidated"))t.putBoolean("IEDStructureInvalidated",true);
        return t;
    }
    private static void restore(IedElectricBlockEntity e,CompoundTag t){if(e instanceof TeslaEntity tesla)tesla.readTeslaState(t);else if(e instanceof LeadChargerEntity charger)charger.readChargerState(t);else if(e instanceof ProgrammableSourceEntity s)s.readSourceState(t);else if(e instanceof GridEntity g)g.readGridState(t);else if(e instanceof PhaseEntity p)p.readPhaseState(t);else if(e instanceof TransformerEntity tr)tr.readTransformerState(t,false);else if(e instanceof ConverterEntity c)c.readConverterState(t);else if(e instanceof ProtectionEntity p)p.readProtectionState(t);else ((LabDeviceEntity)e).readDeviceState(t,false);}
    static byte[] encode(UUID token,CompoundTag state,boolean detached){
        var root=new CompoundTag();root.putUUID("Token",token);root.put("State",state.copy());root.putBoolean("Detached",detached);
        try{var b=new ByteArrayOutputStream();try(var out=new DataOutputStream(b)){NbtIo.write(root,out);}return b.toByteArray();}
        catch(IOException ex){throw new IllegalStateException("encode persistent grid",ex);}
    }
    static CompoundTag decode(byte[] bytes){
        try(var in=new DataInputStream(new ByteArrayInputStream(bytes))){var t=NbtIo.read(in);if(t==null||in.available()!=0)throw new IllegalArgumentException("invalid persistent grid payload");return t;}
        catch(IOException ex){throw new IllegalArgumentException("decode persistent grid",ex);}
    }
    private static void save(Dimension d,Record r){d.data.update(r.id,encode(r.token,r.state,r.wasDetached));}
    private static boolean server(IedElectricBlockEntity e){return ENABLED&&e.getLevel() instanceof ServerLevel l&&l.getServer().isSameThread();}
    public static void resume(IedElectricBlockEntity e){
        if(!server(e))return;var l=(ServerLevel)e.getLevel();var type=type(e);if(type==null)return;
        var d=dimension(l);if(d.data.quarantined())return;
        long pos=e.getBlockPos().asLong();var token=token(e);var r=d.records.get(pos);
        if(r!=null&&(!r.token.equals(token)||!r.type.equals(type))){
            discard(l,d,r);r=null;
        }
        if(r==null){
            // A rejected saved entry must not be silently reused as a new generation.
            if(d.data.snapshot().entries().stream().anyMatch(x->x.id().position()==pos))return;
            var state=capture(e,null);int terminals=PersistentGridDevice.terminals(type);var entry=d.data.place(pos,type,terminals,encode(token,state,false));
            r=new Record(entry.id(),type,token,terminals,state,false);d.records.put(pos,r);
            WorldTopologyRuntime.changed(l);
            e.setChanged();
        }
        if(r.lease!=null)return;
        if(r.device!=null){
            boolean useRemote=r.wasDetached||r.connected;
            r.state=r.device.snapshot();disconnect(l,r);r.device=null;
            if(useRemote){restore(e,r.state);e.setChanged();}
        }else if(r.state.getBoolean("IEDStructureInvalidated")){restore(e,r.state);e.setChanged();}
        r.fromDisk=false;r.eligible=false;r.wasDetached=false;r.lease=d.data.attach(r.id,type,r.terminals);r.state=capture(e,r.state);r.cachedFootprint=null;save(d,r);
    }
    public static void pause(IedElectricBlockEntity e){
        if(!server(e))return;var l=(ServerLevel)e.getLevel();var type=type(e);if(type==null)return;
        var d=dimension(l);var r=d.records.get(e.getBlockPos().asLong());
        if(r==null||r.lease==null||!r.token.equals(token(e)))return;
        try{
            r.state=capture(e,r.state);r.cachedFootprint=null;
            d.data.detach(r.lease);r.lease=null;r.wasDetached=true;
            r.device=r.verified()?PersistentGridDevice.create(r.type,r.state):null;
            r.eligible=r.device!=null;save(d,r);
        }catch(IllegalArgumentException ex){
            discard(l,d,r);
        }
    }
    public static void checkpointLoaded(IedElectricBlockEntity e){
        if(!server(e)||NativeAuthorityRuntime.suppressed(e.getLevel()))return;var l=(ServerLevel)e.getLevel();if(type(e)==null)return;
        var d=DIMENSIONS.get(l);if(d==null)return;var r=d.records.get(e.getBlockPos().asLong());
        if(r==null||r.lease==null||!r.token.equals(token(e)))return;
        // Only record a loaded view. A detached snapshot is never overwritten by stale chunk NBT.
        if(l.getGameTime()%20==0){r.state=capture(e,r.state);r.cachedFootprint=null;save(d,r);}
    }
    public static void removed(IedElectricBlockEntity e){
        if(!server(e)||type(e)==null)return;var l=(ServerLevel)e.getLevel();var d=DIMENSIONS.get(l);if(d==null)return;
        var r=d.records.get(e.getBlockPos().asLong());if(r!=null&&r.token.equals(token(e)))discard(l,d,r);
    }
    private static void disconnect(ServerLevel l,Record r){
        if(r.device!=null&&r.connected){
            var g=GlobalElectricNetworks.getWorldNetworks(l);
            r.device.unbind();r.connected=false;
            for(int i=0;i<r.terminals;i++){var node=g.globalExternalNodes.get(r.endpoint(i));if(node!=null)g.scheduleIslandDiscovery(node.getNetwork());}
        }
    }
    private static void discard(ServerLevel l,Dimension d,Record r){
        disconnect(l,r);r.device=null;r.eligible=false;
        if(r.lease!=null)d.data.remove(r.lease);else d.data.removeDetached(r.id);
        d.records.remove(r.id.position(),r);
        WorldTopologyRuntime.changed(l);
    }
    public static boolean detachedTerminal(Level world,IWireEndpoint endpoint){
        if(!ENABLED||!(world instanceof ServerLevel l)||!l.getServer().isSameThread()||!(endpoint instanceof BlockWireEndpoint b)||b.getTerminal()<0)return false;
        var d=dimension(l);if(d.data.quarantined())return false;var r=d.records.get(b.getPos().asLong());
        return r!=null&&b.getTerminal()<r.terminals&&r.lease==null&&r.eligible&&r.device!=null;
    }
    /** Loaded section destruction invalidates an unloaded master immediately. */
    static void sectionRemoved(Level world,BlockPos master,BlockPos section){
        if(!ENABLED||!(world instanceof ServerLevel l))return;
        var d=DIMENSIONS.get(l);if(d==null)return;
        var r=d.records.get(master.asLong());if(r!=null&&r.lease==null&&r.verified()&&r.footprint().contains(section.asLong()))invalidate(l,d,r);
    }
    static boolean structureReady(IedElectricBlockEntity e,boolean nativeComplete){
        if(nativeComplete||!server(e))return nativeComplete;
        var l=(ServerLevel)e.getLevel();var d=DIMENSIONS.get(l);if(d==null)return false;var r=d.records.get(e.getBlockPos().asLong());
        return r!=null&&r.token.equals(token(e))&&r.verified()&&r.footprint().verify(l)==PersistentGridFootprint.Status.UNLOADED;
    }
    private static void invalidate(ServerLevel l,Dimension d,Record r){
        if(r.device!=null){r.state=r.device.snapshot();disconnect(l,r);r.device=null;}
        r.eligible=false;r.state.putBoolean("IEDStructureInvalidated",true);r.state.putBoolean("IEDFootprintVerified",false);
        if(r.state.contains("IEDTesla",10)){var t=r.state.getCompound("IEDTesla");t.putBoolean("formed",false);t.putBoolean("enabled",false);}
        if(r.state.contains("IEDDevice",10)){var t=r.state.getCompound("IEDDevice");t.putBoolean("failed",true);t.putDouble("damage",1);}
        if(r.state.contains("IEDBattery",10)){var t=r.state.getCompound("IEDBattery");t.putBoolean("failed",true);t.putBoolean("isolated",true);t.putDouble("damage",1);t.putString("fault","STRUCTURE INVALIDATED");}
        if(r.state.contains("IEDGrid",10)){var t=r.state.getCompound("IEDGrid");t.putBoolean("failed",true);t.putBoolean("tripped",true);t.putBoolean("closed",false);}
        if(r.state.contains("IEDPhase",10)){var t=r.state.getCompound("IEDPhase");t.putBoolean("enabled",false);t.putBoolean("tripped",true);t.putBoolean("cabinetReady",false);t.putString("tripCause","STRUCTURE INVALIDATED");}
        if(r.state.contains("IEDTransformer",10)){var t=r.state.getCompound("IEDTransformer");t.putBoolean("formed",false);t.remove("IEDFootprint");t.remove("dynamics");t.remove("w");}
        if(r.state.contains("IEDConverter",10)){var t=r.state.getCompound("IEDConverter");t.putBoolean("fault",true);t.putBoolean("enabled",false);t.putBoolean("formed",false);t.putString("faultCode","STRUCTURE INVALIDATED");}
        if(r.state.contains("IEDProtection",10)){var t=r.state.getCompound("IEDProtection");t.putBoolean("requested",false);t.putBoolean("tripped",true);t.putBoolean("cabinetReady",false);t.putString("cause","STRUCTURE INVALIDATED");}
        save(d,r);
    }
    /** Runs before Power Grid's native topology discovery / solve. */
    public static void beforeSolve(WorldNetworks graph){
        if(!ENABLED||!(graph.world instanceof ServerLevel l)||!l.getServer().isSameThread())return;
        var d=dimension(l);d.replayDue=false;if(d.data.quarantined())return;
        d.apiGraph=graph; // Observe the existing graph; never create a graph for an API query.
        // Restore all placeholders before tracing any line. Disk snapshots in loaded chunks
        // wait for their block view; verified snapshots in unloaded chunks may resume.
        var ready=new ArrayList<Record>();
        for(var r:d.records.values()){
            if(r.lease!=null||!r.eligible||r.device==null)continue;
            if(r.footprint().verify(l)==PersistentGridFootprint.Status.BROKEN){invalidate(l,d,r);continue;}
            if(r.connected)continue;
            // A loaded chunk is not necessarily ticking. A disk record can use an
            // already verified, paused holder, but must never compete with a live circuit.
            if(l.hasChunkAt(r.pos())){
                if(r.fromDisk){
                    if(!(l.getBlockEntity(r.pos()) instanceof IedElectricBlockEntity e)
                        ||!r.type.equals(type(e))||!r.token.equals(token(e)))continue;
                    var behaviour=r.endpoint(0).getElectricBehaviour(l);
                    if(behaviour==null||!behaviour.isPaused())continue;
                }else if(!graph.globalExternalNodes.containsKey(r.endpoint(0)))continue;
            }
            for(int i=0;i<r.terminals;i++)graph.holderOrPlaceholderNode(r.endpoint(i));ready.add(r);
        }
        var attached=new ArrayList<Record>();
        for(var r:ready){
            // Merge solver ownership (not an electrical short) for the component's terminals.
            org.patryk3211.powergrid.electricity.sim.ElectricalNetwork network=null;
            var first=graph.globalExternalNodes.get(r.endpoint(0));
            if(first==null)continue;
            for(int i=1;i<r.terminals;i++){
                var next=graph.globalExternalNodes.get(r.endpoint(i));
                if(next==null){network=null;break;}
                network=graph.prepareForConnection(first,next);if(network==null)break;
            }
            if(network==null)continue;
            var nodes=new OwnedFloatingNode[r.terminals];
            boolean valid=true;for(int i=0;i<r.terminals;i++){nodes[i]=graph.globalExternalNodes.get(r.endpoint(i));if(nodes[i]==null||nodes[i].getNetwork()!=network){valid=false;break;}}
            if(!valid)continue;
            try{r.device.bind(network,nodes);}catch(RuntimeException ex){LOG.error("IED failed to bind {} at {}",r.type,r.pos(),ex);invalidate(l,d,r);continue;}
            boolean restored=r.fromDisk;r.connected=true;r.wasDetached=true;r.fromDisk=false;save(d,r);attached.add(r);
            if(restored){graph.setDirty();LOG.info("IED restored remote {} at {} with {} terminals",r.type,r.pos(),r.terminals);}
        }
        // All remote circuit branches must exist before any saved line is resolved.
        for(var r:attached)resolve(graph,r);
        // Native chunk/entity initialization can straddle the first ticks. Re-run native
        // line discovery over restored holders on a bounded startup schedule, never force-load.
        if(d.replayPending&&l.getGameTime()>=d.nextReplay){
            d.replayDue=true;
            for(var r:d.records.values())if(r.connected&&r.lease==null)resolve(graph,r);
            if(++d.replayPass>=8){d.replayPending=false;LOG.info("IED grid startup replay complete: {} remote devices connected",d.records.values().stream().filter(r->r.connected).count());}
            else d.nextReplay=l.getGameTime()+20L;
        }
    }
    /** Consume one startup replay window after all eligible device branches have been bound. */
    public static Set<IWireEndpoint> startupReplayAnchors(WorldNetworks graph){
        if(!ENABLED||!(graph.world instanceof ServerLevel l)||!l.getServer().isSameThread())return Set.of();
        var d=DIMENSIONS.get(l);
        if(d==null||!d.replayDue||d.data.quarantined())return Set.of();
        d.replayDue=false;
        var anchors=new HashSet<IWireEndpoint>();
        for(var r:d.records.values())if(r.connected&&r.lease==null&&r.eligible){
            for(int i=0;i<r.terminals;i++){
                var ep=r.endpoint(i);var node=graph.globalExternalNodes.get(ep);
                if(node!=null&&node.getNetwork()!=null)anchors.add(ep);
            }
        }
        return anchors;
    }
    private static void resolve(WorldNetworks graph,Record r){
        for(int i=0;i<r.terminals;i++){
            var node=graph.globalExternalNodes.get(r.endpoint(i));
            if(node!=null)graph.nodeHolderAdded(node,true);
        }
    }
    @SubscribeEvent public static void levelTick(TickEvent.LevelTickEvent ev){
        if(!ENABLED||!(ev.level instanceof ServerLevel l)||!l.getServer().isSameThread())return;
        if(NativeAuthorityRuntime.suppressed(l))return;
        if(ev.phase==TickEvent.Phase.START){
            var d=dimension(l);if(!d.records.isEmpty())GlobalElectricNetworks.getWorldNetworks(l);
            return;
        }
        var d=DIMENSIONS.get(l);if(d==null)return;
        for(var r:d.records.values())if(r.device!=null&&r.lease==null&&r.connected){
            r.device.endTick(l.getGameTime());r.state=r.device.snapshot();save(d,r);
            if(r.device instanceof PersistentGridSeriesDevice g&&g.pilotTripped()){
                var tag=r.state.getCompound("IEDGrid");if(tag.contains("pilotTarget"))remoteTrip(l,BlockPos.of(tag.getLong("pilotTarget")));
            }
        }
    }
    static void remoteTrip(ServerLevel level,BlockPos pos){
        if(!ENABLED)return;
        if(level.hasChunkAt(pos)&&level.getBlockEntity(pos) instanceof GridEntity g){g.remoteTrip();return;}
        var d=DIMENSIONS.get(level);if(d==null)return;var r=d.records.get(pos.asLong());
        if(r!=null&&r.device instanceof PersistentGridSeriesDevice g&&g.kind.breaker()){g.trip();r.state=g.snapshot();save(d,r);}
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void levelLoad(LevelEvent.Load ev){
        if(ENABLED&&ev.getLevel() instanceof ServerLevel l&&l.getServer().isSameThread())dimension(l);
    }
    @SubscribeEvent public static void levelUnload(LevelEvent.Unload ev){if(ev.getLevel() instanceof ServerLevel l)DIMENSIONS.remove(l);}
}
