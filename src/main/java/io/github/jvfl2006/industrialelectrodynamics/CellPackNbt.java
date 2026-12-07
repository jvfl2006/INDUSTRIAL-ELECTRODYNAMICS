package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.battery.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

/** Strict versioned persistence for manufactured-cell assemblies. Never infer charge
 * from a design or silently repair missing group data. */
final class CellPackNbt {
    static final int SCHEMA=1;
    private CellPackNbt(){}
    static CompoundTag design(CellPackDesign d){
        d.compile();var t=new CompoundTag();t.putInt("schema",SCHEMA);t.putString("chemistry",d.chemistry().name());
        t.putString("case",d.enclosure().name());t.putInt("series",d.series());t.putInt("parallel",d.parallel());
        t.putInt("clearance",d.clearanceMm());t.putInt("busbar",d.busbarMm2());
        t.putBoolean("reversed",d.reversed());t.putIntArray("slots",d.slots());return t;
    }
    static CellPackDesign design(CompoundTag t){
        if(t.getInt("schema")!=SCHEMA||!t.contains("chemistry",8)||!t.contains("case",8)||!t.contains("slots",11)||!t.contains("reversed",1))
            throw new IllegalArgumentException("Invalid cell pack design");
        for(String k:new String[]{"series","parallel","clearance","busbar"})if(!t.contains(k,3))throw new IllegalArgumentException("Missing "+k);
        int[] slots=t.getIntArray("slots");if(slots.length>CellPackDesign.MAX_CELLS)throw new IllegalArgumentException("Too many cells");
        var d=new CellPackDesign(BatteryChemistry.valueOf(t.getString("chemistry")),LeadAcidDesign.Case.valueOf(t.getString("case")),
            t.getInt("series"),t.getInt("parallel"),t.getInt("clearance"),t.getInt("busbar"),t.getBoolean("reversed"),slots);
        d.compile();return d;
    }
    static CompoundTag group(BatteryPhysics.State s){
        var t=new CompoundTag();t.putDouble("soc",s.soc());t.putDouble("soh",s.soh());t.putDouble("polarization",s.polarization());
        t.putDouble("temperature",s.celsius());t.putDouble("cycles",s.cycles());t.putDouble("damage",s.damage());t.putDouble("heatJ",s.heatJ());
        t.putDouble("terminalJ",s.terminalJ());t.putBoolean("failed",s.failed());return t;
    }
    static double number(CompoundTag t,String k){
        if(!t.contains(k,99)||!Double.isFinite(t.getDouble(k)))throw new IllegalArgumentException("Invalid "+k);return t.getDouble(k);
    }
    static BatteryPhysics.State group(CompoundTag t){
        double soc=number(t,"soc"),soh=number(t,"soh"),damage=number(t,"damage"),heat=number(t,"heatJ"),cycles=number(t,"cycles");
        if(soc<0||soc>1||soh<.05||soh>1||damage<0||damage>1||heat<0||cycles<0||!t.contains("failed",1))
            throw new IllegalArgumentException("Invalid group state");
        return BatteryPhysics.restore(soc,soh,number(t,"polarization"),number(t,"temperature"),cycles,damage,heat,number(t,"terminalJ"),t.getBoolean("failed"));
    }
    static CompoundTag state(CellPackPhysics.State s){
        var t=new CompoundTag();t.putInt("schema",SCHEMA);var list=new ListTag();for(var g:s.groups())list.add(group(g));
        t.put("groups",list);t.putDouble("busbarHeatJ",s.busbarHeatJ());t.putDouble("terminalJ",s.terminalJ());t.putDouble("balanceHeatJ",s.balanceHeatJ());return t;
    }
    static CellPackPhysics.State state(CompoundTag t,CellPackDesign d){
        if(t.getInt("schema")!=SCHEMA||!t.contains("groups",9))throw new IllegalArgumentException("Missing cell state");
        var list=t.getList("groups",10);if(list.size()!=d.series())throw new IllegalArgumentException("Series group count mismatch");
        var groups=new BatteryPhysics.State[list.size()];for(int i=0;i<groups.length;i++)groups[i]=group(list.getCompound(i));
        return new CellPackPhysics.State(groups,number(t,"busbarHeatJ"),number(t,"terminalJ"),t.contains("balanceHeatJ",99)?number(t,"balanceHeatJ"):0);
    }
}
