package io.github.jvfl2006.industrialelectrodynamics.mixin;

import io.github.jvfl2006.industrialelectrodynamics.client.CableVisibility;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.patryk3211.powergrid.electricity.wire.BlockWireEntity;
import org.patryk3211.powergrid.electricity.wire.HangingWireEntity;
import org.patryk3211.powergrid.electricity.wire.BaseWireEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Installed IED and Power Grid wires bypass the ordinary entity-distance cutoff.
 * PG already maintains geometry-aware bounding boxes and hanging-wire LOD.
 * Client-only: no solver, entity tracking, or world mutation. */
@Mixin(EntityRenderDispatcher.class)
public abstract class CableRenderDistanceMixin {
    @Inject(method={"shouldRender","m_114397_"}, at=@At("HEAD"),
            cancellable=true, remap=false)
    private void ied$cableVisibility(Entity entity, Frustum frustum,
            double cameraX, double cameraY, double cameraZ,
            CallbackInfoReturnable<Boolean> cir) {
        if (!(entity instanceof BaseWireEntity cable)
                || !(cable instanceof HangingWireEntity || cable instanceof BlockWireEntity)) return;
        if (cable.getWireEntry() == null) return;
        // Use PG's existing sag-aware/routed world-space bounding box, not the
        // entity midpoint. Leave partially initialized geometry to vanilla.
        if (cable instanceof HangingWireEntity hanging && hanging.curveParams == null) return;
        if (cable instanceof BlockWireEntity routed && routed.mainBoundingBox == null) return;
        var bounds = cable.getBoundingBoxForCulling().inflate(0.5);
        if (bounds.hasNaN() || bounds.getSize() == 0) return;
        int chunks = Minecraft.getInstance().options.getEffectiveRenderDistance();
        boolean visible = CableVisibility.withinChunkRange(cameraX, cameraZ,
                bounds.minX, bounds.minZ, bounds.maxX, bounds.maxZ, chunks);
        cir.setReturnValue(visible && (cable.noCulling || frustum.isVisible(bounds)));
    }
}
