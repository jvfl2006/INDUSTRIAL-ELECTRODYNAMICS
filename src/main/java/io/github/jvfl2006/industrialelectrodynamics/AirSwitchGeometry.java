package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.physics.MotionProfile;
import io.github.jvfl2006.industrialelectrodynamics.physics.SwitchArcGeometry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Mechanical geometry shared by the loaded equipment and detached circuits.
 * Uses model dimensions, not a fixed gap captured before chunk eviction. */
record AirSwitchGeometry(double hingeMetres,boolean twoBlades) {
    AirSwitchGeometry {
        if(!Double.isFinite(hingeMetres)||hingeMetres<=0||hingeMetres>64)
            throw new IllegalArgumentException("invalid air switch dimensions");
    }
    static AirSwitchGeometry of(LargeEquipmentLayout layout){
        return new AirSwitchGeometry(layout==null?MotionProfile.BLADE_LENGTH/16:
            layout.portPoint(0).distanceTo(layout.portPoint(1))/16,layout!=null);
    }
    double gap(int motion){return SwitchArcGeometry.gap(hingeMetres,motion/(double)MotionProfile.STEPS,twoBlades);}
    void write(CompoundTag n){n.putDouble("hingeMetres",hingeMetres);n.putBoolean("twoBlades",twoBlades);}
    static AirSwitchGeometry read(GridKind kind,CompoundTag root){
        if(!kind.airSwitch)throw new IllegalArgumentException("not an air switch");
        var n=root.getCompound("IEDGrid");
        if(n.contains("hingeMetres")||n.contains("twoBlades")){
            if(!n.contains("hingeMetres",99)||!n.contains("twoBlades",Tag.TAG_BYTE))
                throw new IllegalArgumentException("incomplete air switch dimensions");
            var geometry=new AirSwitchGeometry(n.getDouble("hingeMetres"),n.getBoolean("twoBlades"));
            if(!geometry.equals(of(geometry.twoBlades()?LargeEquipmentLayout.of(kind):null)))
                throw new IllegalArgumentException("air switch geometry disagrees with model");
            return geometry;
        }
        // Earlier worlds never had detached air switches. For old payloads use
        // the recorded master footprint, not an arbitrary 1 metre gap.
        var footprint=root.getList("IEDFootprint",Tag.TAG_COMPOUND);
        boolean large=!footprint.isEmpty()&&footprint.getCompound(0).getInt("Large")==1;
        var layout=large?LargeEquipmentLayout.of(kind):null;
        if(large&&layout==null)throw new IllegalArgumentException("unknown large air switch");
        return of(layout);
    }
}
