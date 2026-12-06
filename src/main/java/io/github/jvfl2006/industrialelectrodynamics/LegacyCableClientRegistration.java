package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraftforge.client.event.EntityRenderersEvent;
import io.github.jvfl2006.industrialelectrodynamics.visual.IedHangingCableRenderer;
/** Loaded only on the client of the comparative PG build. */
final class LegacyCableClientRegistration {
    static void register(EntityRenderersEvent.RegisterRenderers event){
        event.registerEntityRenderer(IedHangingCableEntity.HANGING.get(),IedHangingCableRenderer::new);
    }
}
