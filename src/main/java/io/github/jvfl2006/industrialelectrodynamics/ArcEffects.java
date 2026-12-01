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
  if(!Double.isFinite(joules)||joules<=0||tick%2!=0)return;
  level.sendParticles(ParticleTypes.ELECTRIC_SPARK,p.x,p.y,p.z,Math.min(4,1+(int)Math.log1p(joules)),.05,.04,.05,.015);
 }
 static void emit(ServerLevel level,BlockPos owner,Vec3 a,Vec3 b,double joules,int tick,boolean thermal){emit(level,owner,a,b,joules,tick,thermal,-1);}
 static void emit(ServerLevel level,BlockPos owner,Vec3 a,Vec3 b,double joules,int tick,boolean thermal,int directEntity){
   if(!Double.isFinite(joules)||joules<=0||a.distanceToSqr(b)>64)return;
   double intensity=Math.min(1,Math.log1p(joules)/8);
   LabNetwork.arc(level,owner,a,b,(float)intensity);Vec3 mid=a.lerp(b,.5);
   // Sound and geometry are managed by the client from the same bounded arc packet.
   // A few endpoint sparks supplement the channel; no repeated flash/explosion sprites.
   if(tick%4==0&&intensity>.45)level.sendParticles(ParticleTypes.ELECTRIC_SPARK,b.x,b.y,b.z,2,.03,.03,.03,.025);
   if(thermal){var entities=level.getEntitiesOfClass(LivingEntity.class,new AABB(a,b).inflate(.4+intensity),EntityArcTarget::eligible);
     // A direct virtual target shares the same finite event budget; no second damage event.
     double sum=0;for(var e:entities)sum+=weight(e,mid,directEntity);
     for(var e:entities){double absorbed=joules*weight(e,mid,directEntity)/Math.max(1,sum);
       boolean protection=e instanceof Player p&&SafetyGear.suit(p);float damage=GridProtection.gameDamage(absorbed,protection)*.45f;
       if(damage>.25f){e.hurt(ElectricalDamage.source(level,ElectricalDamage.ARC),damage);if(e instanceof Player p)SafetyGear.wear(p,absorbed);}
     }
   }
 }
 private static double weight(LivingEntity e,Vec3 mid,int direct){return e.getId()==direct?1:ContactPhysics.flashShare(e.getBoundingBox().getCenter().distanceToSqr(mid));}
}
