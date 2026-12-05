package io.github.jvfl2006.industrialelectrodynamics;

import java.util.UUID;

/** Compatibility callers use the same polymorphic identity as the native owner. */
final class DeviceIdentity {
    private DeviceIdentity(){}
    static String type(IedDeviceBlockEntity e){return e.nativeDeviceType();}
    static UUID token(IedDeviceBlockEntity e){
        if(e.nativeDeviceType()==null)throw new IllegalArgumentException("device has no independent persistent identity");
        return e.nativeDeviceToken();
    }
    static boolean matchesView(IedDeviceBlockEntity e,UUID id,String kind){return e.matchesNativeIdentity(id,kind);}
}
