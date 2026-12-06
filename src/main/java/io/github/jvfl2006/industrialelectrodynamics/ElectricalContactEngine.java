package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;
/** Unified server-side game feedback. Solved contact and finite arc budgets
 * enter once. Native PG damage is left to its own solver/event, no fabricated
 * joules and no additional native damage. State is transient and bounded. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class ElectricalContactEngine {
 private static final int LIMIT=512;
 private static final Map<ServerLevel,Map<UUID,Entry>> WORLDS=new WeakHashMap<>();
 private static final class Entry {
  final EntityExposureState state=new EntityExposureState();
  double wear,damagePending;long lastDamage=Long.MIN_VALUE;boolean arc,step;
 }
 static boolean hasActive(ServerLevel level){var w=WORLDS.get(level);return w!=null&&!w.isEmpty();}
 private static Entry entry(ServerLevel l,LivingEntity e){
  var map=WORLDS.computeIfAbsent(l,k->new HashMap<>());var old=map.get(e.getUUID());if(old!=null)return old;
  if(map.size()>=LIMIT)return null;var next=new Entry();map.put(e.getUUID(),next);return next;
 }
 static void contact(ServerLevel l,LivingEntity e,double j,double body,double hz,ContactPhysics.Path path,ExposureProfile.Gear gear){
  if(!EntityArcTarget.eligible(e)||!Double.isFinite(j)||j<=0)return;
  float points=ContactPhysics.damage(body,hz,gear.wet(),path);
  RuntimeTelemetry.exposure(l,io.github.jvfl2006.industrialelectrodynamics.api.RuntimeReadAccess.EventKind.CONTACT_EXPOSURE,e,j,body,Double.NaN,false);
  var a=entry(l,e);
  if(a==null){SafetyGear.wear(e,j);if(points>.25f)e.hurt(ElectricalDamage.source(l,path==ContactPhysics.Path.STEP?ElectricalDamage.STEP:ElectricalDamage.SHOCK),points);return;}
  a.state.add(points*.75,points*.25*(1-.90*gear.thermal()));a.wear=Math.min(1e12,a.wear+j);a.step|=path==ContactPhysics.Path.STEP;
 }
 static void surface(ServerLevel l,LivingEntity e,double j,ExposureProfile.Gear gear){
  // Same fictional gameplay response as solved contact. A finite debited
  // surface reserve is the only energy source; RF frequency is unknown.
  var path=ContactPhysics.Path.HAND_GROUND;
  double body=Math.min(ExposureProfile.bodyShare(j,gear,false,path),ExposureProfile.bodyShare(j,gear,true,path))*(1-.88*gear.continuity());
  contact(l,e,j,body,Double.NaN,path,gear);
 }
 static void arc(ServerLevel l,LivingEntity e,double j,boolean rfDirect){
  if(!EntityArcTarget.eligible(e)||!Double.isFinite(j)||j<=0)return;var gear=SafetyGear.profile(e);
  double points=GridProtection.gameDamage(j,false)*.45*ExposureProfile.arcFactor(gear,rfDirect);
  RuntimeTelemetry.exposure(l,io.github.jvfl2006.industrialelectrodynamics.api.RuntimeReadAccess.EventKind.ARC_EXPOSURE,e,j,Double.NaN,Double.NaN,rfDirect);
  var a=entry(l,e);
  if(a==null){SafetyGear.wear(e,j);if(points>.25)e.hurt(ElectricalDamage.source(l,ElectricalDamage.ARC),(float)points);return;}
  a.state.add(rfDirect?points*.4:0,rfDirect?points*.6:points);a.wear=Math.min(1e12,a.wear+j);a.arc=true;
 }
 static float nativeDamage(LivingEntity e,float amount){return (float)(Math.max(0,amount)*ExposureProfile.nativeFactor(SafetyGear.profile(e)));}
 // Native events provide game damage only; feedback is not a second damage source.
 static void nativeFeedback(ServerLevel l,LivingEntity e,float amount){
  if(amount<=0||!EntityArcTarget.eligible(e))return;
  RuntimeTelemetry.exposure(l,io.github.jvfl2006.industrialelectrodynamics.api.RuntimeReadAccess.EventKind.NATIVE_DAMAGE_FEEDBACK,e,Double.NaN,Double.NaN,amount,false);
  if(amount>=2)e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,10,0,false,false,true));
 }
 @SubscribeEvent public static void tick(TickEvent.LevelTickEvent ev){
  if(ev.phase!=TickEvent.Phase.END||!(ev.level instanceof ServerLevel l)||NativeAuthorityRuntime.suppressed(l)&&!NativeAuthorityRuntime.durableOwns(l))return;
  var map=WORLDS.get(l);if(map==null)return;long tick=l.getGameTime();
  var iter=map.entrySet().iterator();
  while(iter.hasNext()){
   var pair=iter.next();var a=pair.getValue();
   if(!(l.getEntity(pair.getKey()) instanceof LivingEntity e)||!EntityArcTarget.eligible(e)){iter.remove();continue;}
   var f=a.state.tick(true);
   // Coalesce concurrent IED events, including those during vanilla hurt cooldown.
   a.damagePending=Math.min(40,a.damagePending+f.damage());
   if(a.wear>=1e4){SafetyGear.wear(e,a.wear);a.wear=0;}
   if(a.damagePending>=.25&&(a.lastDamage==Long.MIN_VALUE||tick-a.lastDamage>=10)){
    var type=a.arc?ElectricalDamage.ARC:a.step?ElectricalDamage.STEP:ElectricalDamage.SHOCK;
    if(e.hurt(ElectricalDamage.source(l,type),(float)a.damagePending)){a.damagePending=0;a.lastDamage=tick;a.arc=a.step=false;}
   }
   if(f.slowTicks()>0&&tick%5==0)e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,f.slowTicks(),f.slowLevel(),false,false,true));
   if(f.sparks()&&tick%4==0)l.sendParticles(ParticleTypes.ELECTRIC_SPARK,e.getX(),e.getY()+e.getBbHeight()*.55,e.getZ(),3,.18,.25,.18,.02);
   if(f.smoke()&&tick%8==0)l.sendParticles(ParticleTypes.SMOKE,e.getX(),e.getY()+e.getBbHeight()*.65,e.getZ(),2,.14,.15,.14,.01);
   if(a.state.idle()){iter.remove();}
  }
 }
}
