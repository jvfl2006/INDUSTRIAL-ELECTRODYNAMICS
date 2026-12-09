package io.github.jvfl2006.industrialelectrodynamics;

/** Minecraft construction progression only: block/group requirements are
 * game admission rules, not electrical ratings or physical design values. */
enum SupervisorAssemblyClass {
    STANDARD(8,2,0), INDUSTRIAL(12,2,1), HEAVY_INDUSTRIAL(20,3,2),
    MONUMENTAL(8,2,0), EXPERIMENTAL(32,4,0);
    final int cells,groups,packs;
    SupervisorAssemblyClass(int cells,int groups,int packs){this.cells=cells;this.groups=groups;this.packs=packs;}
    boolean accepts(int cells,int primaryGroups,int secondaryGroups){return accepts(cells,primaryGroups,secondaryGroups,0);}
    boolean accepts(int cells,int primaryGroups,int secondaryGroups,int packs){
        return cells>=this.cells&&primaryGroups>=1&&secondaryGroups>=1&&
            primaryGroups+secondaryGroups>=groups&&packs>=this.packs&&
            (this!=EXPERIMENTAL||primaryGroups>=2&&secondaryGroups>=2);
    }
    // Virtual game balance reuses the mod's existing equipment envelopes.
    // Not engineering ratings and not a physical dielectric calculation.
    double gameInsulationPeak(){
        return switch(this){
            case STANDARD -> GridKind.IED_TERMINAL.voltage;
            case INDUSTRIAL -> GridKind.BUSHING_145.voltage;
            case HEAVY_INDUSTRIAL -> GridKind.BUSHING_EHV.voltage;
            case MONUMENTAL,EXPERIMENTAL -> GridKind.DISCONNECT_UHV.voltage;
        }*Math.sqrt(2);
    }
    static SupervisorAssemblyClass saved(net.minecraft.nbt.CompoundTag root,net.minecraft.nbt.CompoundTag settings){
        if(settings.contains("assemblyClass",8))return valueOf(settings.getString("assemblyClass"));
        var footprint=root.getList("IEDFootprint",10);
        if(footprint.isEmpty())return null; // legacy synthetic fixtures, not placed equipment
        String block=footprint.getCompound(0).getString("Block");
        if(block.equals("industrialelectrodynamics:hv_industrial_supervisor"))return INDUSTRIAL;
        if(block.equals("industrialelectrodynamics:ehv_industrial_supervisor"))return HEAVY_INDUSTRIAL;
        if(block.equals("industrialelectrodynamics:uhv_supervisor"))return MONUMENTAL;
        if(block.equals("industrialelectrodynamics:experimental_supervisor"))return EXPERIMENTAL;
        return STANDARD;
    }
    String missingKey(){
        return switch(this){
            case INDUSTRIAL -> "industrial_requirements";
            case HEAVY_INDUSTRIAL -> "heavy_industrial_requirements";
            case EXPERIMENTAL -> "experimental_requirements";
            default -> "no_candidate";
        };
    }
}
