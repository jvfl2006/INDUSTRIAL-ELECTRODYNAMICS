package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import io.github.jvfl2006.industrialelectrodynamics.physics.WindingGeometry;
import java.util.HashSet;

/** Game save/UI preferences for a temporarily dismantled supervisor.
 * Never retains current, voltage, energy or solver history. A preference
 * follows an identical physical winding identity, not a slot number. */
final class SupervisorSettings {
    static final String KEY="windingPreferences";
    private SupervisorSettings(){}
    static void validate(CompoundTag n){
        if(!n.contains(KEY))return;
        if(!n.contains(KEY,9)||n.getBoolean("formed"))throw new IllegalArgumentException("invalid winding preferences");
        var list=n.getList(KEY,10);if(list.size()>EmbeddedSupervisorDevice.MAX_COILS)throw new IllegalArgumentException("too many preferences");
        var seen=new HashSet<Long>();
        for(var tag:list){
            var c=(CompoundTag)tag;
            int sections=c.getInt("sections"),turns=c.getInt("turnsOverride");
            if(c.contains("conductorMm2")&&(!c.contains("conductorMm2",99)||!Double.isFinite(c.getDouble("conductorMm2"))||c.getDouble("conductorMm2")<6||c.getDouble("conductorMm2")>2500))throw new IllegalArgumentException("invalid conductor preference");
            if(c.contains("insulationClass")){if(!c.contains("insulationClass",8))throw new IllegalArgumentException("invalid insulation preference");ElectricalClass.valueOf(c.getString("insulationClass"));}
            if(!c.contains("pos",4)||!c.contains("secondary",1)||(!c.contains("turnsOverride",3)&&!c.contains("insulationClass",8)&&!c.contains("conductorMm2",99))||sections<1||sections>384||
               (c.contains("turnsOverride")&&(!c.contains("turnsOverride",3)||turns<10||turns>NativeWindingTopology.capacity(c)))||!seen.add(c.getLong("pos"))||!validMembers(c))
                throw new IllegalArgumentException("invalid winding preference");
        }
    }
    private static boolean validMembers(CompoundTag c){
        var members=c.getList("members",10);
        if(members.size()!=c.getInt("sections"))return false;
        var seen=new HashSet<java.util.UUID>();
        for(var tag:members){var m=(CompoundTag)tag;if(!m.hasUUID("id")||!seen.add(m.getUUID("id")))return false;}
        return true;
    }
    static void remember(CompoundTag n){
        if(!n.getBoolean("formed"))return;
        var list=new ListTag();
        for(var tag:n.getList("coils",10)){
            var c=(CompoundTag)tag;
            if((c.contains("turnsOverride",3)||c.contains("insulationClass",8)||c.contains("conductorMm2",99))&&validMembers(c))list.add(c.copy());
        }
        if(list.isEmpty())n.remove(KEY);else n.put(KEY,list);
    }
    static CompoundTag restore(CompoundTag settings,CompoundTag candidate){
        var result=candidate.copy();
        for(var tag:result.getList("coils",10)){
            var c=(CompoundTag)tag;
            for(var value:settings.getList(KEY,10)){
                var old=(CompoundTag)value;
                if(c.getLong("pos")==old.getLong("pos")&&c.getBoolean("secondary")==old.getBoolean("secondary")&&
                   c.getInt("sections")==old.getInt("sections")&&c.getList("members",10).equals(old.getList("members",10))&&
                   validMembers(c)){
                    if(old.contains("turnsOverride",3))c.putInt("turnsOverride",old.getInt("turnsOverride"));
                    if(old.contains("insulationClass",8))c.putString("insulationClass",old.getString("insulationClass"));
                    if(old.contains("conductorMm2",99))c.putDouble("conductorMm2",old.getDouble("conductorMm2"));break;
                }
            }
        }
        return result;
    }
}
