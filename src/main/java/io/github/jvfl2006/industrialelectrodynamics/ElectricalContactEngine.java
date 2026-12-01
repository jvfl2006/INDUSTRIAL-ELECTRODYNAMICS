package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
/** Shared game exposure adapter. Native event lacks energy metadata. */
final class ElectricalContactEngine {
 static void contact(ServerLevel l,LivingEntity e,double j,double body,double hz,ContactPhysics.Path path,ExposureProfile.Gear gear){
  if(!EntityArcTarget.eligible(e)||j<=0)return;
  float damage=ContactPhysics.damage(body,hz,gear.wet(),path);SafetyGear.wear(e,j);
  if(damage>.25f&&e.hurt(ElectricalDamage.source(l,path==ContactPhysics.Path.STEP?ElectricalDamage.STEP:ElectricalDamage.SHOCK),damage))effect(e,damage);
 }
 static void arc(ServerLevel l,LivingEntity e,double j,boolean rfDirect){
  if(!EntityArcTarget.eligible(e)||j<=0)return;var gear=SafetyGear.profile(e);
  float damage=(float)(GridProtection.gameDamage(j,false)*.45*ExposureProfile.arcFactor(gear,rfDirect));SafetyGear.wear(e,j);
  if(damage>.25f&&e.hurt(ElectricalDamage.source(l,ElectricalDamage.ARC),damage))effect(e,damage);
 }
 static float nativeDamage(LivingEntity e,float amount){return (float)(Math.max(0,amount)*ExposureProfile.nativeFactor(SafetyGear.profile(e)));}
 private static void effect(LivingEntity e,float damage){if(damage>=2)e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,10,0,false,false,true));}
}
