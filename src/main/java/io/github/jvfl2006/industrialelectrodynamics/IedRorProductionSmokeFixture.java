package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.base.IedBaseBlockEntity;
import io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.LeviathanProxyEntity;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

/** Diagnostic only, gated behind IED_ROR_PRODUCTION_SMOKE=1. Tests class
 * transformation with the ACTUAL published HBM JAR and optional absence. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class IedRorProductionSmokeFixture {
 private IedRorProductionSmokeFixture(){}
 @SubscribeEvent public static void onServerStarted(ServerStartedEvent event){
  if(!"1".equals(System.getenv("IED_ROR_PRODUCTION_SMOKE")))return;
  boolean hbm=ModList.get().isLoaded("hbm_m");
  try{
   Class<?> base=IedBaseBlockEntity.class;
   Class<?> proxy=LeviathanProxyEntity.class;
   if(hbm){
    Class<?> reader=Class.forName("com.hbm_m.api.redstoneoverradio.IRORValueProvider");
    Class<?> controller=Class.forName("com.hbm_m.api.redstoneoverradio.IRORInteractive");
    if(!reader.isAssignableFrom(base)||!controller.isAssignableFrom(base)
       ||!reader.isAssignableFrom(proxy)||!controller.isAssignableFrom(proxy))
      throw new IllegalStateException("HBM ROR mixins were not applied on original IED machines");
    for(String method:new String[]{"getFunctionInfo","provideRORValue","runRORFunction"}){
     if(java.util.Arrays.stream(base.getMethods()).noneMatch(m->m.getName().equals(method)))
      throw new IllegalStateException("Missing ROR method "+method);
    }
    System.out.println("IED_ROR_PRODUCTION_SMOKE_PASS: HBM interfaces attached to IED machines and Leviathan proxies");
   }else{
    if(java.util.Arrays.stream(base.getInterfaces()).anyMatch(t->t.getName().startsWith("com.hbm_m.")))
      throw new IllegalStateException("IED unexpectedly depends on HBM with mod absent");
    System.out.println("IED_ROR_PRODUCTION_SMOKE_PASS: standalone Forge without HBM");
   }
  }catch(Throwable error){
   System.err.println("IED_ROR_PRODUCTION_SMOKE_FAIL: "+error);
   throw new IllegalStateException("IED ROR production smoke failed",error);
  }
 }
}
