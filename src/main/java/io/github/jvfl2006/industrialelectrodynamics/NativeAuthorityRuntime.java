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
        check(level);var s=sessions.get(level);
        if(s==null){var saved=NativeAuthorityJournal.open(level).record();return "Legacy owns live graph | last trial journal="+saved.getString("Phase")+" solved="+saved.getInt("Solved");}
        return "IED authority trial "+s.trial.phase()+" | solved="+s.trial.solved()+" | remaining="+s.trial.remaining()+" | legacy suppressed this tick="+s.trial.suppressed(level.getServer().getTickCount())+" | "+s.trial.detail();
    }
    static String cancel(ServerLevel level){
        check(level);var s=sessions.get(level);if(s!=null){s.trial.cancel("cancelled by administrator");NativeAuthorityJournal.open(level).update(s.trial,level.getGameTime());}return status(level);
    }
    public static boolean suppressed(Level level){
        if(!(level instanceof ServerLevel l)||!l.getServer().isSameThread())return false;
        var s=sessions.get(l);return s!=null&&s.trial.suppressed(l.getServer().getTickCount());
    }
    static EmbeddedPermanentGrid active(ServerLevel level){
        var s=sessions.get(level);return s==null?null:s.trial.activeGrid(level.getServer().getTickCount());
    }
    public static boolean beforeLegacyTick(WorldNetworks graph){
        if(!(graph.world instanceof ServerLevel level))return false;
        check(level);var s=sessions.get(level);if(s==null)return false;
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
    @SubscribeEvent public static void end(TickEvent.LevelTickEvent ev){
        if(ev.phase!=TickEvent.Phase.END||!(ev.level instanceof ServerLevel l))return;
        var s=sessions.get(l);if(s==null||!s.trial.suppressed(l.getServer().getTickCount()))return;
        try{if(!s.signature.equals(signature(l,s.graph)))throw new IllegalStateException("world changed during exclusive tick");}
        catch(RuntimeException|LinkageError ex){s.trial.invalidate("world verification: "+ex.getMessage());NativeAuthorityJournal.open(l).update(s.trial,l.getGameTime());}
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload e){
        if(e.getLevel() instanceof ServerLevel l){var s=sessions.remove(l);if(s!=null)s.trial.close();}
    }
}
