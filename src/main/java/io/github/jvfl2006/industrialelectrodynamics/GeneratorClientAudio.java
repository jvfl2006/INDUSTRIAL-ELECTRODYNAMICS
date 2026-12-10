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
    private static final Map<RotorBehaviour,Loop> active=new IdentityHashMap<>();
    static void play(RotorBehaviour rotor){
        var r=rotor.getControllerOrThis();if(!r.isController()||Math.abs(r.getAngularVelocity())<32||active.containsKey(r)||r.getWorld()==null)return;
        var sound=new Loop(r);active.put(r,sound);Minecraft.getInstance().getSoundManager().play(sound);
    }
    private static final class Loop extends AbstractTickableSoundInstance{
        final RotorBehaviour rotor;
        Loop(RotorBehaviour r){super(ElectricalSounds.GENERATOR.get(),SoundSource.AMBIENT,r.getWorld().random);rotor=r;looping=true;delay=0;attenuation=Attenuation.LINEAR;volume=.2f;var pos=r.getPos().getCenter();x=pos.x;y=pos.y;z=pos.z;}
        @Override public boolean canStartSilent(){return true;}
        @Override public void tick(){
            var world=rotor.getWorld();float rpm=Math.abs(rotor.getAngularVelocity());
            if(world==null||Minecraft.getInstance().level!=world||!world.hasChunkAt(rotor.getPos())||!rotor.isController()||IedEntityBehaviour.get(world,rotor.getPos(),RotorBehaviour.TYPE)!=rotor||rpm<32){active.remove(rotor);stop();return;}
            var player=Minecraft.getInstance().player;
            if(player!=null){
                var nearest=new net.minecraft.core.BlockPos[]{rotor.getPos()};var pos=player.position();
                rotor.forEachSegment(segment->{if(segment.getPos().getCenter().distanceToSqr(pos)<nearest[0].getCenter().distanceToSqr(pos))nearest[0]=segment.getPos();});
                var center=nearest[0].getCenter();x=center.x;y=center.y;z=center.z;
            }
            volume=Mth.clamp(rpm/128f*.6f,0,1)*IedClientSettings.audioGain();pitch=Mth.clamp(rpm/136f,.5f,2f);
        }
    }
}
