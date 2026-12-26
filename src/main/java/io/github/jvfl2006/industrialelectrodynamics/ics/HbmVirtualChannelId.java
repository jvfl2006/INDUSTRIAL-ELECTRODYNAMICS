package io.github.jvfl2006.industrialelectrodynamics.ics;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** A short, reserved HBM channel alias; a different owner cannot inherit a deleted binding. */
public final class HbmVirtualChannelId {
    private HbmVirtualChannelId(){}
    public static String of(UUID owner,String name){
        return "iedv."+UUID.nameUUIDFromBytes((owner.toString()+":"+name).getBytes(StandardCharsets.UTF_8))
            .toString().replace("-","").substring(0,24);
    }
    public static String controlOf(UUID owner,String name){
        return "iedc."+UUID.nameUUIDFromBytes(("ctrl:"+owner.toString()+":"+name).getBytes(StandardCharsets.UTF_8))
            .toString().replace("-","").substring(0,24);
    }
    /** Native HBM torch receiver uses Integer.parseInt; preserve integral spelling. */
    public static String wireValue(double value){
        if(!Double.isFinite(value))return null;
        if(value>=-0x1p63&&value<0x1p63&&value==(long)value)return Long.toString((long)value);
        return Double.toString(value);
    }
    public static boolean reserved(String name){return name!=null&&name.length()==29&&name.startsWith("iedv.")&&name.substring(5).matches("[a-f0-9]{24}");}
    public static boolean reservedControl(String name){return name!=null&&name.length()==29&&name.startsWith("iedc.")&&name.substring(5).matches("[a-f0-9]{24}");}
    public static boolean anyReserved(String name){return reserved(name)||reservedControl(name);}
}
