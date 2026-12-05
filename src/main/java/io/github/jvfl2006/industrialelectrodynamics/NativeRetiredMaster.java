package io.github.jvfl2006.industrialelectrodynamics;

import java.util.Objects;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;

/** A destroyed remote multiblock master is identified by its persistent UUID,
 * not its coordinate alone. Keep this marker when its chunk is absent. */
record NativeRetiredMaster(UUID device,long position,String kind,PersistentGridFootprint footprint){
    NativeRetiredMaster{
        Objects.requireNonNull(device);Objects.requireNonNull(kind);Objects.requireNonNull(footprint);
        if(kind.isBlank()||footprint.master()!=position)throw new IllegalArgumentException("invalid retired master");
    }
    static NativeRetiredMaster of(EmbeddedPermanentGrid.Device spec){return new NativeRetiredMaster(spec.id(),spec.position(),spec.type(),PersistentGridFootprint.read(spec.state()));}
    boolean matches(UUID id,long pos,String type){return device.equals(id)&&position==pos&&kind.equals(type);}
    CompoundTag write(){var t=new CompoundTag();t.putUUID("Device",device);t.putLong("Position",position);t.putString("Kind",kind);t.put("IEDFootprint",footprint.write());return t;}
    static NativeRetiredMaster read(CompoundTag t){
        if(!t.hasUUID("Device")||!t.contains("Position",4)||!t.contains("Kind",8)||!t.contains("IEDFootprint",9))
            throw new IllegalArgumentException("invalid retired master schema");
        return new NativeRetiredMaster(t.getUUID("Device"),t.getLong("Position"),t.getString("Kind"),PersistentGridFootprint.read(t));
    }
}
