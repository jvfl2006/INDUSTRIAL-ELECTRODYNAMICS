package io.github.jvfl2006.industrialelectrodynamics.mixin;
import io.github.jvfl2006.industrialelectrodynamics.PersistentGridRuntime;
import net.minecraft.world.level.Level;
import org.patryk3211.powergrid.electricity.WorldNetworks;
import org.patryk3211.powergrid.electricity.sim.node.OwnedFloatingNode;
import org.patryk3211.powergrid.electricity.wire.IWireEndpoint;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=WorldNetworks.class,remap=false)
public abstract class PersistentWorldNetworksMixin {
    @Inject(method="preTick",at=@At("HEAD"),remap=false)
    private void ied$beforeSolve(CallbackInfo ci){PersistentGridRuntime.beforeSolve((WorldNetworks)(Object)this);}
    @Inject(method="nodeHolderUnloaded",at=@At("HEAD"),cancellable=true,remap=false)
    private void ied$preserveDetachedEnd(OwnedFloatingNode node,CallbackInfo ci){
        if(PersistentGridRuntime.detachedTerminal(((WorldNetworks)(Object)this).world,node.endpoint))ci.cancel();
    }
    // Scope validity expansion to graph tracing only. Physical wire geometry and block interactions
    // must still use the native loaded-world validity checks.
    @Redirect(method="traceTree",at=@At(value="INVOKE",target="Lorg/patryk3211/powergrid/electricity/wire/IWireEndpoint;isValid(Lnet/minecraft/world/level/Level;)Z"),remap=false)
    private boolean ied$traceDetachedEnd(IWireEndpoint endpoint,Level world){
        return endpoint.isValid(world)||PersistentGridRuntime.detachedTerminal(world,endpoint);
    }
}
