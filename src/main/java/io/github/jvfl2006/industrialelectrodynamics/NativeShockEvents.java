package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.patryk3211.powergrid.collections.ModdedDamageTypes;
/** Keep the native wire contact solver; only adjust its game damage for IED equipment. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class NativeShockEvents{
 @SubscribeEvent public static void shock(LivingHurtEvent event){
   var e=event.getEntity();
   if(e.level().isClientSide||!event.getSource().is(ModdedDamageTypes.ELECTROCUTION.key))return;
   if(!EntityArcTarget.eligible(e)){event.setCanceled(true);return;}
   event.setAmount(ElectricalContactEngine.nativeDamage(e,event.getAmount()));
   if(e.level() instanceof net.minecraft.server.level.ServerLevel l)ElectricalContactEngine.nativeFeedback(l,e,event.getAmount());
 }
}
