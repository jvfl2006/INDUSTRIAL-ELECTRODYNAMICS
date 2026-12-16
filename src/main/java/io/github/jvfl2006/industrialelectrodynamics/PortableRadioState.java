package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

/** A world-persistent radio sender. Never holds tickets or loads chunks. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID, bus=Mod.EventBusSubscriber.Bus.FORGE)
final class PortableRadioState extends SavedData {
    private static final Logger LOGGER=LogUtils.getLogger();
    private static final String SAVE_ID="ied_portable_ror_channels_v1";
    private static Method broadcast;
    private static boolean failed;
    private final Map<String,Boolean> channels=new TreeMap<>();
    private PortableRadioState(){}

    static PortableRadioState get(ServerLevel world){
        return world.getDataStorage().computeIfAbsent(PortableRadioState::load,PortableRadioState::new,SAVE_ID);
    }
    static PortableRadioState load(CompoundTag nbt){
        var state=new PortableRadioState();
        ListTag list=nbt.getList("channels",Tag.TAG_COMPOUND);
        for(int i=0;i<list.size()&&state.channels.size()<PortableRadioRules.MAX_CHANNELS;i++){
            var entry=list.getCompound(i);
            String channel=entry.getString("name");
            if(PortableRadioRules.valid(channel))state.channels.put(channel,entry.getBoolean("on"));
        }
        return state;
    }
    @Override public CompoundTag save(CompoundTag tag){
        var list=new ListTag();
        for(var entry:channels.entrySet()){
            var nbt=new CompoundTag();
            nbt.putString("name",entry.getKey());
            nbt.putBoolean("on",entry.getValue());
            list.add(nbt);
        }
        tag.put("channels",list);
        return tag;
    }
    boolean isOn(String channel){return channels.getOrDefault(channel,false);}
    boolean set(ServerLevel world,String channel,boolean on){
        if(!PortableRadioRules.valid(channel))return false;
        if(!channels.containsKey(channel)&&channels.size()>=PortableRadioRules.MAX_CHANNELS)return false;
        if(!channels.containsKey(channel)||channels.get(channel)!=on){
            channels.put(channel,on);
            setDirty();
        }
        send(world,channel,on);
        return true;
    }
    static boolean available(){return ModList.get().isLoaded("hbm_m");}
    /** HBM 0.3.0-beta.2 RTTYNetwork.broadcast(Level,String,Object): native protocol, optional mod. */
    private static void send(ServerLevel world,String channel,boolean on){
        if(!available()||failed)return;
        try{
            if(broadcast==null){
                var cls=Class.forName("com.hbm_m.blockentity.network.radio.RTTYNetwork");
                broadcast=cls.getMethod("broadcast",Level.class,String.class,Object.class);
            }
            broadcast.invoke(null,world,channel,String.valueOf(PortableRadioRules.signal(on)));
        }catch(ReflectiveOperationException|LinkageError exception){
            failed=true;
            LOGGER.warn("IED portable ROR cannot access HBM RTTYNetwork",exception);
        }
    }
    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent event){
        if(event.phase!=TickEvent.Phase.END||!(event.level instanceof ServerLevel level)||!available())return;
        // Continuous broadcast also satisfies HBM receivers configured for polling.
        // Each explicitly configured frequency is one map write; no receiver scan.
        for(var entry:get(level).channels.entrySet())send(level,entry.getKey(),entry.getValue());
    }
}
