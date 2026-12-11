package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.api.RuntimeReadAccess.*;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.LivingEntity;

/** Bounded, transient observation. No persistence, network packet changes, or user callbacks.
 * Journal is on by default per dimension; explicit stop opts out. Server-thread only.
 */
final class RuntimeTelemetry {
    private RuntimeTelemetry(){}
    private static final int CAP=1024;
    private static final Map<ServerLevel,Journal> JOURNALS=new WeakHashMap<>();
    private static final Set<ServerLevel> DISABLED=Collections.newSetFromMap(new WeakHashMap<>());
    private static Journal journal(ServerLevel level){return DISABLED.contains(level)?null:JOURNALS.computeIfAbsent(level,k->new Journal());}
    private record Published(InstrumentReading reading,UUID instrument,String dimension){}
    private static final Map<ServerPlayer,Published> METERS=new WeakHashMap<>();
    private static final class Journal {
        final ArrayDeque<ElectricalEvent> events=new ArrayDeque<>();
        long discarded;
        void add(ElectricalEvent event){
            if(events.size()==CAP){events.removeFirst();discarded++;}
            events.addLast(event);
        }
    }
    static void enable(ServerLevel level,boolean enabled){
        if(enabled){DISABLED.remove(level);journal(level);}else{DISABLED.add(level);JOURNALS.remove(level);}
    }
    static EventLog events(ServerLevel level){
        var j=journal(level);
        return j==null?new EventLog(false,0,List.of()):new EventLog(true,j.discarded,List.copyOf(j.events));
    }
    private static OptionalDouble finite(double n){return Double.isFinite(n)?OptionalDouble.of(n):OptionalDouble.empty();}
    static void arc(ServerLevel level,EventKind kind,Vec3 pos,double joules,boolean rf){
        if(!level.getServer().isSameThread())return;
        var j=journal(level);if(j==null)return;
        j.add(new ElectricalEvent(level.getGameTime(),kind,pos.x,pos.y,pos.z,Optional.empty(),finite(joules),
            OptionalDouble.empty(),OptionalDouble.empty(),rf));
    }
    static void exposure(ServerLevel level,EventKind kind,LivingEntity entity,double j,double body,double damage,boolean rf){
        if(!level.getServer().isSameThread())return;
        var log=journal(level);if(log==null)return;
        log.add(new ElectricalEvent(level.getGameTime(),kind,entity.getX(),entity.getY(),entity.getZ(),Optional.of(entity.getUUID()),
            finite(j),finite(body),finite(damage),rf));
    }
    static InstrumentReading instrumentReading(long tick,int slot,CompoundTag out){
        var metrics=new LinkedHashMap<String,Double>();
        for(String key:new String[]{"raw","v","i","p","s","dt","samples","harmonics","testV","testI","testHz","tc","tp"})
            if(out.contains(key,99)){double v=out.getDouble(key);if(Double.isFinite(v))metrics.put(key,v);}
        var value=out.getBoolean("valid")&&out.contains("value",99)?finite(out.getDouble("value")):OptionalDouble.empty();
        return new InstrumentReading(tick,slot,out.getString("mode"),out.getString("status"),value.isPresent(),value,metrics);
    }
    static void meter(ServerPlayer player,int slot,CompoundTag out){
        if(!out.hasUUID("instrument"))return;
        METERS.put(player,new Published(instrumentReading(player.level().getGameTime(),slot,out),out.getUUID("instrument"),player.level().dimension().location().toString()));
    }
    static void clearMeter(ServerPlayer player){METERS.remove(player);}
    static Optional<InstrumentReading> meter(ServerLevel level,UUID id){
        var p=level.getServer().getPlayerList().getPlayer(id);
        if(p==null||p.serverLevel()!=level||!p.isAlive()||p.isSpectator())return Optional.empty();
        var publication=METERS.get(p);if(publication==null||!publication.dimension().equals(level.dimension().location().toString()))return Optional.empty();
        var m=publication.reading();long age=level.getGameTime()-m.gameTick();if(age<0||age>40)return Optional.empty();
        var stack=p.getInventory().getItem(m.slot());
        if(!(stack.getItem() instanceof DM300Item))return Optional.empty();
        var tag=DM300Item.data(stack);if(!tag.hasUUID("instrument")||!publication.instrument().equals(tag.getUUID("instrument")))return Optional.empty();
        var held=p.getMainHandItem().getItem() instanceof DM300Item?p.getMainHandItem():p.getOffhandItem();
        return held==stack?Optional.of(m):Optional.empty();
    }
}
