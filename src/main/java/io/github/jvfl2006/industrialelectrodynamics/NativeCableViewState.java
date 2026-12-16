package io.github.jvfl2006.industrialelectrodynamics;

import java.util.Objects;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile;
import io.github.jvfl2006.industrialelectrodynamics.physics.RemoteCableThermal;
import io.github.jvfl2006.industrialelectrodynamics.visual.CableVisual;

/** A cable view is never the source of electrical truth. It carries identity,
 * physical installation metadata and the most recently acknowledged state. */
record NativeCableViewState(UUID id,CableSavedState installation,PhysicalCableSnapshot physical) {
    NativeCableViewState{
        Objects.requireNonNull(id);Objects.requireNonNull(installation);Objects.requireNonNull(physical);
        if(!id.equals(physical.id()))throw new IllegalArgumentException("cable identity mismatch");
        var material=NativeCableMaterial.fromItem(installation.item());var heat=physical.thermal();
        if(!compatible(material.profile(),heat.profile())||(heat.profile().legacy()&&heat.paidItems()!=installation.count()))
            throw new IllegalArgumentException("cable material mismatch");
        if(physical.visual()==null||installation.pointA()==null||!installation.pointA().equals(physical.visual().a())||!installation.pointB().equals(physical.visual().b()))
            throw new IllegalArgumentException("cable geometry mismatch");
    }
    static boolean compatible(CableProfile a,CableProfile b){return a.legacy()||b.legacy()?a==b:a.material==b.material&&a.areaMm2==b.areaMm2;}
    NativeCableViewState withPhysical(PhysicalCableSnapshot next){
        var heat=next.thermal();var old=installation;var visual=next.visual();
        if(visual==null)throw new IllegalArgumentException("missing native hanging geometry");
        var material=NativeCableMaterial.fromItem(old.item());
        if(heat.insulationFailed()&&material.profile()==CableProfile.IED_COPPER_16_INSULATED)
            material=NativeCableMaterial.of(CableProfile.IED_COPPER_16_BARE);
        else if(heat.insulationFailed()&&material.profile()==CableProfile.IED_COPPER_70_INSULATED)
            material=NativeCableMaterial.of(CableProfile.IED_COPPER_70);
        var replacement=new CableSavedState(old.a(),old.b(),material.item(),old.count(),old.color(),(float)heat.temperature(),
            Math.min(127,heat.overheatTicks()),heat.insulationFailed(),heat.conductorFailed(),net.minecraft.core.BlockPos.containing((visual.a().x+visual.b().x)*.5,visual.a().y,(visual.a().z+visual.b().z)*.5),visual.a(),visual.b());
        return new NativeCableViewState(id,replacement,next);
    }
    CompoundTag write(){
        var t=new CompoundTag();t.putInt("Schema",1);t.putUUID("Id",id);t.put("Installation",installation.write());t.put("Physical",physical.save());return t;
    }
    static NativeCableViewState read(CompoundTag t){
        if(t.getInt("Schema")!=1||!t.hasUUID("Id")||!t.contains("Installation",10)||!t.contains("Physical",10))throw new IllegalArgumentException("native cable view schema");
        return new NativeCableViewState(t.getUUID("Id"),CableSavedState.read(t.getCompound("Installation")),PhysicalCableSnapshot.load(t.getCompound("Physical")));
    }
    CableVisual visual(){return physical.visual();}
}
