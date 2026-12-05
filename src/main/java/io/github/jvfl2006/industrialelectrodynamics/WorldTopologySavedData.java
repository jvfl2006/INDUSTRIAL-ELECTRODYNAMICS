package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * IED-owned durable structural catalogue for the real world. Contains no solver,
 * BlockEntity, native wire object or active electrical simulation. The legacy adapter feeds
 * complete observations until ownership of physical equipment is transferred.
 * Never use this checkpoint alone as authorization to activate a second solver.
 */
final class WorldTopologySavedData extends SavedData {
    static final String KEY="ied_world_topology_v1";
    record Device(UUID id,long pos,String kind,int terminals) {
        Device {Objects.requireNonNull(id);Objects.requireNonNull(kind);
            if(terminals<1||terminals>32)throw new IllegalArgumentException("terminal count");}
    }
    record Endpoint(long pos,int terminal) {
        Endpoint {if(terminal<0)throw new IllegalArgumentException("terminal index");}
    }
    // Unknown/non-block endpoints are retained as null, never silently dropped.
    record Cable(UUID id,Endpoint a,Endpoint b,PhysicalCableSnapshot physical) {
        Cable(UUID id,Endpoint a,Endpoint b){this(id,a,b,null);}
        Cable {Objects.requireNonNull(id);if(physical!=null&&!id.equals(physical.id()))throw new IllegalArgumentException("cable physical identity");}
    }
    record Graph(Map<Long,Device> devices,Map<UUID,Cable> cables,int unidentifiedParts){
        Graph {
            devices=Map.copyOf(devices);cables=Map.copyOf(cables);
            if(unidentifiedParts<0)throw new IllegalArgumentException("unidentified parts");
        }
        int unresolvedEndpoints(){
            int count=0;for(var c:cables.values()){
                if(!resolves(c.a()))count++;
                if(!resolves(c.b()))count++;
            }return count;
        }
        private boolean resolves(Endpoint e){
            if(e==null)return false;
            var d=devices.get(e.pos());return d!=null&&e.terminal()<d.terminals();
        }
    }
    private Graph graph=new Graph(Map.of(),Map.of(),0);
    private long revision;
    private CompoundTag rejected;
    private Map<Long,List<UUID>> adjacency=Map.of();
    static WorldTopologySavedData open(ServerLevel level){
        if(!level.getServer().isSameThread())throw new IllegalStateException("server thread required");
        return level.getDataStorage().computeIfAbsent(WorldTopologySavedData::load,WorldTopologySavedData::new,KEY);
    }
    boolean quarantined(){return rejected!=null;}
    Graph graph(){if(quarantined())throw new IllegalStateException("IED topology checkpoint quarantined");return graph;}
    long revision(){graph();return revision;}
    List<UUID> cablesAt(long pos){graph();return adjacency.getOrDefault(pos,List.of());}
    private void install(Graph next){
        var index=new HashMap<Long,List<UUID>>();
        for(var c:next.cables().values()){
            if(c.a()!=null)index.computeIfAbsent(c.a().pos(),k->new ArrayList<>()).add(c.id());
            if(c.b()!=null&&(c.a()==null||c.a().pos()!=c.b().pos()))
                index.computeIfAbsent(c.b().pos(),k->new ArrayList<>()).add(c.id());
        }
        index.replaceAll((pos,ids)->ids.stream().sorted().toList());
        adjacency=Map.copyOf(index);graph=next;
    }
    /** Replace from a full observation, not from entity load/unload notifications. */
    boolean reconcile(Collection<Device> devices,Collection<Cable> cables,int unidentified){
        graph();
        var nextDevices=new HashMap<Long,Device>();var ids=new HashSet<UUID>();
        var nextCables=new HashMap<UUID,Cable>();
        for(var d:devices)if(nextDevices.putIfAbsent(d.pos(),d)!=null||!ids.add(d.id()))
            throw new IllegalArgumentException("duplicate device identity/position");
        for(var c:cables)if(nextCables.putIfAbsent(c.id(),c)!=null)
            throw new IllegalArgumentException("duplicate cable identity");
        var next=new Graph(nextDevices,nextCables,unidentified);
        if(next.equals(graph))return false;
        long nextRevision=Math.incrementExact(revision);
        install(next);revision=nextRevision;setDirty();return true;
    }
    private static void writeEndpoint(CompoundTag tag,String key,Endpoint e){
        if(e==null)return;
        var t=new CompoundTag();t.putLong("Pos",e.pos());t.putInt("Terminal",e.terminal());tag.put(key,t);
    }
    private static Endpoint readEndpoint(CompoundTag tag,String key){
        if(!tag.contains(key))return null;
        if(!tag.contains(key,Tag.TAG_COMPOUND))throw new IllegalArgumentException("endpoint");
        var t=tag.getCompound(key);
        if(!t.contains("Pos",Tag.TAG_LONG)||!t.contains("Terminal",Tag.TAG_INT))
            throw new IllegalArgumentException("endpoint fields");
        return new Endpoint(t.getLong("Pos"),t.getInt("Terminal"));
    }
    @Override public CompoundTag save(CompoundTag ignored){
        if(quarantined())return rejected.copy();
        var out=new CompoundTag();out.putInt("Schema",2);out.putLong("Revision",revision);
        out.putInt("UnidentifiedParts",graph.unidentifiedParts());
        var ds=new ListTag();
        graph.devices().values().stream().sorted(Comparator.comparingLong(Device::pos)).forEach(d->{
            var t=new CompoundTag();t.putUUID("Id",d.id());t.putLong("Pos",d.pos());t.putString("Kind",d.kind());
            t.putInt("Terminals",d.terminals());ds.add(t);
        });out.put("Devices",ds);
        var cs=new ListTag();
        graph.cables().values().stream().sorted(Comparator.comparing(Cable::id)).forEach(c->{
            var t=new CompoundTag();t.putUUID("Id",c.id());writeEndpoint(t,"A",c.a());writeEndpoint(t,"B",c.b());if(c.physical()!=null)t.put("Physical",c.physical().save());cs.add(t);
        });out.put("Cables",cs);return out;
    }
    static WorldTopologySavedData load(CompoundTag tag){
        var data=new WorldTopologySavedData();
        try{
            if(!tag.contains("Schema",Tag.TAG_INT)||(tag.getInt("Schema")!=1&&tag.getInt("Schema")!=2)
                ||!tag.contains("Revision",Tag.TAG_LONG)||tag.getLong("Revision")<0
                ||!tag.contains("UnidentifiedParts",Tag.TAG_INT)
                ||!(tag.get("Devices") instanceof ListTag ds)||!(tag.get("Cables") instanceof ListTag cs))
                throw new IllegalArgumentException("invalid topology checkpoint");
            var devices=new ArrayList<Device>();var cables=new ArrayList<Cable>();
            for(var e:ds){
                if(!(e instanceof CompoundTag d)||!d.hasUUID("Id")||!d.contains("Pos",Tag.TAG_LONG)
                    ||!d.contains("Kind",Tag.TAG_STRING)||!d.contains("Terminals",Tag.TAG_INT))
                    throw new IllegalArgumentException("device checkpoint");
                devices.add(new Device(d.getUUID("Id"),d.getLong("Pos"),d.getString("Kind"),d.getInt("Terminals")));
            }
            for(var e:cs){
                if(!(e instanceof CompoundTag c)||!c.hasUUID("Id"))throw new IllegalArgumentException("cable checkpoint");
                if(c.contains("Physical")&&!c.contains("Physical",Tag.TAG_COMPOUND))throw new IllegalArgumentException("physical payload");
                cables.add(new Cable(c.getUUID("Id"),readEndpoint(c,"A"),readEndpoint(c,"B"),
                    c.contains("Physical")?PhysicalCableSnapshot.load(c.getCompound("Physical")):null));
            }
            data.reconcile(devices,cables,tag.getInt("UnidentifiedParts"));
            data.revision=tag.getLong("Revision");data.setDirty(false);return data;
        }catch(RuntimeException ex){
            data.rejected=tag.copy();data.setDirty(false);return data;
        }
    }
}
