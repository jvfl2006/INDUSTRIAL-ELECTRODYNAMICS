package io.github.jvfl2006.industrialelectrodynamics;

/** Structural progression in Minecraft only. These block and group counts
 * are gameplay admission rules, not equipment ratings or design parameters. */
enum SupervisorAssemblyClass {
    STANDARD, MONUMENTAL, EXPERIMENTAL;
    boolean accepts(int cells,int primaryGroups,int secondaryGroups){
        if(cells<8||primaryGroups<1||secondaryGroups<1)return false;
        return this!=EXPERIMENTAL||cells>=32&&primaryGroups>=2&&secondaryGroups>=2;
    }
}
