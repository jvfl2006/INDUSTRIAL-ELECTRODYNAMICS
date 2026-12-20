package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.logging.LogUtils;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;

/** Disposable dedicated server only. A new FULL chunk instance and actual events
 * are required on each cycle. There are no chunk tickets in normal gameplay. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class DeepChunkFixture {
    private static final Set<Long> targets=new HashSet<>(),loads=new HashSet<>(),unloads=new HashSet<>();
    private static final Map<BlockPos,UUID> ids=new LinkedHashMap<>();
    private static ServerLevel world;
    private static int phase,age,cycles;
    private static long ticks;
    private static void check(boolean valid,String why){if(!valid)throw new IllegalStateException(why);}
    @SubscribeEvent public static void loaded(ChunkEvent.Load event){
        if(world==null||event.getLevel()!=world||!(event.getChunk() instanceof LevelChunk))return;
        long key=event.getChunk().getPos().toLong();if(targets.contains(key))loads.add(key);
    }
    @SubscribeEvent public static void unloaded(ChunkEvent.Unload event){
        if(world==null||event.getLevel()!=world||!(event.getChunk() instanceof LevelChunk))return;
        long key=event.getChunk().getPos().toLong();if(targets.contains(key))unloads.add(key);
    }
    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent ev){
        if(!"1".equals(System.getenv("IED_REAL_CHUNKS"))||FMLEnvironment.production||phase==99||
           ev.phase!=TickEvent.Phase.END||!(ev.level instanceof ServerLevel l)||l!=l.getServer().overworld()||
           !l.getServer().isDedicatedServer()||!"ied_deep_recovery_world".equals(l.getServer().getWorldData().getLevelName()))return;
        try{
            world=l;
            check(l.players().isEmpty()&&++age<26000,"unexpected players or timeout "+phase+" / "+cycles+" loads="+loads.size()+" unloads="+unloads.size());
            var o=NativeAuthorityRuntime.durable(l);if(o==null){check(age<100,"missing owner");return;}
            check(o.healthy(),o.failure());var g=o.grid();
            if(phase==0){
                var spawn=new ChunkPos(l.getSharedSpawnPos());
                for(int x=0;x<10;x++)for(int z=0;z<10;z++)targets.add(ChunkPos.asLong(spawn.x+48+x,spawn.z+48+z));
                phase=1;
            }
            if(phase==1){
                loads.clear();unloads.clear();
                for(long key:targets){
                    var c=new ChunkPos(key);l.setChunkForced(c.x,c.z,true);
                }
                ticks=o.totalTicks();phase=2;return;
            }
            if(phase==2){
                if(loads.size()!=100||o.totalTicks()<ticks+2)return;
                for(long key:targets){
                    var pos=new ChunkPos(key).getBlockAt(4,96,4);
                    if(!l.hasChunkAt(pos))return;
                    if(!ids.containsKey(pos)){
                        check(l.isEmptyBlock(pos)&&l.setBlock(pos,LabRegistry.DEVICES.get(LabKind.RESISTOR_BENCH).get().defaultBlockState(),3),"place resistor");
                        ids.put(pos,((IedDeviceBlockEntity)l.getBlockEntity(pos)).nativeDeviceToken());
                    }
                }
                phase=3;return;
            }
            if(phase==3){
                for(var e:ids.entrySet()){
                    var pos=e.getKey();var id=g.deviceAt(pos.asLong());if(id.isEmpty())return;
                    check(e.getValue().equals(id.get())&&l.getBlockEntity(pos) instanceof IedDeviceBlockEntity v&&e.getValue().equals(v.nativeDeviceToken()),"chunk identity mismatch");
                    check(!g.suspended(id.get()),"reloaded device unavailable");
                }
                check(g.status().devices()==100,"duplicate devices");
                unloads.clear();ticks=o.totalTicks();
                for(long key:targets){var c=new ChunkPos(key);l.setChunkForced(c.x,c.z,false);}
                phase=4;return;
            }
            if(phase==4&&unloads.size()==100&&o.totalTicks()>ticks){
                for(var e:ids.entrySet()){
                    if(l.hasChunkAt(e.getKey()))return;
                    check(g.deviceAt(e.getKey().asLong()).orElseThrow().equals(e.getValue()),"unload deleted topology");
                }
                if(++cycles%10==0)LogUtils.getLogger().info("IED_CHUNKS cycles={} totalTicks={}",cycles*100,o.totalTicks());
                if(cycles==100){phase=99;LogUtils.getLogger().info("IED_CHUNKS_PASS cycles=10000");l.getServer().halt(false);}
                else phase=1;
            }
        }catch(Throwable t){phase=99;LogUtils.getLogger().error("IED_CHUNKS_FAIL",t);l.getServer().halt(false);}
    }
}
