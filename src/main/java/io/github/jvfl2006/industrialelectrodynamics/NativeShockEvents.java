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
   if(!(event.getEntity() instanceof Player p)||p.level().isClientSide||!event.getSource().is(ModdedDamageTypes.ELECTROCUTION.key))return;
   double factor=(SafetyGear.boots(p)?.45:1)*(SafetyGear.gloves(p)?.45:1)*(SafetyGear.wet(p)?1.35:1);
   event.setAmount((float)(event.getAmount()*factor));
 }
}
