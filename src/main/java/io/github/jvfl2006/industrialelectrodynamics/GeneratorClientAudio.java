package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.rotor.RotorBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
final class GeneratorClientAudio {
    private static final Map<RotorBehaviour,Loop> active=new IdentityHashMap<>();
    static void play(RotorBehaviour rotor){
        var r=rotor.getControllerOrThis();if(!r.isController()||Math.abs(r.getAngularVelocity())<32||active.containsKey(r)||r.getWorld()==null)return;
        var sound=new Loop(r);active.put(r,sound);Minecraft.getInstance().getSoundManager().play(sound);
    }
    private static final class Loop extends AbstractTickableSoundInstance{
        final RotorBehaviour rotor;
        Loop(RotorBehaviour r){super(ElectricalSounds.GENERATOR.get(),SoundSource.AMBIENT,r.getWorld().random);rotor=r;looping=true;delay=0;attenuation=Attenuation.LINEAR;volume=.01f;var pos=r.getPos().getCenter();x=pos.x;y=pos.y;z=pos.z;}
        @Override public boolean canStartSilent(){return true;}
        @Override public void tick(){
            var world=rotor.getWorld();float rpm=Math.abs(rotor.getAngularVelocity());
            if(world==null||Minecraft.getInstance().level!=world||!world.hasChunkAt(rotor.getPos())||!rotor.isController()||BlockEntityBehaviour.get(world,rotor.getPos(),RotorBehaviour.TYPE)!=rotor||rpm<32){active.remove(rotor);stop();return;}
            volume=Mth.clamp(rpm/128f*.6f,0,1);pitch=Mth.clamp(rpm/136f,.5f,2f);
        }
    }
}
