package io.github.jvfl2006.industrialelectrodynamics.mixin;

import java.util.Set;
import io.github.jvfl2006.industrialelectrodynamics.LegacyAuthorityBridge;
import org.patryk3211.powergrid.electricity.wire.BaseWireEntity;
import org.patryk3211.powergrid.electricity.wire.JunctionWireEndpoint;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Legacy holder removal normally merges or disconnects its surviving peers.
 * During explicit native projection keep holder removal and empty-entry
 * cleanup, but do not invoke either topology mutation on the fenced graph. */
@Mixin(value=JunctionWireEndpoint.class,remap=false)
public abstract class LegacyJunctionRetirementMixin {
    @Redirect(method="removeWireEntity",at=@At(value="INVOKE",target="Ljava/util/Set;size()I"),require=2,remap=false)
    private int ied$noAutoSpliceOnRetirement(Set<?> holders,BaseWireEntity holder){
        int size=holders.size();
        return LegacyAuthorityBridge.retiringJunctionHolder(holder)&&size>0?Math.max(3,size):size;
    }
}
