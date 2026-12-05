package io.github.jvfl2006.industrialelectrodynamics.mixin;

import io.github.jvfl2006.industrialelectrodynamics.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import net.minecraft.nbt.CompoundTag;
import org.patryk3211.powergrid.electricity.WorldNetworks;
import org.patryk3211.powergrid.electricity.sim.special.TransmissionLinePart;
import org.patryk3211.powergrid.electricity.wire.BaseWireEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=TransmissionLinePart.class,remap=false)
public abstract class PersistentCablePartMixin implements PersistentCablePart {
    @Shadow public BaseWireEntity owner;
    @Unique private RemoteCableThermal.State ied$state;
    @Unique private CompoundTag ied$installationState;
    @Override public CompoundTag ied$installation(){return ied$installationState==null?null:ied$installationState.copy();}
    @Unique private static final String IED_THERMAL="IEDDetachedThermal";
    @Unique private TransmissionLinePart ied$self(){return (TransmissionLinePart)(Object)this;}
    @Unique private void ied$capture(){
        if(owner!=null&&IndustrialCableRuntime.captureProfile(owner)!=null&&owner instanceof CableThermalView v)
            ied$state=v.ied$captureThermal();
        if(owner!=null){var installation=LegacyCableInstallationCapture.capture(ied$self());if(installation!=null)ied$installationState=installation;}
    }
    @Inject(method="unload",at=@At("HEAD"),remap=false)
    private void ied$detach(CallbackInfo ci){if(PersistentGridRuntime.enabled())ied$capture();}
    @Inject(method="grab",at=@At("HEAD"),remap=false)
    private void ied$attach(BaseWireEntity entity,WorldNetworks.PartId id,CallbackInfo ci){
        if(!PersistentGridRuntime.enabled()||ied$state==null||owner!=null||!ied$self().persistentOwnerId.equals(id))return;
        var p=IndustrialCableRuntime.profile(entity);
        if(p!=null&&p.material==ied$state.profile().material&&p.areaMm2==ied$state.profile().areaMm2&&entity instanceof CableThermalView v)
            v.ied$restoreThermal(ied$state);
    }
    @Inject(method="toNbt",at=@At("RETURN"),remap=false)
    private void ied$write(CallbackInfoReturnable<CompoundTag> ci){
        if(PersistentGridRuntime.enabled())ied$capture();
        if(ied$installationState!=null)ci.getReturnValue().put("IEDInstallationV1",ied$installationState.copy());
        var s=ied$state;if(s==null)return;
        var n=new CompoundTag();n.putInt("Schema",1);n.putString("Profile",s.profile().name());
        n.putDouble("Length",s.length());n.putDouble("Temperature",s.temperature());n.putDouble("Capacity",s.capacity());
        n.putDouble("Cooling",s.cooling());n.putDouble("Ambient",s.ambient());n.putDouble("Threshold",s.threshold());
        n.putInt("Ticks",s.overheatTicks());n.putInt("Limit",s.limit());n.putBoolean("Insulation",s.insulationFailed());n.putBoolean("Conductor",s.conductorFailed());if(s.paidItems()>0)n.putInt("PaidItems",s.paidItems());
        ci.getReturnValue().put(IED_THERMAL,n);
    }
    @Inject(method="uniquePart(Lnet/minecraft/nbt/CompoundTag;Lorg/patryk3211/powergrid/electricity/WorldNetworks;)Lorg/patryk3211/powergrid/electricity/sim/special/TransmissionLinePart;",at=@At("RETURN"),remap=false)
    private static void ied$read(CompoundTag tag,WorldNetworks world,CallbackInfoReturnable<TransmissionLinePart> ci){
        if(tag.contains("IEDInstallationV1",10)){
            var installationOwner=(PersistentCablePartMixin)(Object)ci.getReturnValue();
            if(installationOwner.ied$installationState==null)installationOwner.ied$installationState=tag.getCompound("IEDInstallationV1").copy();
        }
        if(!tag.contains(IED_THERMAL,10))return;
        var self=(PersistentCablePartMixin)(Object)ci.getReturnValue();
        if(self.ied$state!=null)return;
        var n=tag.getCompound(IED_THERMAL);
        try{
            if(n.getInt("Schema")!=1)throw new IllegalArgumentException("schema");
            for(var k:new String[]{"Length","Temperature","Capacity","Cooling","Ambient","Threshold","Ticks","Limit"})if(!n.contains(k,99))throw new IllegalArgumentException(k);
            self.ied$state=new RemoteCableThermal.State(CableProfile.valueOf(n.getString("Profile")),n.getDouble("Length"),n.getDouble("Temperature"),n.getDouble("Capacity"),n.getDouble("Cooling"),n.getDouble("Ambient"),n.getDouble("Threshold"),n.getInt("Ticks"),n.getInt("Limit"),n.getBoolean("Insulation"),n.getBoolean("Conductor"),n.getInt("PaidItems"));
        }catch(IllegalArgumentException invalid){/* Unknown metadata remains non-simulated; do not invent a thermal profile. */}
    }
    @Override public RemoteCableThermal.State ied$apiThermal(){return ied$state;}
    @Override public void ied$thermalTick(boolean enabled){
        if(owner!=null||ied$state==null||ied$state.profile().legacy())return;
        var part=ied$self();var line=part.getLine();
        double i=part.isConverged()?part.current():0;
        var next=RemoteCableThermal.advance(ied$state,i,.05,enabled);ied$state=next;
        if((Object)this instanceof io.github.jvfl2006.industrialelectrodynamics.visual.CableVisualPart v)v.ied$remoteAppearance(next.insulationFailed(),next.conductorFailed());
        double old=part.getResistance(),target=next.resistance();
        if(Math.abs(target-old)<=Math.max(1e-9,old*.001))return;
        if(line==null){part.setResistance(target);return;}
        double total=line.getResistance()+target-old;
        if(Double.isFinite(total)&&total>0){part.setResistance(target);line.setResistance(total);}
    }
}
