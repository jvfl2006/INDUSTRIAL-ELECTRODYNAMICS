package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import io.github.jvfl2006.industrialelectrodynamics.physics.GridProtection;
import io.github.jvfl2006.industrialelectrodynamics.physics.ContactPhysics;
final class ArcEffects{
 static void corona(ServerLevel level,Vec3 p,double joules,int tick){
  if(!Double.isFinite(joules)||joules<=0||tick%4!=0)return;
  RuntimeTelemetry.arc(level,io.github.jvfl2006.industrialelectrodynamics.api.RuntimeReadAccess.EventKind.CORONA_EMISSION,p,joules,false);
  float intensity=(float)Math.min(1,Math.log1p(joules)/8);
  var violet=new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(.42f,.24f,1f),.35f+.35f*intensity);
  level.sendParticles(violet,p.x,p.y,p.z,1+(int)(3*intensity),.07,.04,.07,.005);
  // Bound repeated one-shot audio while the continuous client sound is pending.
  if(tick%20==0)LabNetwork.corona(level,p,intensity);
  if(tick%8==0&&intensity>.45f)level.sendParticles(ParticleTypes.ELECTRIC_SPARK,p.x,p.y,p.z,1,.05,.04,.05,.015);
 }
 static void emit(ServerLevel level,BlockPos owner,Vec3 a,Vec3 b,double joules,int tick,boolean thermal){emit(level,owner,a,b,joules,tick,thermal,-1);}
 static void emit(ServerLevel level,BlockPos owner,Vec3 a,Vec3 b,double joules,int tick,boolean thermal,int directEntity){emit(level,owner,a,b,joules,tick,thermal,directEntity,false);}
 static void emit(ServerLevel level,BlockPos owner,Vec3 a,Vec3 b,double joules,int tick,boolean thermal,int directEntity,boolean rf){
   if(!Double.isFinite(joules)||joules<=0||a.distanceToSqr(b)>64)return;
   double intensity=Math.min(1,Math.log1p(joules)/8);
   LabNetwork.arc(level,owner,a,b,(float)intensity,joules);Vec3 mid=a.lerp(b,.5);
   RuntimeTelemetry.arc(level,io.github.jvfl2006.industrialelectrodynamics.api.RuntimeReadAccess.EventKind.ARC_EMISSION,a,joules,rf);
   // Sound and geometry are managed by the client from the same bounded arc packet.
   // A few endpoint sparks supplement the channel; no repeated flash/explosion sprites.
   if(tick%4==0&&intensity>.45)level.sendParticles(ParticleTypes.ELECTRIC_SPARK,b.x,b.y,b.z,2,.03,.03,.03,.025);
   if(thermal){var entities=level.getEntitiesOfClass(LivingEntity.class,new AABB(a,b).inflate(.4+intensity),EntityArcTarget::eligible);
     // A direct virtual target shares the same finite event budget; no second damage event.
     var weights=new java.util.LinkedHashMap<LivingEntity,Double>();double sum=0;
     for(var e:entities){double w=weight(level,e,a,b,directEntity);if(w>0){weights.put(e,w);sum+=w;}}
     for(var entry:weights.entrySet()){var e=entry.getKey();double absorbed=joules*entry.getValue()/Math.max(1,sum);
       ElectricalContactEngine.arc(level,e,absorbed,rf&&e.getId()==directEntity);
     }
   }
 }
 private static double weight(ServerLevel l,LivingEntity e,Vec3 a,Vec3 b,int direct){
  if(e.getId()==direct)return 1;
  Vec3 center=e.getBoundingBox().getCenter(),d=b.subtract(a);double t=d.lengthSqr()<1e-9?0:Math.max(0,Math.min(1,center.subtract(a).dot(d)/d.lengthSqr()));Vec3 p=a.add(d.scale(t));
  if(!DischargeTargetResolver.clear(l,p,center,null))return 0;
  return ContactPhysics.flashShare(center.distanceToSqr(p));
 }
}
