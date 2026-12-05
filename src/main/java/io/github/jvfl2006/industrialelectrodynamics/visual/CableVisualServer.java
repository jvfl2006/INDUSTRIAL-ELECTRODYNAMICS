package io.github.jvfl2006.industrialelectrodynamics.visual;

import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.level.ChunkWatchEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import io.github.jvfl2006.industrialelectrodynamics.IndustrialElectrodynamics;

/** Column-indexed snapshots and delta packets; never requests or force-loads chunks. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class CableVisualServer {
    private static final Map<ServerLevel,State> LEVELS=new WeakHashMap<>();
    private static final class State {
        final Map<UUID,CableVisual> values=new HashMap<>();
        final Map<Long,Set<UUID>> columns=new HashMap<>();
        final Map<UUID,Set<Long>> coverage=new HashMap<>();
        final Map<UUID,Watch> players=new HashMap<>();
    }
    private static final class Watch {
        final Set<Long> columns=new HashSet<>();
        final Map<UUID,CableVisual> sent=new HashMap<>();
    }
    private static State state(ServerLevel l){return LEVELS.computeIfAbsent(l,k->new State());}
    public static void upsert(ServerLevel l,CableVisual v){
        var s=state(l);
        if(v.equals(s.values.get(v.id())))return;
        var keys=v.mesh(.5).columns().keySet();
        if(keys.isEmpty()){removeIndex(s,v.id());return;}
        removeIndex(s,v.id());
        s.values.put(v.id(),v);s.coverage.put(v.id(),Set.copyOf(keys));
        for(long key:keys)s.columns.computeIfAbsent(key,k->new HashSet<>()).add(v.id());
    }
    private static void removeIndex(State s,UUID id){
        var keys=s.coverage.remove(id);
        if(keys!=null)for(long k:keys){var ids=s.columns.get(k);if(ids!=null){ids.remove(id);if(ids.isEmpty())s.columns.remove(k);}}
        s.values.remove(id);
    }
    public static void remove(ServerLevel l,UUID id){var s=LEVELS.get(l);if(s!=null)removeIndex(s,id);}
    @SubscribeEvent public static void watch(ChunkWatchEvent.Watch e){
        state(e.getLevel()).players.computeIfAbsent(e.getPlayer().getUUID(),k->new Watch()).columns.add(e.getPos().toLong());
    }
    @SubscribeEvent public static void unwatch(ChunkWatchEvent.UnWatch e){
        var s=LEVELS.get(e.getLevel());if(s==null)return;
        var w=s.players.get(e.getPlayer().getUUID());if(w!=null)w.columns.remove(e.getPos().toLong());
    }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e){
        var id=e.getEntity().getUUID();
        for(var entry:LEVELS.entrySet()){
            if(entry.getKey().dimension().equals(e.getFrom()))entry.getValue().players.remove(id);
            else if(entry.getKey().dimension().equals(e.getTo())){
                var w=entry.getValue().players.get(id);if(w!=null)w.sent.clear();
            }
        }
    }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent e){
        if(e.getEntity() instanceof ServerPlayer p&&p.level() instanceof ServerLevel l){
            var state=LEVELS.get(l);if(state!=null){var w=state.players.get(p.getUUID());if(w!=null)w.sent.clear();}
        }
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){
        for(var s:LEVELS.values())s.players.remove(e.getEntity().getUUID());
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload e){if(e.getLevel() instanceof ServerLevel l)LEVELS.remove(l);}
    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.level instanceof ServerLevel l)||l.getGameTime()%5!=0)return;
        var s=LEVELS.get(l);if(s==null)return;
        for(ServerPlayer p:l.players()){
            var w=s.players.get(p.getUUID());if(w==null)continue;
            var desired=new HashSet<UUID>();
            for(long k:w.columns){var ids=s.columns.get(k);if(ids!=null)desired.addAll(ids);}
            var remove=new ArrayList<UUID>();var add=new ArrayList<CableVisual>();
            for(var id:List.copyOf(w.sent.keySet()))if(!desired.contains(id)){remove.add(id);w.sent.remove(id);}
            for(var id:desired){
                var v=s.values.get(id);if(v!=null&&!v.equals(w.sent.get(id))){add.add(v);w.sent.put(id,v);}
            }
            CableVisualNetwork.send(p,l.dimension().location(),add,remove);
        }
    }
}
