package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class IedCableClientRegistration {
    @SubscribeEvent public static void clientSetup(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent event){
        if(net.minecraftforge.fml.ModList.get().isLoaded("ponder"))event.enqueueWork(GeneratorPonderPlugin::registerOptional);
    }
    @SubscribeEvent public static void models(net.minecraftforge.client.event.ModelEvent.RegisterAdditional event){
        GeneratorMachineRenderer.registerModels(event);
    }
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event){
        event.registerBlockEntityRenderer(GeneratorRegistry.ROTOR_ENTITY.get(),GeneratorRotorRenderer::new);
        event.registerBlockEntityRenderer(GeneratorRegistry.CLUTCH_ENTITY.get(),GeneratorMachineRenderer.Clutch::new);
        event.registerBlockEntityRenderer(GeneratorRegistry.ELECTRIC_ENTITY.get(),GeneratorMachineRenderer.Commutator::new);
        event.registerEntityRenderer(IedCableEntities.NATIVE_HANGING.get(),io.github.jvfl2006.industrialelectrodynamics.visual.NativeHangingCableRenderer::new);
        event.registerEntityRenderer(IedCableEntities.COLLECTOR_COLLIDER.get(),IndustrialCollectorCollisionRenderer::new);
    }
}
