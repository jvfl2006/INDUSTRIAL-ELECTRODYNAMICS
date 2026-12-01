package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Symmetric passive surge shunt. Ratings deliberately scaled for gameplay. */
public record SurgeClamp(double knee,double resistance,double leakage,double energyLimit) {
    public SurgeClamp{
        if(!Double.isFinite(knee)||knee<=0||!Double.isFinite(resistance)||resistance<=0||!Double.isFinite(leakage)||leakage<1e-8||!Double.isFinite(energyLimit)||energyLimit<=0)throw new IllegalArgumentException();
    }
    public record Tangent(double conductance,double intercept){}
    public Tangent tangent(double v,boolean failed){
        if(failed||Math.abs(v)<=knee)return new Tangent(leakage,0);
        return new Tangent(leakage+1/resistance,-Math.copySign(knee/resistance,v));
    }
    public double current(double v,boolean failed){var t=tangent(v,failed);return t.conductance()*v+t.intercept();}
    public double advance(double energy,double volts,double amps,double dt){
        if(!Double.isFinite(energy)||!Double.isFinite(volts)||!Double.isFinite(amps)||!Double.isFinite(dt)||dt<=0)return Math.max(0,energy);
        return Math.min(energyLimit,Math.max(0,energy)+Math.max(0,volts*amps*dt));
    }
}
