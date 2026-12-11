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
    private static final IndustrialAudioLoops<IedDeviceBlockEntity,Loop> fundamental=new IndustrialAudioLoops<>(true);
    private static final IndustrialAudioLoops<IedDeviceBlockEntity,Loop> harmonics=new IndustrialAudioLoops<>(true);
    private TransformerClientAudio(){}
    @SubscribeEvent public static void setup(FMLClientSetupEvent event){
        event.enqueueWork(()->TransformerAudioHooks.install(TransformerClientAudio::play));
    }
    private static void play(IedDeviceBlockEntity view){
        var data=view.transformerAudio();
        float v=data.getFloat("volume"),r=data.getFloat("roughness");
        update(view,false,fundamental,v);
        update(view,true,harmonics,v*r*.35f);
    }
    private static void update(IedDeviceBlockEntity view,boolean harmonic,IndustrialAudioLoops<IedDeviceBlockEntity,Loop> map,float target){
        if(view.getLevel()==null)return;
        if(!IndustrialAudioLoops.enabled(SoundSource.BLOCKS)){map.remove(view);return;}
        var old=map.get(view);
        if(target>(old==null?.005f:.003f))map.ensure(view,()->new Loop(view,harmonic));
        else if(old!=null){if(old.isStopped())map.remove(view);else map.touch(view);}
    }
    private static final class Loop extends AbstractTickableSoundInstance {
        final IedDeviceBlockEntity view;
        final boolean harmonic;
        int age;
        Loop(IedDeviceBlockEntity view,boolean harmonic){
            super(ElectricalSounds.TRANSFORMER.get(),SoundSource.BLOCKS,view.getLevel().random);
            this.view=view;this.harmonic=harmonic;
            looping=true;delay=0;attenuation=Attenuation.LINEAR;volume=.001f;
            position(view.transformerAudio());
        }
        @Override public boolean canStartSilent(){return true;}
        private void finish(){stop();}
        @Override public void tick(){
            var mc=Minecraft.getInstance();var world=view.getLevel();var pos=view.getBlockPos();
            if(world==null||mc.level!=world||view.isRemoved()||!world.hasChunkAt(pos)||world.getBlockEntity(pos)!=view){finish();return;}
            var data=view.transformerAudio();
            float base=Mth.clamp(data.getFloat("volume"),0,1),rough=Mth.clamp(data.getFloat("roughness"),0,1);
            float target=(harmonic?base*rough*.35f:base)*IedClientSettings.audioGain()*ArcPriorityMixer.fallback(SoundSource.BLOCKS);
            if(target<.003f&&volume<.006f){finish();return;}
            float f=Mth.clamp(data.getFloat("pitch"),.5f,2f);
            // A brief attack envelope and a higher-frequency layer make overload audible.
            float attack=age++<8?1.12f:1;
            volume=Mth.lerp(.25f,volume,Mth.clamp(target*attack,0,1));
            pitch=Mth.lerp(.25f,pitch,Mth.clamp(f*(harmonic?2f:1f),.5f,2f));
            position(data);
        }
        private void position(net.minecraft.nbt.CompoundTag data){
            var mc=Minecraft.getInstance();var pos=view.getBlockPos();var center=pos.getCenter();x=center.x;y=center.y;z=center.z;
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
