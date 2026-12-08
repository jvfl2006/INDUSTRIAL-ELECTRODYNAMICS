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
    String missingKey(){
        return switch(this){
            case INDUSTRIAL -> "industrial_requirements";
            case HEAVY_INDUSTRIAL -> "heavy_industrial_requirements";
            case EXPERIMENTAL -> "experimental_requirements";
            default -> "no_candidate";
        };
    }
}
