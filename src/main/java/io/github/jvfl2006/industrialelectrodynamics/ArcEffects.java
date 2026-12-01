package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import io.github.jvfl2006.industrialelectrodynamics.physics.GridProtection;
import io.github.jvfl2006.industrialelectrodynamics.physics.ContactPhysics;
final class ArcEffects{
 static void emit(ServerLevel level,BlockPos owner,Vec3 a,Vec3 b,double joules,int tick,boolean thermal){
   if(!Double.isFinite(joules)||joules<=0||a.distanceToSqr(b)>64)return;
   double intensity=Math.min(1,Math.log1p(joules)/8);
   LabNetwork.arc(level,owner,a,b,(float)intensity);Vec3 mid=a.lerp(b,.5);
   // Sound and geometry are managed by the client from the same bounded arc packet.
   // A few endpoint sparks supplement the channel; no repeated flash/explosion sprites.
   if(tick%4==0&&intensity>.45)level.sendParticles(ParticleTypes.ELECTRIC_SPARK,b.x,b.y,b.z,2,.03,.03,.03,.025);
   if(thermal){var players=level.getEntitiesOfClass(Player.class,new AABB(a,b).inflate(.4+intensity),q->!q.isCreative()&&!q.isSpectator());double sum=0;for(Player p:players)sum+=ContactPhysics.flashShare(p.position().distanceToSqr(mid));for(Player p:players){double absorbed=joules*ContactPhysics.flashShare(p.position().distanceToSqr(mid))/Math.max(1,sum);float damage=GridProtection.gameDamage(absorbed,SafetyGear.suit(p))*.45f;
       if(damage>.25f){p.hurt(ElectricalDamage.source(level,ElectricalDamage.ARC),damage);SafetyGear.wear(p,absorbed);}
   }}
 }
}
