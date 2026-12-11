package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Lumped armature/collector thermal envelope from actual rotor count and size.
 * Copper fill and housing masses are declared estimates, not measured hardware.
 * The temperature represents the shared effective thermal node, not a bearing
 * or insulation hot-spot. Cooling is an approximate natural/forced convection conductance. */
public record IndustrialCollectorThermal(double capacityJPerK,double coolingWPerK){
    public IndustrialCollectorThermal{
        if(!Double.isFinite(capacityJPerK)||capacityJPerK<=0||!Double.isFinite(coolingWPerK)||coolingWPerK<0)throw new IllegalArgumentException("thermal geometry");
    }
    public static IndustrialCollectorThermal forAssembly(int small,int large){
        if(small<0||large<0||small+large<1||small+large>8)throw new IllegalArgumentException("rotor count");
        double volume=Math.PI*.25*(small+9*large);
        double copperVolume=.015+.02*volume;
        double steelVolume=.04;
        double capacity=copperVolume*8960*385+steelVolume*7870*450;
        double surface=6+Math.PI*(small+3*large);
        return new IndustrialCollectorThermal(capacity,12*surface);
    }
    public double cool(double temperature,double dt){return 25+(temperature-25)*Math.exp(-coolingWPerK/capacityJPerK*dt);}
}
