package io.github.jvfl2006.industrialelectrodynamics.mixin;
import java.util.List;
import net.minecraft.world.entity.LivingEntity;
import org.patryk3211.powergrid.electricity.wire.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
/** Hanging and routed contacts belong to IED; other native wire types remain upstream. */
@Mixin(value=EntityWireInteraction.class,remap=false)
public abstract class HangingContactMixin {
 @ModifyVariable(method="wireTouching",at=@At("HEAD"),argsOnly=true,ordinal=0,remap=false)
 private static List<LivingEntity> ied$contacts(List<LivingEntity> entities,WireEntity wire,List<LivingEntity> original){
  return io.github.jvfl2006.industrialelectrodynamics.DischargeConductors.supported(wire)?List.of():entities;
 }
}
