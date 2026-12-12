package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.LeviathanPartEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
/** Positional, state-driven original sound layers. No sound survives its source chunk. */
final class LeviathanSoundscape{
 private record Key(UUID owner,int anchor,int layer){}
 private static final Map<Key,Loop> ACTIVE=new HashMap<>();
 private static final Map<LeviathanPartEntity,Long> LAST_OBSERVED=new WeakHashMap<>();
 private static long lastCleanup=Long.MIN_VALUE;
 static void observe(LeviathanPartEntity e,String section){
  if(!section.equals("hp_ip")&&!section.equals("lp_b")&&!section.equals("bearing_2"))return;
  var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null||e.visualOwner()==null||mc.player.distanceToSqr(e.getBlockPos().getX()+.5,e.getBlockPos().getY()+.5,e.getBlockPos().getZ()+.5)>64*64)return;
  long tick=mc.level.getGameTime();Long last=LAST_OBSERVED.get(e);
  if(last!=null&&tick>=last&&tick-last<4)return;
  LAST_OBSERVED.put(e,tick);
  if(lastCleanup!=tick){ACTIVE.entrySet().removeIf(v->v.getValue().isStopped());lastCleanup=tick;}
  if(section.equals("hp_ip")){start(e,0,ElectricalSounds.LEVIATHAN_SHAFT.get());start(e,1,ElectricalSounds.LEVIATHAN_STEAM.get());start(e,3,ElectricalSounds.LEVIATHAN_ALARM.get());}
  else if(section.equals("lp_b"))start(e,0,ElectricalSounds.LEVIATHAN_SHAFT.get());
  else if(section.equals("bearing_2"))start(e,2,ElectricalSounds.LEVIATHAN_BEARING.get());
 }
 private static void start(LeviathanPartEntity e,int layer,SoundEvent event){
  if(ACTIVE.size()>=128||gain(e,layer)<.005)return;
  var key=new Key(e.visualOwner(),e.visualAnchorX(),layer);
  if(ACTIVE.containsKey(key))return;
  var sound=new Loop(e,layer,event);ACTIVE.put(key,sound);Minecraft.getInstance().getSoundManager().play(sound);
 }
 private static float gain(LeviathanPartEntity e,int layer){
  if(e.visualMaintenance())return 0;double rpm=Math.max(0,Math.min(1,e.visualRpm()/1500)),load=e.visualLoad(),flow=e.visualFlow();
  return (float)switch(layer){case 0->(.30+.12*load)*Math.sqrt(rpm);case 1->.32*flow;case 2->(.12+.08*load)*rpm;default->e.visualTripped()?.22:0;};
 }
 private static final class Loop extends AbstractTickableSoundInstance{
  private final LeviathanPartEntity source;private final int layer;
  Loop(LeviathanPartEntity e,int layer,SoundEvent event){super(event,SoundSource.BLOCKS,RandomSource.create());source=e;this.layer=layer;looping=true;delay=0;relative=false;x=e.getBlockPos().getX()+.5;y=e.getBlockPos().getY()+.5;z=e.getBlockPos().getZ()+.5;volume=.001f;pitch=.65f;}
  @Override public void tick(){
   var mc=Minecraft.getInstance();if(mc.level!=source.getLevel()||source.isRemoved()||!source.visualFormed()||mc.player==null||mc.player.distanceToSqr(x,y,z)>80*80 ){stop();return;}
   float target=gain(source,layer);
   volume+=(target-volume)*.15f;
   float targetPitch=layer==3?1f:(float)(.65+.65*Math.max(0,Math.min(1,source.visualRpm()/1500)));
   pitch+=(targetPitch-pitch)*.12f;
   if(target<.005f&&volume<.002f)stop();
  }
 }
}
