package io.github.jvfl2006.industrialelectrodynamics;
import java.lang.reflect.Field;
import java.util.Map;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.client.event.sound.SoundEngineLoadEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
/** Client-only gain on actual allocated channels; never changes Options.
 * ChannelHandle marshals changes onto the sound executor. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class ArcPriorityMixer {
    private static volatile SoundEngine engine;
    private static Field channels;
    private static volatile boolean failed;
    private static float envelope;
    private ArcPriorityMixer(){}
    @SubscribeEvent public static void load(SoundEngineLoadEvent e){engine=e.getEngine();failed=false;}
    @SubscribeEvent public static void play(PlaySoundEvent e){engine=e.getEngine();}
    static boolean priority(SoundInstance s){
        var id=s.getLocation();return id.getNamespace().equals(IndustrialElectrodynamics.MOD_ID)&&id.getPath().startsWith("arc_");
    }
    private static float floor(SoundSource source){
        return switch(source){
            case WEATHER -> .15f;
            case MUSIC, RECORDS -> .20f;
            case AMBIENT, NEUTRAL, HOSTILE -> .20f;
            case BLOCKS -> .25f;
            case PLAYERS -> .65f;
            default -> 1f;
        };
    }
    @SuppressWarnings("unchecked")
    private static Map<SoundInstance,ChannelAccess.ChannelHandle> active() throws ReflectiveOperationException {
        if(channels==null)channels=ObfuscationReflectionHelper.findField(SoundEngine.class,"f_120226_");
        return (Map<SoundInstance,ChannelAccess.ChannelHandle>)channels.get(engine);
    }
    private static void apply(){
        if(engine==null||failed)return;var mc=Minecraft.getInstance();
        try{
            for(var entry:active().entrySet()){
                var s=entry.getKey();float min=floor(s.getSource());if(min>=1||priority(s))continue;
                float base=ArcAudioProfile.clamp(s.getVolume()*mc.options.getSoundSourceVolume(s.getSource()));
                float gain=base*ArcAudioProfile.gain(envelope,min);
                entry.getValue().execute(channel->channel.setVolume(gain));
            }
        }catch(ReflectiveOperationException|RuntimeException ex){
            failed=true;LogUtils.getLogger().warn("IED arc priority: channel bridge unavailable; using industrial fallback",ex);
        }
    }
    static void tick(float requested){
        float old=envelope;envelope=ArcAudioProfile.envelope(old,IedClientSettings.arcPriority()?requested:0);
        if(old!=0||envelope!=0)apply();
    }
    static float fallback(SoundSource source){return failed?ArcAudioProfile.gain(envelope,floor(source)):1;}
    static void reset(){if(envelope>0){envelope=0;apply();}}
}
