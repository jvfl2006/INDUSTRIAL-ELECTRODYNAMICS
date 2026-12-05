package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile;
import io.github.jvfl2006.industrialelectrodynamics.physics.RemoteCableThermal;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Same detached thermal parameters and equations as the 129.3 cable model.
 * No entity access, no new physics and no physical-world writeback. */
final class EmbeddedCableThermal {
    private EmbeddedCableThermal(){}
    static CompoundTag save(RemoteCableThermal.State s){
        var n=new CompoundTag();n.putInt("Schema",1);n.putString("Profile",s.profile().name());
        n.putDouble("Length",s.length());n.putDouble("Temperature",s.temperature());
        n.putDouble("Capacity",s.capacity());n.putDouble("Cooling",s.cooling());
        n.putDouble("Ambient",s.ambient());n.putDouble("Threshold",s.threshold());
        n.putInt("Ticks",s.overheatTicks());n.putInt("Limit",s.limit());
        n.putBoolean("Insulation",s.insulationFailed());n.putBoolean("Conductor",s.conductorFailed());if(s.paidItems()>0)n.putInt("PaidItems",s.paidItems());
        return n;
    }
    static RemoteCableThermal.State load(CompoundTag n){
        if(!n.contains("Schema",Tag.TAG_INT)||n.getInt("Schema")!=1||!n.contains("Profile",Tag.TAG_STRING))
            throw new IllegalArgumentException("cable thermal schema");
        for(var key:new String[]{"Length","Temperature","Capacity","Cooling","Ambient","Threshold"})
            if(!n.contains(key,Tag.TAG_DOUBLE))throw new IllegalArgumentException("missing cable thermal "+key);
        for(var key:new String[]{"Ticks","Limit"})if(!n.contains(key,Tag.TAG_INT))throw new IllegalArgumentException(key);
        for(var key:new String[]{"Insulation","Conductor"})if(!n.contains(key,Tag.TAG_BYTE))throw new IllegalArgumentException(key);
        return new RemoteCableThermal.State(CableProfile.valueOf(n.getString("Profile")),
            n.getDouble("Length"),n.getDouble("Temperature"),n.getDouble("Capacity"),
            n.getDouble("Cooling"),n.getDouble("Ambient"),n.getDouble("Threshold"),
            n.getInt("Ticks"),n.getInt("Limit"),n.getBoolean("Insulation"),n.getBoolean("Conductor"),n.getInt("PaidItems"));
    }
    static boolean needsResistanceUpdate(double old,double target){
        return Math.abs(target-old)>Math.max(1e-9,old*.001);
    }
}
