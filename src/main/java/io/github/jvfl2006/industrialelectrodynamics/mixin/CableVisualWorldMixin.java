package io.github.jvfl2006.industrialelectrodynamics.mixin;
import java.util.Map;
import io.github.jvfl2006.industrialelectrodynamics.visual.CableVisualPart;
import net.minecraft.server.level.ServerLevel;
import org.patryk3211.powergrid.electricity.WorldNetworks;
import org.patryk3211.powergrid.electricity.sim.special.TransmissionLinePart;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=WorldNetworks.class,remap=false)
public abstract class CableVisualWorldMixin {
    @Shadow @Final private Map<WorldNetworks.PartId,TransmissionLinePart> lineParts;
    @Inject(method="postTick",at=@At("RETURN"),remap=false)
    private void ied$refreshLoadedGeometry(CallbackInfo ci){
        if(!(((WorldNetworks)(Object)this).world instanceof ServerLevel l)||l.getGameTime()%5!=0)return;
        for(var part:lineParts.values())if(part.owner!=null&&part instanceof CableVisualPart v)v.ied$refreshVisual();
    }
}
