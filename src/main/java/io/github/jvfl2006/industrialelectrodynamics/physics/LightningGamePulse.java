package io.github.jvfl2006.industrialelectrodynamics.physics;

/** Finite-energy, millisecond-scale GAME disturbance, not a lightning engineering model.
 * Backward-Euler capacitor companion with explicit numerical dissipation.
 * Both presets intentionally represent compressed Minecraft gameplay envelopes. */
public final class LightningGamePulse {
    private LightningGamePulse(){}
    public record Profile(double peak,double energy,double internalR,double duration){
        public Profile{
            for(double n:new double[]{peak,energy,internalR,duration})if(!Double.isFinite(n)||n<=0)throw new IllegalArgumentException("Invalid game pulse");
        }
        public double capacitance(){return 2*energy/(peak*peak);}
    }
    public static final Profile DIRECT=new Profile(400000,400000,80,.006);
    public static final Profile NEARBY=new Profile(24000,18000,120,.004);
    public record Step(double emf,double resistance,double dt){}
    public static Step prepare(Profile p,double voltage,double dt){
        if(!Double.isFinite(voltage)||!Double.isFinite(dt)||dt<=0)throw new IllegalArgumentException("Invalid impulse state");
        return new Step(voltage,p.internalR+dt/p.capacitance(),dt);
    }
    public record Result(double voltage,double storedJ,double deliveredJ,double dissipatedJ){}
    public static Result advance(Profile p,Step s,double terminalV,double outA){
        if(!Double.isFinite(terminalV)||!Double.isFinite(outA))throw new IllegalArgumentException("Invalid impulse measurement");
        double expected=s.emf-s.resistance*outA;
        if(Math.abs(expected-terminalV)>1e-6+1e-8*Math.max(Math.abs(s.emf),Math.abs(s.resistance*outA)))throw new IllegalArgumentException("Inconsistent impulse solve");
        double next=s.emf-outA*s.dt/p.capacitance();
        double stored=.5*p.capacitance()*next*next;
        double delivered=terminalV*outA*s.dt;
        double heat=outA*outA*s.dt*(p.internalR+s.dt/(2*p.capacitance()));
        if(!Double.isFinite(stored)||!Double.isFinite(delivered)||!Double.isFinite(heat))throw new IllegalArgumentException("Nonfinite impulse ledger");
        return new Result(next,stored,delivered,heat);
    }
}
