package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.nbt.CompoundTag;

/** Shared snapshot envelope. The family supplies its existing state codec and
 * optional dynamic footprint; no enumeration or loading of legacy classes. */
final class DeviceStateCapture {
    private DeviceStateCapture(){}
    static CompoundTag capture(IedDeviceBlockEntity e,CompoundTag previous){
        if(e.nativeDeviceType()==null)throw new IllegalArgumentException("device has no independent persistent model");
        var t=new CompoundTag();e.writeNativeInitialState(t);
        var f=PersistentGridFootprint.of(e);var status=f.verify(e.getLevel());
        boolean verified=status==PersistentGridFootprint.Status.COMPLETE;
        if(!verified&&status==PersistentGridFootprint.Status.UNLOADED&&previous!=null&&previous.getBoolean("IEDFootprintVerified")){
            try{verified=f.equals(PersistentGridFootprint.read(previous));}catch(IllegalArgumentException ignored){}
        }
        verified=verified&&e.nativeStructureReady();
        t.put("IEDFootprint",f.write());t.putBoolean("IEDFootprintVerified",verified);
        if(previous!=null&&previous.getBoolean("IEDStructureInvalidated"))t.putBoolean("IEDStructureInvalidated",true);
        return t;
    }
}
