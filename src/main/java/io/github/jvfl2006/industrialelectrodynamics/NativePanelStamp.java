package io.github.jvfl2006.industrialelectrodynamics;

import java.util.Objects;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

/** Session identity carried with native panel requests. A coordinate alone is
 * not enough to identify a device after replacement or world change. */
record NativePanelStamp(ResourceLocation dimension,UUID generation,UUID device,long position){
    static final String KEY="IEDNativePanel";
    NativePanelStamp{
        Objects.requireNonNull(dimension);Objects.requireNonNull(generation);Objects.requireNonNull(device);
    }
    CompoundTag write(){
        var t=new CompoundTag();t.putString("Dimension",dimension.toString());t.putUUID("Generation",generation);t.putUUID("Device",device);t.putLong("Position",position);return t;
    }
    static NativePanelStamp read(CompoundTag t){
        if(t==null||!t.contains("Dimension",8)||!t.hasUUID("Generation")||!t.hasUUID("Device")||!t.contains("Position",4))
            throw new IllegalArgumentException("missing or malformed native panel identity");
        var dim=ResourceLocation.tryParse(t.getString("Dimension"));
        if(dim==null||t.getString("Dimension").isBlank())throw new IllegalArgumentException("invalid panel dimension");
        return new NativePanelStamp(dim,t.getUUID("Generation"),t.getUUID("Device"),t.getLong("Position"));
    }
    void require(CompoundTag supplied){
        if(!equals(read(supplied)))throw new IllegalArgumentException("native panel is stale; reopen equipment");
    }
}
