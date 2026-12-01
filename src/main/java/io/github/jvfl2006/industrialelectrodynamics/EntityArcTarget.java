package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
/** Fictional game interaction, uses only entity bounding boxes and the
 * existing game damage system. No biological or medical calculation. */
final class EntityArcTarget {
 static boolean eligible(LivingEntity e){return e.isAlive()&&!(e instanceof Player p&&(p.isCreative()||p.isSpectator()));}
 static Vec3 point(LivingEntity e,Vec3 origin){
  var b=e.getBoundingBox();return new Vec3(Math.max(b.minX,Math.min(b.maxX,origin.x)),Math.max(b.minY,Math.min(b.maxY,origin.y)),Math.max(b.minZ,Math.min(b.maxZ,origin.z)));
 }
}
