package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;

/** Read-only preflight over the legacy catalogue and all saved line parts.
 * This deliberately never grants ownership: hidden connections, live state,
 * physical cable ownership and world-dependent effects need separate proof. */
final class EmbeddedTopologyAudit {
    record Result(int devices,int cables,int resident,int problems,List<String> details){
        Result {details=List.copyOf(details);}
        String summary(){
            return "IED topology preflight | catalogue="+devices+" | saved parts="+cables
                +" | resident="+resident+" | problems="+problems
                +" | "+(problems==0?"catalogue/parts checks passed":"transfer blocked")
                +" | ownership unchanged; not an activation authorization"
                +(details.isEmpty()?"":"\n"+String.join("\n",details));
        }
    }
    private static final class Problems {
        int count;
        final List<String> details=new ArrayList<>();
        void add(String reason){count++;if(details.size()<24)details.add(reason);}
    }
    static Result inspect(Collection<EmbeddedWorldSnapshot.Entry> catalog,
                          Collection<EmbeddedWorldSnapshot.Part> parts){
        var issues=new Problems();
        var byPos=new HashMap<Long,EmbeddedWorldSnapshot.Entry>();
        var terminalCounts=new HashMap<Long,Integer>();
        var tokens=new HashSet<UUID>();
        var ids=new HashSet<UUID>();
        int resident=0;
        for(var e:catalog){
            if(e.resident())resident++;
            if(byPos.putIfAbsent(e.pos(),e)!=null)issues.add("duplicate device position "+e.pos());
            if(e.token()==null||!tokens.add(e.token()))issues.add("missing/duplicate device UUID at "+e.pos());
            if(!e.verified())issues.add("unverified device at "+e.pos());
            try{
                if(e.type().startsWith("transformer:")&&!e.type().equals("transformer:compact")&&!e.type().equals("transformer:modular"))
                    throw new IllegalArgumentException("unknown transformer variant");
                int count=EmbeddedPersistentGridDevice.terminals(e.type());
                if(count<1||count>32)throw new IllegalArgumentException("terminal count");
                // Instantiate the detached model to check the supported kind and payload.
                // Do not bind it to a solver or run an electrical tick.
                EmbeddedPersistentGridDevice.create(e.type(),e.state());
                if(e.type().equals("grid:MESH"))NativeEarthTopology.mesh(e.token(),e.pos(),e.state());
                terminalCounts.put(e.pos(),count);
            }catch(RuntimeException ex){issues.add("unsupported/invalid device at "+e.pos()+": "+ex.getClass().getSimpleName());}
        }
        Map<UUID,EmbeddedPermanentGrid.Device> junctions=Map.of();
        try{junctions=EmbeddedWorldSnapshot.junctions(parts);for(var id:junctions.keySet())if(!tokens.add(id))issues.add("junction UUID collides with device "+id);}
        catch(IllegalArgumentException ex){issues.add(ex.getMessage());}
        for(var p:parts){
            if(p.id()==null||!ids.add(p.id()))issues.add("missing/duplicate cable UUID "+p.id());
            if(!p.supported()||p.thermal()==null||p.thermal().conductorFailed())issues.add("unsupported cable or missing/failed thermal state "+p.id());
            if(!Double.isFinite(p.resistance())||p.resistance()<=0)issues.add("invalid resistance "+p.id());
            if(p.a()!=null&&p.a().equals(p.b()))issues.add("identical cable endpoints "+p.id());
            endpoint(p.a(),terminalCounts,junctions,issues,p.id());
            endpoint(p.b(),terminalCounts,junctions,issues,p.id());
        }
        return new Result(catalog.size(),parts.size(),resident,issues.count,issues.details);
    }
    private static void endpoint(EmbeddedWorldSnapshot.Endpoint endpoint,Map<Long,Integer> counts,Map<UUID,EmbeddedPermanentGrid.Device> junctions,Problems issues,UUID id){
        if(endpoint==null){issues.add("external/unknown endpoint on "+id);return;}
        if(endpoint.junction()!=null){if(!junctions.containsKey(endpoint.junction()))issues.add("unresolved junction on "+id);return;}
        var count=counts.get(endpoint.pos());
        if(count==null||endpoint.terminal()<0||endpoint.terminal()>=count)
            issues.add("unresolved terminal on "+id+" at "+endpoint.pos()+":"+endpoint.terminal());
    }
    private EmbeddedTopologyAudit(){}
}
