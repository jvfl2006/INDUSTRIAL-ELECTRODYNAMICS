package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;

/**
 * Localized server-driven vent FX; runs only during an operator-triggered discharge.
 * No client polling, persistent particle entities or forced chunk loads.
 */
public final class LeviathanReliefEffects {
 private LeviathanReliefEffects(){}
 public static void open(ServerLevel level,BlockPos vent){
  level.playSound(null,vent,ElectricalSounds.LEVIATHAN_VENT_OPEN.get(),SoundSource.BLOCKS,1.6f,.93f);
  level.sendParticles(ParticleTypes.POOF,vent.getX()+.5,vent.getY()+.15,vent.getZ()+.5,8,.18,.06,.18,.16);
 }
 public static void step(ServerLevel level,BlockPos vent,int ventedMb,int ticksRemaining){
  if(ventedMb<=0)return;
  // White upward jet: stronger discharge generates a visibly denser plume.
  int strength=Math.max(4,Math.min(12,4+(int)Math.sqrt(ventedMb/1200.0)));
  double x=vent.getX()+.5,y=vent.getY()+.2,z=vent.getZ()+.5;
  level.sendParticles(ParticleTypes.CLOUD,x,y,z,strength,.12,.20,.12,.17);
  level.sendParticles(ParticleTypes.POOF,x,y+.45,z,Math.max(2,strength/3),.28,.34,.28,.055);
  if(ticksRemaining%20==0)
   level.playSound(null,vent,ElectricalSounds.LEVIATHAN_VENT_HISS.get(),SoundSource.BLOCKS,1.3f,
     .92f+Math.min(.12f,(float)ventedMb/1_000_000f));
 }
 public static void close(ServerLevel level,BlockPos vent){
  level.sendParticles(ParticleTypes.CLOUD,vent.getX()+.5,vent.getY()+.28,vent.getZ()+.5,8,.15,.3,.15,.07);
  level.playSound(null,vent,ElectricalSounds.LEVIATHAN_VENT_CLOSE.get(),SoundSource.BLOCKS,1.3f,1.0f);
 }
}
