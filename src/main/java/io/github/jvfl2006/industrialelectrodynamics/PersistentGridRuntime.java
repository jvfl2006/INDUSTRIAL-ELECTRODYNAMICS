package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.persistence.*;
import java.io.*;
import java.util.*;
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
import org.patryk3211.powergrid.electricity.base.ElectricBlockEntity;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import org.patryk3211.powergrid.electricity.wire.IWireEndpoint;
import org.patryk3211.powergrid.electricity.sim.node.OwnedFloatingNode;

/** Experimental detached two-terminal devices. All ownership changes occur on the server thread.
 * No chunk ticket, no retained BlockEntity, no secondary electrical solver.
 * Opt-in until real Forge world lifecycle tests pass (-Died.persistentGrid=true).
 */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class PersistentGridRuntime {
    private static final boolean ENABLED=Boolean.getBoolean("ied.persistentGrid");
    private static final Map<ServerLevel,Dimension> DIMENSIONS=new IdentityHashMap<>();
    private PersistentGridRuntime(){}
    public static boolean enabled(){return ENABLED;}
    private static final class Record {
        final ComponentCatalog.Id id;final String type;final UUID token;
        CompoundTag state;ComponentCatalog.Lease lease;PersistentGridDevice device;
        boolean wasDetached,eligible,connected;
        Record(ComponentCatalog.Id id,String type,UUID token,CompoundTag state,boolean detached){this.id=id;this.type=type;this.token=token;this.state=state;wasDetached=detached;eligible=detached;}
        BlockPos pos(){return BlockPos.of(id.position());}
        BlockWireEndpoint endpoint(int i){return new BlockWireEndpoint(pos(),i);}
    }
    private static final class Dimension {
        final ComponentCatalogSavedData data;final Map<Long,Record> records=new HashMap<>();
        Dimension(ServerLevel level){
            data=ComponentCatalogSavedData.open(level);
            if(data.quarantined())return;
            for(var e:data.snapshot().entries()){
                try{
                    var t=decode(e.state());
                    if(e.terminals()!=2||!t.hasUUID("Token")||!t.contains("State",10))throw new IllegalArgumentException("invalid detached record");
                    var r=new Record(e.id(),e.type(),t.getUUID("Token"),t.getCompound("State"),t.getBoolean("Detached"));
                    if(r.wasDetached)r.device=PersistentGridDevice.create(r.type,r.state);
                    records.put(e.id().position(),r);
                }catch(IllegalArgumentException ex){ /* Invalid record remains on disk but never energizes. */ }
            }
        }
    }
    private static Dimension dimension(ServerLevel l){return DIMENSIONS.computeIfAbsent(l,Dimension::new);}
    private static String type(ElectricBlockEntity e){
        if(e instanceof ProgrammableSourceEntity)return "source";
        if(e instanceof LabDeviceEntity d){
            var k=d.deviceKind();
            // Multi-cell master/section invalidation is not implemented in this increment.
            var layout=LargeEquipmentAssembly.layout(e.getBlockState());
            if(layout!=null&&layout.cells()>1)return null;
            if(k.resistive()||k.passive()||k==LabKind.BATTERY_TEST)return k.name();
        }
        return null;
    }
    private static UUID token(ElectricBlockEntity e){return e instanceof ProgrammableSourceEntity s?s.persistentGridToken():((LabDeviceEntity)e).persistentGridToken();}
    private static CompoundTag capture(ElectricBlockEntity e){var t=new CompoundTag();if(e instanceof ProgrammableSourceEntity s)s.writeSourceState(t);else ((LabDeviceEntity)e).writeDeviceState(t);return t;}
    private static void restore(ElectricBlockEntity e,CompoundTag t){if(e instanceof ProgrammableSourceEntity s)s.readSourceState(t);else ((LabDeviceEntity)e).readDeviceState(t,false);}
    private static byte[] encode(UUID token,CompoundTag state,boolean detached){
        var root=new CompoundTag();root.putUUID("Token",token);root.put("State",state.copy());root.putBoolean("Detached",detached);
        try{var b=new ByteArrayOutputStream();try(var out=new DataOutputStream(b)){NbtIo.write(root,out);}return b.toByteArray();}
        catch(IOException ex){throw new IllegalStateException("encode persistent grid",ex);}
    }
    private static CompoundTag decode(byte[] bytes){
        try(var in=new DataInputStream(new ByteArrayInputStream(bytes))){var t=NbtIo.read(in);if(t==null||in.available()!=0)throw new IllegalArgumentException("invalid persistent grid payload");return t;}
        catch(IOException ex){throw new IllegalArgumentException("decode persistent grid",ex);}
    }
    private static void save(Dimension d,Record r){d.data.update(r.id,encode(r.token,r.state,r.wasDetached));}
    private static boolean server(ElectricBlockEntity e){return ENABLED&&e.getLevel() instanceof ServerLevel l&&l.getServer().isSameThread();}
    public static void resume(ElectricBlockEntity e){
        if(!server(e))return;var l=(ServerLevel)e.getLevel();var type=type(e);if(type==null)return;
        var d=dimension(l);if(d.data.quarantined())return;
        long pos=e.getBlockPos().asLong();var token=token(e);var r=d.records.get(pos);
        if(r!=null&&(!r.token.equals(token)||!r.type.equals(type))){
            discard(l,d,r);r=null;
        }
        if(r==null){
            // A rejected saved entry must not be silently reused as a new generation.
            if(d.data.snapshot().entries().stream().anyMatch(x->x.id().position()==pos))return;
            var state=capture(e);var entry=d.data.place(pos,type,2,encode(token,state,false));
            r=new Record(entry.id(),type,token,state,false);d.records.put(pos,r);
            e.setChanged();
        }
        if(r.lease!=null)return;
        if(r.device!=null){
            r.state=r.device.snapshot();disconnect(l,r);r.device=null;
            restore(e,r.state);e.setChanged();
        }
        r.eligible=false;r.wasDetached=false;r.lease=d.data.attach(r.id,type,2);r.state=capture(e);save(d,r);
    }
    public static void pause(ElectricBlockEntity e){
        if(!server(e))return;var l=(ServerLevel)e.getLevel();var type=type(e);if(type==null)return;
        var d=dimension(l);var r=d.records.get(e.getBlockPos().asLong());
        if(r==null||r.lease==null||!r.token.equals(token(e)))return;
        try{
            r.state=capture(e);var device=PersistentGridDevice.create(r.type,r.state);
            d.data.detach(r.lease);r.lease=null;r.device=device;r.eligible=true;r.wasDetached=true;save(d,r);
        }catch(IllegalArgumentException ex){
            discard(l,d,r);
        }
    }
    public static void checkpointLoaded(ElectricBlockEntity e){
        if(!server(e))return;var l=(ServerLevel)e.getLevel();if(type(e)==null)return;
        var d=DIMENSIONS.get(l);if(d==null)return;var r=d.records.get(e.getBlockPos().asLong());
        if(r==null||r.lease==null||!r.token.equals(token(e)))return;
        // Only record a loaded view. A detached snapshot is never overwritten by stale chunk NBT.
        if(l.getGameTime()%20==0){r.state=capture(e);save(d,r);}
    }
    public static void removed(ElectricBlockEntity e){
        if(!server(e)||type(e)==null)return;var l=(ServerLevel)e.getLevel();var d=DIMENSIONS.get(l);if(d==null)return;
        var r=d.records.get(e.getBlockPos().asLong());if(r!=null&&r.token.equals(token(e)))discard(l,d,r);
    }
    private static void disconnect(ServerLevel l,Record r){
        if(r.device!=null&&r.connected){
            var g=GlobalElectricNetworks.getWorldNetworks(l);
            var a=g.globalExternalNodes.get(r.endpoint(0));var b=g.globalExternalNodes.get(r.endpoint(1));
            r.device.unbind();r.connected=false;
            if(a!=null)g.scheduleIslandDiscovery(a.getNetwork());if(b!=null)g.scheduleIslandDiscovery(b.getNetwork());
        }
    }
    private static void discard(ServerLevel l,Dimension d,Record r){
        disconnect(l,r);r.device=null;r.eligible=false;
        if(r.lease!=null)d.data.remove(r.lease);else d.data.removeDetached(r.id);
        d.records.remove(r.id.position(),r);
    }
    public static boolean detachedTerminal(Level world,IWireEndpoint endpoint){
        if(!ENABLED||!(world instanceof ServerLevel l)||!(endpoint instanceof BlockWireEndpoint b)||b.getTerminal()<0||b.getTerminal()>1)return false;
        var d=DIMENSIONS.get(l);if(d==null)return false;var r=d.records.get(b.getPos().asLong());
        return r!=null&&r.lease==null&&r.eligible&&r.device!=null;
    }
    /** Runs before Power Grid's native topology discovery / solve. */
    public static void beforeSolve(WorldNetworks graph){
        if(!ENABLED||!(graph.world instanceof ServerLevel l)||!l.getServer().isSameThread())return;
        var d=dimension(l);if(d.data.quarantined())return;
        // Restore all placeholders before tracing any line. Restored loaded snapshots are not
        // energized until a verified block view attaches; only previously detached snapshots resume.
        var ready=new ArrayList<Record>();
        for(var r:d.records.values()){
            if(r.lease!=null||r.connected||!r.eligible||r.device==null)continue;
            // A saved detached record with a currently loaded chunk must await block initialization.
            // A normal runtime pause may be in a loaded but non-ticking chunk (nodes already exist).
            if(l.hasChunkAt(r.pos())&&!graph.globalExternalNodes.containsKey(r.endpoint(0)))continue;
            graph.holderOrPlaceholderNode(r.endpoint(0));graph.holderOrPlaceholderNode(r.endpoint(1));ready.add(r);
        }
        for(var r:ready){
            var a=graph.globalExternalNodes.get(r.endpoint(0));var b=graph.globalExternalNodes.get(r.endpoint(1));
            if(a==null||b==null)continue;
            // Put the detached component in the real graph before line optimization can treat a
            // component terminal as a passive through-junction.
            var network=graph.prepareForConnection(r.endpoint(0),r.endpoint(1));
            if(network==null)continue;
            r.device.bind(network,a,b);r.connected=true;
            graph.nodeHolderAdded(a,true);graph.nodeHolderAdded(b,true);
        }
    }
    @SubscribeEvent public static void levelTick(TickEvent.LevelTickEvent ev){
        if(!ENABLED||!(ev.level instanceof ServerLevel l)||!l.getServer().isSameThread())return;
        if(ev.phase==TickEvent.Phase.START){
            var d=dimension(l);if(!d.records.isEmpty())GlobalElectricNetworks.getWorldNetworks(l);
            return;
        }
        var d=DIMENSIONS.get(l);if(d==null)return;
        for(var r:d.records.values())if(r.device!=null&&r.lease==null){
            r.device.endTick(l.getGameTime());r.state=r.device.snapshot();save(d,r);
        }
    }
    @SubscribeEvent public static void levelUnload(LevelEvent.Unload ev){if(ev.getLevel() instanceof ServerLevel l)DIMENSIONS.remove(l);}
}
