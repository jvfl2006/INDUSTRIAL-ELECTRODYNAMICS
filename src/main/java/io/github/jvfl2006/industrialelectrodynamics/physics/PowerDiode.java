package io.github.jvfl2006.industrialelectrodynamics.physics;

/** Passive piecewise-linear power diode, no breakdown or junction capacitance.
 * Voltage/current use the anode-to-cathode convention. The off-state
 * conductance may be zero in reference calculations, positive for MNA.
 */
public record PowerDiode(double forwardDrop, double onResistance, double offConductance) {
    public PowerDiode {
        if(!Double.isFinite(forwardDrop)||forwardDrop<0
            ||!Double.isFinite(onResistance)||onResistance<=0
            ||!Double.isFinite(offConductance)||offConductance<0)
            throw new IllegalArgumentException("Invalid diode parameters");
    }
    public record Tangent(double conductance,double intercept) {
        public double current(double voltage){return conductance*voltage+intercept;}
    }
    public Tangent tangent(double voltage) {
        if(!Double.isFinite(voltage))throw new IllegalArgumentException("Invalid voltage");
        return voltage>forwardDrop
            ?new Tangent(offConductance+1/onResistance,-forwardDrop/onResistance)
            :new Tangent(offConductance,0);
    }
    public double current(double voltage) {
        if(!Double.isFinite(voltage))throw new IllegalArgumentException("Invalid voltage");
        return voltage>forwardDrop
            ?(offConductance+1/onResistance)*voltage-forwardDrop/onResistance
            :offConductance*voltage+0.0;
    }
    public double watts(double voltage) {return voltage*current(voltage);}
}
