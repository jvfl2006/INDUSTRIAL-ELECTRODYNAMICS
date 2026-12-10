package io.github.jvfl2006.industrialelectrodynamics;

import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class TransformerClientAudio {
    private static final Map<IedDeviceBlockEntity,Loop> fundamental=new IdentityHashMap<>();
    private static final Map<IedDeviceBlockEntity,Loop> harmonics=new IdentityHashMap<>();
    private TransformerClientAudio(){}
    @SubscribeEvent public static void setup(FMLClientSetupEvent event){
        event.enqueueWork(()->TransformerAudioHooks.install(TransformerClientAudio::play));
    }
    private static void play(IedDeviceBlockEntity view){
        var data=view.transformerAudio();
        float v=data.getFloat("volume"),r=data.getFloat("roughness");
        if(v>.005f)start(view,false,fundamental);
        if(v*r>.02f)start(view,true,harmonics);
    }
    private static void start(IedDeviceBlockEntity view,boolean harmonic,Map<IedDeviceBlockEntity,Loop> map){
        if(map.containsKey(view)||view.getLevel()==null)return;
        var sound=new Loop(view,harmonic,map);
        map.put(view,sound);Minecraft.getInstance().getSoundManager().play(sound);
    }
    private static final class Loop extends AbstractTickableSoundInstance {
        final IedDeviceBlockEntity view;
        final boolean harmonic;
        final Map<IedDeviceBlockEntity,Loop> owner;
        int age;
        Loop(IedDeviceBlockEntity view,boolean harmonic,Map<IedDeviceBlockEntity,Loop> owner){
            super(ElectricalSounds.TRANSFORMER.get(),SoundSource.BLOCKS,view.getLevel().random);
            this.view=view;this.harmonic=harmonic;this.owner=owner;
            looping=true;delay=0;attenuation=Attenuation.LINEAR;volume=.001f;
            var p=view.getBlockPos().getCenter();x=p.x;y=p.y;z=p.z;
        }
        @Override public boolean canStartSilent(){return true;}
        private void finish(){owner.remove(view,this);stop();}
        @Override public void tick(){
            var mc=Minecraft.getInstance();var world=view.getLevel();var pos=view.getBlockPos();
            if(world==null||mc.level!=world||view.isRemoved()||!world.hasChunkAt(pos)||world.getBlockEntity(pos)!=view){finish();return;}
            var data=view.transformerAudio();
            float base=Mth.clamp(data.getFloat("volume"),0,1),rough=Mth.clamp(data.getFloat("roughness"),0,1);
            float target=(harmonic?base*rough*.35f:base)*IedClientSettings.audioGain();
            if(target<.003f&&volume<.006f){finish();return;}
            float f=Mth.clamp(data.getFloat("pitch"),.5f,2f);
            // A brief attack envelope and a higher-frequency layer make overload audible.
            float attack=age++<8?1.12f:1;
            volume=Mth.lerp(.25f,volume,Mth.clamp(target*attack,0,1));
            pitch=Mth.lerp(.25f,pitch,Mth.clamp(f*(harmonic?2f:1f),.5f,2f));
            if(mc.player!=null){
                var listener=mc.player.position();var nearest=pos.getCenter();double distance=Double.POSITIVE_INFINITY;
                for(long packed:data.getLongArray("positions")){
                    var p=BlockPos.of(packed).getCenter();double d=p.distanceToSqr(listener);
                    if(d<distance){distance=d;nearest=p;}
                }
                x=nearest.x;y=nearest.y;z=nearest.z;
            }
        }
    }
}
