package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import io.github.jvfl2006.industrialelectrodynamics.visual.CableVisual;

/** Immutable copied world catalogue inputs; never holds native circuit objects. */
final class EmbeddedWorldSnapshot {
    static final int MAX_DEVICES=128,MAX_CABLES=256;
    record Endpoint(long pos,int terminal,UUID junction,net.minecraft.world.phys.Vec3 point) {
        Endpoint(long pos,int terminal){this(pos,terminal,null,null);}
        Endpoint {
            if(junction==null){if(point!=null)throw new IllegalArgumentException("block endpoint has junction point");}
            else if(terminal!=0||point==null||NativeCableJunction.device(junction,point).position()!=pos)throw new IllegalArgumentException("invalid junction endpoint");
        }
        CableSavedState.Endpoint installation(){return new CableSavedState.Endpoint(net.minecraft.core.BlockPos.of(pos),terminal,junction);}
        boolean matches(CableSavedState.Endpoint other){return other!=null&&installation().equals(other);}
        UUID device(Map<Long,UUID> positions){return junction!=null?junction:positions.get(pos);}
    }
    static UUID openEndId(UUID cable,int side){
        if(side<0||side>1)throw new IllegalArgumentException("open end side");
        return UUID.nameUUIDFromBytes(("IED:PG:open:"+cable+":"+side).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
    static Map<UUID,EmbeddedPermanentGrid.Device> junctions(Collection<Part> parts){
        var nodes=new LinkedHashMap<UUID,EmbeddedPermanentGrid.Device>();
        for(var p:parts)for(var e:new Endpoint[]{p.a(),p.b()})if(e!=null&&e.junction()!=null){
            var d=NativeCableJunction.device(e.junction(),e.point());var old=nodes.putIfAbsent(d.id(),d);
            if(old!=null&&!old.equals(d))throw new IllegalArgumentException("conflicting junction identity "+d.id());
        }
        return Map.copyOf(nodes);
    }
    record Part(UUID id,Endpoint a,Endpoint b,double resistance,boolean supported,io.github.jvfl2006.industrialelectrodynamics.physics.RemoteCableThermal.State thermal,CableVisual visual,CableSavedState installation) {
        Part(UUID id,Endpoint a,Endpoint b,double resistance,boolean supported,io.github.jvfl2006.industrialelectrodynamics.physics.RemoteCableThermal.State thermal,CableVisual visual){this(id,a,b,resistance,supported,thermal,visual,null);}
        Part(UUID id,Endpoint a,Endpoint b,double resistance,boolean supported,io.github.jvfl2006.industrialelectrodynamics.physics.RemoteCableThermal.State thermal){this(id,a,b,resistance,supported,thermal,null);}
        Part(UUID id,Endpoint a,Endpoint b,double resistance,boolean supported){this(id,a,b,resistance,supported,null);}
    }
    record Entry(UUID token,long pos,String type,CompoundTag state,boolean verified,boolean resident) {
        Entry {state=state.copy();}
        @Override public CompoundTag state(){return state.copy();}
    }
    record Capture(EmbeddedPermanentGrid grid,Map<Long,UUID> positions,Map<UUID,Part> parts) implements AutoCloseable {
        Capture {positions=Map.copyOf(positions);parts=Map.copyOf(parts);}
        @Override public void close(){grid.close();}
    }
    private EmbeddedWorldSnapshot(){}
    private static void attachCable(EmbeddedPermanentGrid grid,Part p){
        var physical=new PhysicalCableSnapshot(p.id(),p.resistance(),p.thermal(),p.visual());grid.attachPhysical(physical);
        if(p.installation()!=null)grid.attachInstallation(new NativeCableViewState(p.id(),p.installation(),grid.physicalCable(p.id()).orElseThrow()));
    }
    static Part withInstallation(Part p,CompoundTag saved){
        if(saved==null||p.id()==null||p.a()==null||p.b()==null||p.visual()==null||p.thermal()==null)return p;
        try{
            var i=CableSavedState.read(saved);
            boolean forward=p.a().matches(i.a())&&p.b().matches(i.b());
            boolean reverse=p.b().matches(i.a())&&p.a().matches(i.b());
            if(!forward&&!reverse)return p;
            var a=forward?p.a():p.b();var b=forward?p.b():p.a();
            var v=p.visual();
            if(!Objects.equals(i.pointA(),v.a())||!Objects.equals(i.pointB(),v.b()))return p;
            var state=new NativeCableViewState(p.id(),i,new PhysicalCableSnapshot(p.id(),p.resistance(),p.thermal(),v)).withPhysical(new PhysicalCableSnapshot(p.id(),p.resistance(),p.thermal(),v));
            // Preserve the actual entity endpoint order (clamp orientation), even if the optimized legacy part was flipped.
            return new Part(p.id(),a,b,p.resistance(),p.supported(),p.thermal(),v,state.installation());
        }catch(RuntimeException invalid){return p;}
    }
    /** Prepare the whole dimension as a single candidate; never activate or
     * tick it alongside the live backend. All catalogue entries, even isolated
     * equipment, and every physical line part must survive the preflight. */
    static Capture buildAll(Collection<Entry> catalog,Collection<Part> physical){
        var audit=EmbeddedTopologyAudit.inspect(catalog,physical);
        if(audit.problems()!=0)throw new IllegalArgumentException(audit.summary());
        var positions=new LinkedHashMap<Long,UUID>();var parts=new LinkedHashMap<UUID,Part>();
        var devices=new ArrayList<EmbeddedPermanentGrid.Device>();var cables=new ArrayList<EmbeddedPermanentGrid.Cable>();
        for(var e:catalog){
            positions.put(e.pos(),e.token());
            devices.add(new EmbeddedPermanentGrid.Device(e.token(),e.pos(),e.type(),e.state()));
        }
        devices.addAll(junctions(physical).values());
        for(var p:physical){
            parts.put(p.id(),p);
            cables.add(new EmbeddedPermanentGrid.Cable(p.id(),
                new EmbeddedPermanentGrid.Terminal(p.a().device(positions),p.a().terminal()),
                new EmbeddedPermanentGrid.Terminal(p.b().device(positions),p.b().terminal()),p.resistance()));
        }
        var grid=new EmbeddedPermanentGrid();
        try{
            grid.importAll(devices,cables);
            for(var p:physical)attachCable(grid,p);
            for(var e:catalog)grid.viewPresent(e.token(),e.resident());
            return new Capture(grid,positions,parts);
        }catch(RuntimeException|LinkageError ex){grid.close();throw ex;}
    }
    /** Include the whole cable-connected component; never silently truncate or
     * substitute an unknown device or external wire endpoint. */
    static Capture build(long seed,Collection<Entry> catalog,Collection<Part> physical){
        if(!junctions(physical).isEmpty())throw new IllegalArgumentException("junction graph requires full-dimension checkpoint capture");
        var entries=new HashMap<Long,Entry>();
        for(var e:catalog)if(entries.putIfAbsent(e.pos(),e)!=null)throw new IllegalArgumentException("duplicate catalogue position");
        var adj=new HashMap<Long,List<Part>>();
        for(var p:physical){
            if(p.a()!=null)adj.computeIfAbsent(p.a().pos(),k->new ArrayList<>()).add(p);
            if(p.b()!=null&&(p.a()==null||p.b().pos()!=p.a().pos()))adj.computeIfAbsent(p.b().pos(),k->new ArrayList<>()).add(p);
        }
        var earth=new ArrayList<Long>();var meshes=new ArrayList<NativeEarthTopology.Mesh>();var meshPositions=new HashMap<UUID,Long>();
        for(var e:catalog){
            if(NativeEarthTopology.participates(e.type(),e.state()))earth.add(e.pos());
            if(e.type().equals("grid:MESH")){meshes.add(NativeEarthTopology.mesh(e.token(),e.pos(),e.state()));meshPositions.put(e.token(),e.pos());}
        }
        var meshAdj=new HashMap<Long,List<Long>>();
        for(var link:NativeEarthTopology.contacts(meshes)){
            long a=meshPositions.get(link.a().device()),b=meshPositions.get(link.b().device());
            meshAdj.computeIfAbsent(a,k->new ArrayList<>()).add(b);meshAdj.computeIfAbsent(b,k->new ArrayList<>()).add(a);
        }
        boolean earthVisited=false;
        var queue=new ArrayDeque<Long>();var ids=new LinkedHashMap<Long,UUID>();var links=new LinkedHashMap<UUID,Part>();
        var ds=new ArrayList<EmbeddedPermanentGrid.Device>();
        queue.add(seed);
        while(!queue.isEmpty()){
            long pos=queue.removeFirst();if(ids.containsKey(pos))continue;
            var e=entries.get(pos);
            if(e==null||!e.verified())throw new IllegalArgumentException("missing/unverified or unsupported equipment at "+net.minecraft.core.BlockPos.of(pos));
            if(ids.size()>=MAX_DEVICES)throw new IllegalArgumentException("component exceeds "+MAX_DEVICES+" devices");
            ids.put(pos,e.token());ds.add(new EmbeddedPermanentGrid.Device(e.token(),pos,e.type(),e.state()));
            if(!earthVisited&&NativeEarthTopology.participates(e.type(),e.state())){earthVisited=true;queue.addAll(earth);}
            queue.addAll(meshAdj.getOrDefault(pos,List.of()));
            for(var p:adj.getOrDefault(pos,List.of())){
                if(!p.supported()||p.a()==null||p.b()==null||p.id()==null)
                    throw new IllegalArgumentException("unsupported cable or endpoint at "+net.minecraft.core.BlockPos.of(pos));
                var old=links.putIfAbsent(p.id(),p);
                if(old!=null&&!old.equals(p))throw new IllegalArgumentException("duplicate cable identity");
                if(links.size()>MAX_CABLES)throw new IllegalArgumentException("component exceeds "+MAX_CABLES+" cables");
                if(!ids.containsKey(p.a().pos()))queue.add(p.a().pos());
                if(!ids.containsKey(p.b().pos()))queue.add(p.b().pos());
            }
        }
        if(links.isEmpty()&&ids.size()<2)throw new IllegalArgumentException("no saved physical cable or mesh/earth-connected equipment");
        var cs=new ArrayList<EmbeddedPermanentGrid.Cable>();
        for(var p:links.values())cs.add(new EmbeddedPermanentGrid.Cable(p.id(),
            new EmbeddedPermanentGrid.Terminal(ids.get(p.a().pos()),p.a().terminal()),
            new EmbeddedPermanentGrid.Terminal(ids.get(p.b().pos()),p.b().terminal()),p.resistance()));
        var grid=new EmbeddedPermanentGrid();
        try{
            grid.importAll(ds,cs);
            for(var p:links.values())if(p.thermal()!=null)attachCable(grid,p);
            for(long pos:ids.keySet())grid.viewPresent(ids.get(pos),entries.get(pos).resident());
            return new Capture(grid,ids,links);
        }catch(RuntimeException|LinkageError ex){grid.close();throw ex;}
    }
}
