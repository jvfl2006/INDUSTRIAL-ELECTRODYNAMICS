package io.github.jvfl2006.industrialelectrodynamics;

import java.util.Objects;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import io.github.jvfl2006.industrialelectrodynamics.physics.RemoteCableThermal;
import io.github.jvfl2006.industrialelectrodynamics.visual.CableVisual;

/** Durable IED cable physics and optional hanging-wire geometry, with no entity
 * or legacy solver reference. A missing payload is not a zero-resistance cable. */
record PhysicalCableSnapshot(UUID id,double resistance,RemoteCableThermal.State thermal,CableVisual visual) {
    PhysicalCableSnapshot {
        Objects.requireNonNull(id);Objects.requireNonNull(thermal);
        if(!Double.isFinite(resistance)||resistance<=0)throw new IllegalArgumentException("cable resistance");
        if(visual!=null&&!id.equals(visual.id()))throw new IllegalArgumentException("cable geometry identity");
    }
    CompoundTag save(){
        var tag=new CompoundTag();tag.putInt("Schema",1);tag.putUUID("Id",id);
        tag.putDouble("R",resistance);tag.put("Thermal",EmbeddedCableThermal.save(thermal));
        if(visual!=null)tag.put("Visual",visual.write());
        return tag;
    }
    static PhysicalCableSnapshot load(CompoundTag tag){
        if(!tag.contains("Schema",Tag.TAG_INT)||tag.getInt("Schema")!=1||!tag.hasUUID("Id")
            ||!tag.contains("R",Tag.TAG_DOUBLE)||!tag.contains("Thermal",Tag.TAG_COMPOUND)
            ||(tag.contains("Visual")&&!tag.contains("Visual",Tag.TAG_COMPOUND)))
            throw new IllegalArgumentException("invalid physical cable payload");
        return new PhysicalCableSnapshot(tag.getUUID("Id"),tag.getDouble("R"),
            EmbeddedCableThermal.load(tag.getCompound("Thermal")),
            tag.contains("Visual")?CableVisual.read(tag.getCompound("Visual")):null);
    }
}
