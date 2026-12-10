package io.github.jvfl2006.industrialelectrodynamics;

/** Minecraft construction progression only: block/group requirements are
 * game admission rules, not electrical ratings or physical design values. */
enum SupervisorAssemblyClass {
    STANDARD(8,2,0), INDUSTRIAL(8,2,0), HEAVY_INDUSTRIAL(8,2,0),
    MONUMENTAL(8,2,0), EXPERIMENTAL(8,2,0);
    final int cells,groups,packs;
    SupervisorAssemblyClass(int cells,int groups,int packs){this.cells=cells;this.groups=groups;this.packs=packs;}
    boolean accepts(int cells,int primaryGroups,int secondaryGroups){return accepts(cells,primaryGroups,secondaryGroups,0);}
    boolean accepts(int cells,int primaryGroups,int secondaryGroups,int packs){
        return cells>=this.cells&&primaryGroups>=1&&secondaryGroups>=1&&
            primaryGroups+secondaryGroups>=groups&&packs>=this.packs;
    }
    // Explicit virtual winding differential PEAK limits for gameplay.
    // Independent of connector/line RMS ratings; do not multiply by sqrt(2).
    // These are not physical dielectric withstand or continuous operating ratings.
    ElectricalClass defaultInsulation(){
        return switch(this){
            case STANDARD -> ElectricalClass.MV;
            case INDUSTRIAL -> ElectricalClass.EHV;
            case HEAVY_INDUSTRIAL -> ElectricalClass.UHV;
            case MONUMENTAL -> ElectricalClass.UHV_PLUS;
            case EXPERIMENTAL -> ElectricalClass.EXPERIMENTAL;
        };
    }
    double gameInsulationPeak(){return defaultInsulation().withstandPeak;}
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
