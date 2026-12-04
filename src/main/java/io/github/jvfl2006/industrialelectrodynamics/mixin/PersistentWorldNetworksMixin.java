package io.github.jvfl2006.industrialelectrodynamics.mixin;
import io.github.jvfl2006.industrialelectrodynamics.PersistentGridRuntime;
import net.minecraft.world.level.Level;
import net.minecraft.nbt.CompoundTag;
import org.patryk3211.powergrid.electricity.WorldNetworks;
import org.patryk3211.powergrid.electricity.sim.node.OwnedFloatingNode;
import org.patryk3211.powergrid.electricity.wire.IWireEndpoint;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import java.util.Map;
import org.patryk3211.powergrid.electricity.sim.special.TransmissionLinePart;
import io.github.jvfl2006.industrialelectrodynamics.PersistentCablePart;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=WorldNetworks.class,remap=false)
public abstract class PersistentWorldNetworksMixin {
    @Shadow @Final private Map<WorldNetworks.PartId,TransmissionLinePart> lineParts;
    @Inject(method="postTick",at=@At("HEAD"),remap=false)
    private void ied$heatDetachedCables(CallbackInfo ci){
        if(!PersistentGridRuntime.enabled()||!(((WorldNetworks)(Object)this).world instanceof net.minecraft.server.level.ServerLevel))return;
        boolean enabled=ModdedConfigs.server().electricity.wireOverheating.get();
        for(var part:lineParts.values())if(part.owner==null&&part instanceof PersistentCablePart p)p.ied$thermalTick(enabled);
        if(!lineParts.isEmpty())((WorldNetworks)(Object)this).setDirty();
    }
    @Inject(method="readNbt",at=@At("HEAD"),remap=false)
    private void ied$beforeGraphRead(CompoundTag tag,CallbackInfo ci){PersistentGridRuntime.beforeGraphRead((WorldNetworks)(Object)this);}
    @Inject(method="readNbt",at=@At("RETURN"),remap=false)
    private void ied$afterGraphRead(CompoundTag tag,CallbackInfo ci){PersistentGridRuntime.afterGraphRead((WorldNetworks)(Object)this);}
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
