package io.github.jvfl2006.industrialelectrodynamics.mixin;
import io.github.jvfl2006.industrialelectrodynamics.PersistentGridRuntime;
import io.github.jvfl2006.industrialelectrodynamics.WorldTopologyRuntime;
import net.minecraft.world.level.Level;
import net.minecraft.nbt.CompoundTag;
import org.patryk3211.powergrid.electricity.WorldNetworks;
import org.patryk3211.powergrid.electricity.sim.node.OwnedFloatingNode;
import org.patryk3211.powergrid.electricity.wire.IWireEndpoint;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import java.util.Map;
import java.util.List;
import io.github.jvfl2006.industrialelectrodynamics.StartupLineReplay;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.patryk3211.powergrid.electricity.wire.BlockWireEndpoint;
import net.minecraft.server.level.ServerLevel;
import org.patryk3211.powergrid.electricity.sim.special.TransmissionLinePart;
import io.github.jvfl2006.industrialelectrodynamics.PersistentCablePart;
import org.patryk3211.powergrid.collections.ModdedConfigs;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=WorldNetworks.class,remap=false)
public abstract class PersistentWorldNetworksMixin implements io.github.jvfl2006.industrialelectrodynamics.GridGraphReadView, io.github.jvfl2006.industrialelectrodynamics.EmbeddedWorldGraphView {
    @Shadow @Final private Map<WorldNetworks.PartId,TransmissionLinePart> lineParts;
    @Override public java.util.Collection<TransmissionLinePart> ied$worldBridgeParts(){
        return List.copyOf(lineParts.values());
    }
    @Override public io.github.jvfl2006.industrialelectrodynamics.api.DeviceReadAccess.GraphObservation ied$apiGraph(){
        return io.github.jvfl2006.industrialelectrodynamics.PowerGridGraphReader.graph((WorldNetworks)(Object)this,lineParts.values());
    }
    @Override public io.github.jvfl2006.industrialelectrodynamics.api.DeviceReadAccess.TerminalObservation ied$apiTerminal(io.github.jvfl2006.industrialelectrodynamics.api.DeviceReadAccess.TerminalRef terminal){
        return io.github.jvfl2006.industrialelectrodynamics.PowerGridGraphReader.terminal((WorldNetworks)(Object)this,terminal);
    }
    @Override public io.github.jvfl2006.industrialelectrodynamics.api.DeviceReadAccess.CableList ied$apiCables(io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess.Location location){
        return io.github.jvfl2006.industrialelectrodynamics.PowerGridGraphReader.cables(location,lineParts.values());
    }
    @Inject(method={"registerPart","unregisterPart"},at=@At("RETURN"),remap=false)
    private void ied$topologyChanged(WorldNetworks.PartId id,TransmissionLinePart part,CallbackInfo ci){
        if(((WorldNetworks)(Object)this).world instanceof ServerLevel level)WorldTopologyRuntime.changed(level);
    }
    @Inject(method="postTick",at=@At("HEAD"),cancellable=true,remap=false)
    private void ied$heatDetachedCables(CallbackInfo ci){
        if(io.github.jvfl2006.industrialelectrodynamics.NativeAuthorityRuntime.suppressed(((WorldNetworks)(Object)this).world)){ci.cancel();return;}
        if(!PersistentGridRuntime.enabled()||!(((WorldNetworks)(Object)this).world instanceof net.minecraft.server.level.ServerLevel))return;
        boolean enabled=ModdedConfigs.server().electricity.wireOverheating.get();
        for(var part:lineParts.values())if(part.owner==null&&part instanceof PersistentCablePart p)p.ied$thermalTick(enabled);
        if(!lineParts.isEmpty())((WorldNetworks)(Object)this).setDirty();
    }
    @Inject(method="readNbt",at=@At("HEAD"),remap=false)
    private void ied$beforeGraphRead(CompoundTag tag,CallbackInfo ci){PersistentGridRuntime.beforeGraphRead((WorldNetworks)(Object)this);}
    @Inject(method="readNbt",at=@At("RETURN"),remap=false)
    private void ied$afterGraphRead(CompoundTag tag,CallbackInfo ci){PersistentGridRuntime.afterGraphRead((WorldNetworks)(Object)this);
        if(((WorldNetworks)(Object)this).world instanceof ServerLevel level)WorldTopologyRuntime.changed(level);
    }
    @Inject(method="preTick",at=@At("HEAD"),cancellable=true,remap=false)
    private void ied$beforeSolve(CallbackInfo ci){
        var graph=(WorldNetworks)(Object)this;
        if(io.github.jvfl2006.industrialelectrodynamics.NativeAuthorityRuntime.beforeLegacyTick(graph)){ci.cancel();return;}
        PersistentGridRuntime.beforeSolve(graph);
        var anchors=PersistentGridRuntime.startupReplayAnchors(graph);
        if(anchors.isEmpty()||!(graph.world instanceof ServerLevel level))return;
        // Reuse native saved parts and native transmission-line construction.
        // Loaded invalid endpoints are not resurrected. Unloaded block endpoints
        // may use their existing saved placeholders, without loading terrain.
        var result=StartupLineReplay.replay(anchors,List.copyOf(lineParts.values()),
            TransmissionLinePart::getEndpoint1,TransmissionLinePart::getEndpoint2,
            ep->ep instanceof BlockWireEndpoint block
                &&(level.hasChunkAt(block.getPos())?block.isValid(level):graph.globalExternalNodes.containsKey(ep)),
            part->part.getLine()!=null,
            part->{
                if(part.getEndpoint1().getNode(level)==null||part.getEndpoint2().getNode(level)==null)return false;
                return ied$makeSavedLine(part);
            },4096);
        if(result.attempted()>0||result.deferred()>0)
            com.mojang.logging.LogUtils.getLogger().info("IED startup saved lines: anchors={}, visited={}, attempted={}, resolved={}, deferred={}",
                anchors.size(),result.visited(),result.attempted(),result.resolved(),result.deferred());
    }
    @Invoker(value="makeTransmissionLine",remap=false)
    protected abstract boolean ied$makeSavedLine(TransmissionLinePart part);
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
