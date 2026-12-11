package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.rotor.RotorBehaviour;
import io.github.jvfl2006.industrialelectrodynamics.base.IedEntityBehaviour;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,value=net.minecraftforge.api.distmarker.Dist.CLIENT,bus=net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus.MOD)
public final class GeneratorClientAudio {
    @net.minecraftforge.eventbus.api.SubscribeEvent public static void setup(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent event){
        event.enqueueWork(()->GeneratorAudioHooks.install(GeneratorClientAudio::play));
    }
    private static final IndustrialAudioLoops<RotorBehaviour,Loop> active=new IndustrialAudioLoops<>(true);
    static void play(RotorBehaviour rotor){
        var r=rotor.getControllerOrThis();
        if(!r.isController()||r.getWorld()==null)return;
        var existing=active.get(r);float rpm=Math.abs(r.getAngularVelocity());
        if(!IndustrialAudioLoops.enabled(SoundSource.AMBIENT)||rpm<(existing==null?32:24)){active.remove(r);return;}
        active.ensure(r,()->new Loop(r));
    }
    private static final class Loop extends AbstractTickableSoundInstance{
        final RotorBehaviour rotor;
        Loop(RotorBehaviour r){super(ElectricalSounds.GENERATOR.get(),SoundSource.AMBIENT,r.getWorld().random);rotor=r;looping=true;delay=0;attenuation=Attenuation.LINEAR;volume=.2f;position();}
        @Override public boolean canStartSilent(){return true;}
        @Override public void tick(){
            var world=rotor.getWorld();float rpm=Math.abs(rotor.getAngularVelocity());
            if(world==null||Minecraft.getInstance().level!=world||!world.hasChunkAt(rotor.getPos())||!rotor.isController()||IedEntityBehaviour.get(world,rotor.getPos(),RotorBehaviour.TYPE)!=rotor||rpm<24){stop();return;}
            position();
            volume=Mth.lerp(.25f,volume,Mth.clamp(rpm/128f*.6f,0,1)*IedClientSettings.audioGain()*ArcPriorityMixer.fallback(SoundSource.AMBIENT));pitch=Mth.lerp(.25f,pitch,Mth.clamp(rpm/136f,.5f,2f));
        }
        private void position(){
            var center=rotor.getPos().getCenter();x=center.x;y=center.y;z=center.z;
            var player=Minecraft.getInstance().player;
            if(player!=null){
                var nearest=new net.minecraft.core.BlockPos[]{rotor.getPos()};var pos=player.position();
                rotor.forEachSegment(segment->{if(segment.getPos().getCenter().distanceToSqr(pos)<nearest[0].getCenter().distanceToSqr(pos))nearest[0]=segment.getPos();});
                center=nearest[0].getCenter();x=center.x;y=center.y;z=center.z;
            }
        }
    }
}
