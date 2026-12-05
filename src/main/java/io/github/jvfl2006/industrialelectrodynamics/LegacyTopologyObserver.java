package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.server.level.ServerLevel;
import com.mojang.logging.LogUtils;

/** Legacy-only topology observation for comparative migration. Never owns a native circuit. */
final class LegacyTopologyObserver {
    private static final Map<ServerLevel,Session> sessions=new IdentityHashMap<>();
    private static final class Session {
        boolean dirty=true;
        long next;
        String error="";
        boolean observed;
    }
    public static void changed(ServerLevel level){
        if(!level.getServer().isSameThread()||NativeAuthorityRuntime.durableOwns(level))return;
        var s=sessions.computeIfAbsent(level,k->new Session());s.dirty=true;
    }
    static String status(ServerLevel level){
        if(!level.getServer().isSameThread())throw new IllegalStateException("server thread required");
        var s=sessions.get(level);
        if(s==null||!s.observed||!s.error.isEmpty())
            return "IED topology observation unavailable"+(s==null||s.error.isEmpty()?"":": "+s.error);
        var data=WorldTopologySavedData.open(level);var graph=data.graph();
        return "IED observed world topology | revision="+data.revision()+" | devices="+graph.devices().size()
            +" | identified cables="+graph.cables().size()+" | unidentified parts="+graph.unidentifiedParts()
            +" | unresolved endpoints="+graph.unresolvedEndpoints()+" | physical snapshots="+graph.cables().values().stream().filter(c->c.physical()!=null).count()+" | legacy still authoritative";
    }
    static void tick(ServerLevel level){
        if(!level.getServer().isSameThread()||NativeAuthorityRuntime.suppressed(level)||!PersistentGridRuntime.enabled())return;
        if(!(PersistentGridRuntime.apiGraph(level) instanceof EmbeddedWorldGraphView graph))return;
        var s=sessions.computeIfAbsent(level,k->new Session());
        long now=level.getGameTime();
        if(!s.dirty&&now<s.next)return;
        s.dirty=false;s.next=now+100;
        try{
            var data=WorldTopologySavedData.open(level);
            if(data.quarantined())throw new IllegalStateException("checkpoint quarantined");
            var devices=PersistentGridRuntime.topologyDevices(level);
            var cables=new ArrayList<WorldTopologySavedData.Cable>();int unidentified=0;
            for(var part:graph.ied$worldBridgeParts()){
                var id=EmbeddedWorldBridge.partId(part);
                if(id==null){unidentified++;continue;}
                cables.add(new WorldTopologySavedData.Cable(id,EmbeddedWorldBridge.topologyEndpoint(part.getEndpoint1()),
                    EmbeddedWorldBridge.topologyEndpoint(part.getEndpoint2()),EmbeddedWorldBridge.physicalSnapshot(part,id)));
            }
            data.reconcile(devices,cables,unidentified);
            s.error="";s.observed=true;
        }catch(RuntimeException|LinkageError ex){
            String error=ex.getClass().getSimpleName()+": "+ex.getMessage();
            if(!error.equals(s.error))LogUtils.getLogger().error("IED topology observation failed; live network unchanged",ex);
            s.error=error;s.observed=false;
        }
    }
    static void unload(ServerLevel level){sessions.remove(level);}
    private LegacyTopologyObserver(){}
}
