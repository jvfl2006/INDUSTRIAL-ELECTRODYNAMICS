package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;
import io.github.jvfl2006.industrialelectrodynamics.IndustrialElectrodynamics;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
/** One player break is one transaction. Never drops individual generated markers. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class LeviathanPickupEvents {
 private LeviathanPickupEvents(){}
 @SubscribeEvent(priority=EventPriority.LOWEST)
 public static void breakMachine(BlockEvent.BreakEvent event){
  if(!(event.getLevel() instanceof ServerLevel level))return;
  var be=level.getBlockEntity(event.getPos());
  LeviathanPartEntity controller=be instanceof LeviathanPartEntity part?part.assemblyController():be instanceof LeviathanProxyEntity proxy?proxy.assemblyController():null;
  if(controller==null||!controller.singleAssembly()||!controller.visualFormed())return;
  event.setCanceled(true);
  controller.pickUp(event.getPlayer());
 }
}
