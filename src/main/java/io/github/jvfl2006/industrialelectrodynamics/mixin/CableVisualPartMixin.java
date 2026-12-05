package io.github.jvfl2006.industrialelectrodynamics.mixin;

import io.github.jvfl2006.industrialelectrodynamics.visual.*;
import io.github.jvfl2006.industrialelectrodynamics.IndustrialCableRuntime;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import org.patryk3211.powergrid.electricity.WorldNetworks;
import org.patryk3211.powergrid.electricity.sim.special.TransmissionLinePart;
import org.patryk3211.powergrid.electricity.wire.BaseWireEntity;
import org.patryk3211.powergrid.electricity.wire.HangingWireEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=TransmissionLinePart.class,remap=false)
public abstract class CableVisualPartMixin implements CableVisualPart {
    @Shadow public BaseWireEntity owner;
    @Shadow @Final private WorldNetworks global;
    @Shadow @Final public WorldNetworks.PartId persistentOwnerId;
    @Unique private CableVisual ied$visual;
    @Unique private static final String IED_VISUAL="IEDVisualV1";
    @Unique private void ied$publish(CableVisual next){
        if(!(global.world instanceof ServerLevel level))return;
        if(!java.util.Objects.equals(ied$visual,next)){
            if(ied$visual!=null&&(next==null||!ied$visual.id().equals(next.id())))CableVisualServer.remove(level,ied$visual.id());
            ied$visual=next;global.setDirty();
        }
        if(next!=null&&!next.routed())CableVisualServer.upsert(level,next);
    }
    @Unique private static CableVisual ied$captureVisual(HangingWireEntity h){
        var e=h.getWireEntry();
        if(e==null||h.terminalPos1==null||h.terminalPos2==null||h.curveParams==null)return null;
        try{return new CableVisual(h.getUUID(),h.terminalPos1,h.terminalPos2,e.horizontalCoefficient(),e.verticalCoefficient(),(float)e.wireThickness(),e.texture(),h.getColor()|0xff000000);}
        catch(IllegalArgumentException invalid){return null;}
    }
    @Override public CableVisual ied$visualSnapshot(){return ied$visual;}
    @Override public void ied$refreshVisual(){
        if(!(global.world instanceof ServerLevel)||!(persistentOwnerId instanceof WorldNetworks.SimpleId id))return;
        if(owner==null)return;var h=owner;
        if(h.isOverheated()||h.getPersistentData().getBoolean(IndustrialCableRuntime.CONDUCTOR_FAILED)){ied$publish(null);return;}
        var v=h instanceof HangingWireEntity hanging?ied$captureVisual(hanging):h instanceof org.patryk3211.powergrid.electricity.wire.BlockWireEntity routed?io.github.jvfl2006.industrialelectrodynamics.LegacyRoutedGeometry.capture(routed):null;
        if(v!=null&&v.id().equals(id.id())){
            if(IndustrialCableRuntime.failed(h))v=v.exposed();
            ied$publish(v);
        }
    }
    @Override public void ied$remoteAppearance(boolean insulationFailed,boolean conductorFailed){
        if(owner!=null||ied$visual==null)return;
        if(conductorFailed)ied$publish(null);
        else if(insulationFailed)ied$publish(ied$visual.exposed());
    }
    @Inject(method="unload",at=@At("HEAD"),remap=false)
    private void ied$beforeDetach(CallbackInfo ci){ied$refreshVisual();}
    @Inject(method="grab",at=@At("RETURN"),remap=false)
    private void ied$afterAttach(BaseWireEntity entity,WorldNetworks.PartId id,CallbackInfo ci){ied$refreshVisual();}
    @Inject(method="remove",at=@At("RETURN"),remap=false)
    private void ied$forget(CallbackInfo ci){ied$publish(null);}
    @Inject(method="toNbt",at=@At("RETURN"),remap=false)
    private void ied$save(CallbackInfoReturnable<CompoundTag> ci){
        ied$refreshVisual();if(ied$visual!=null)ci.getReturnValue().put(IED_VISUAL,ied$visual.write());
    }
    @Inject(method="uniquePart(Lnet/minecraft/nbt/CompoundTag;Lorg/patryk3211/powergrid/electricity/WorldNetworks;)Lorg/patryk3211/powergrid/electricity/sim/special/TransmissionLinePart;",at=@At("RETURN"),remap=false)
    private static void ied$load(CompoundTag tag,WorldNetworks world,CallbackInfoReturnable<TransmissionLinePart> ci){
        var part=ci.getReturnValue();
        if(!(world.world instanceof ServerLevel)||part==null||!tag.contains(IED_VISUAL,10)||!(part.persistentOwnerId instanceof WorldNetworks.SimpleId id))return;
        var self=(CableVisualPartMixin)(Object)part;
        if(self.ied$visual!=null||part.owner!=null)return;
        try{
            var v=CableVisual.read(tag.getCompound(IED_VISUAL));if(v.id().equals(id.id()))self.ied$publish(v);
        }catch(IllegalArgumentException invalid){/* Legacy/invalid visuals fall back to native entity rendering. */}
    }
}
