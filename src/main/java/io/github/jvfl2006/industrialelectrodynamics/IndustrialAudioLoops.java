package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Client-only lease registry: engine ownership is checked independently of
 * the sound's tick callback. A bounded startup/retry grace avoids channel storms. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class IndustrialAudioLoops<K,S extends AbstractTickableSoundInstance> {
    private record Entry<S>(S sound,long started,long seen){}
    private static final List<IndustrialAudioLoops<?,?>> REGISTRIES=new ArrayList<>();
    private static ClientLevel world;
    private static long clock;
    private final Map<K,Entry<S>> entries;
    IndustrialAudioLoops(boolean identity){entries=identity?new IdentityHashMap<>():new HashMap<>();REGISTRIES.add(this);}
    private static void syncWorld(){
        var next=Minecraft.getInstance().level;
        if(world!=next){for(var registry:REGISTRIES)registry.clear();world=next;}
    }
    static boolean enabled(SoundSource category){
        var mc=Minecraft.getInstance();
        return mc.level!=null&&IedClientSettings.audioGain()>0&&mc.options.getSoundSourceVolume(SoundSource.MASTER)>0&&mc.options.getSoundSourceVolume(category)>0;
    }
    S get(K key){syncWorld();var e=entries.get(key);return e==null?null:e.sound();}
    S ensure(K key,Supplier<S> factory){
        syncWorld();if(world==null)return null;
        var manager=Minecraft.getInstance().getSoundManager();
        var e=entries.get(key);
        if(e!=null&&!AudioLoopRecovery.restart(e.sound().isStopped(),manager.isActive(e.sound()),clock-e.started())){
            entries.put(key,new Entry<>(e.sound(),e.started(),clock));return e.sound();
        }
        if(e!=null)manager.stop(e.sound());
        var next=factory.get();entries.put(key,new Entry<>(next,clock,clock));manager.play(next);return next;
    }
    void touch(K key){var e=entries.get(key);if(e!=null)entries.put(key,new Entry<>(e.sound(),e.started(),clock));}
    void remove(K key){var e=entries.remove(key);if(e!=null)Minecraft.getInstance().getSoundManager().stop(e.sound());}
    void retain(Set<K> keys){for(var key:new ArrayList<>(entries.keySet()))if(!keys.contains(key))remove(key);}
    void clear(){for(var key:new ArrayList<>(entries.keySet()))remove(key);}
    private void prune(){for(var key:new ArrayList<>(entries.keySet())){var e=entries.get(key);if(e!=null&&clock-e.seen()>40)remove(key);}}
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
        if(event.phase!=TickEvent.Phase.END)return;
        syncWorld();if(Minecraft.getInstance().isPaused())return;clock++;
        for(var registry:REGISTRIES)registry.prune();
    }
}
