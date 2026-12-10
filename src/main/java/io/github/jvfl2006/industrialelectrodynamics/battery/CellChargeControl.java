package io.github.jvfl2006.industrialelectrodynamics.battery;

/** Averaged chemistry-dependent charge termination. Not a validated charger design.
 * The nickel controller does not claim to measure pack temperature from two wires. */
public final class CellChargeControl {
    private CellChargeControl(){}
    public enum Mode { CC_CV, NICKEL_CC }
    public record Settings(BatteryChemistry chemistry,int series,int parallel,double amps,boolean enabled){
        public Settings{
            if(chemistry==null||chemistry==BatteryChemistry.LEAD_AGM||series<1||series>256||parallel<1||parallel>128||(long)series*parallel>4096||
                !Double.isFinite(amps)||amps<=0||amps>chemistry.maxCharge/chemistry.parallel*parallel)
                throw new IllegalArgumentException("Invalid chemistry or charge rating");
        }
        public double targetV(){return chemistry.chargeV/chemistry.series*series;}
        public double ah(){return chemistry.ah/chemistry.parallel*parallel;}
        public Mode mode(){return chemistry==BatteryChemistry.NICD||chemistry==BatteryChemistry.NIMH?Mode.NICKEL_CC:Mode.CC_CV;}
    }
    public record State(boolean loaded,boolean complete,double elapsed,double deliveredAh,double peak,double taper){
        public State{for(double n:new double[]{elapsed,deliveredAh,peak,taper})if(!Double.isFinite(n)||n<0)throw new IllegalArgumentException("Invalid charging history");}
        public static State fresh(){return new State(false,false,0,0,0,0);}
    }
    public static State sample(Settings s,State old,double voltage,double amps,double dt){return sample(s,old,voltage,amps,dt,true);}
    public static State sample(Settings s,State old,double voltage,double amps,double dt,boolean sufficientBuffer){
        if(old.complete||!Double.isFinite(voltage)||!Double.isFinite(amps)||!Double.isFinite(dt)||dt<=0||amps<0)return old;
        boolean load=old.loaded||amps>=Math.max(.005,s.amps*.1);
        double seconds=old.elapsed+(amps>.001?dt:0),ah=old.deliveredAh+amps*dt/3600,peak=old.peak,taper=old.taper;
        boolean done=false;
        if(s.mode()==Mode.CC_CV){
            double ratio=s.chemistry==BatteryChemistry.LI_ION?.02:.05;
            double termination=Math.max(.005,Math.min(s.amps*.5,s.ah()*ratio));
            boolean qualified=sufficientBuffer&&load&&amps>.0005&&amps<=termination&&voltage>=s.targetV()-.015*s.series;
            taper=qualified?taper+dt:0;done=taper>=30;
        }else{
            // Only track delta-V with a loaded, substantially constant current sample.
            boolean qualified=sufficientBuffer&&load&&seconds>=60&&amps>=s.amps*.9&&voltage>0;
            if(qualified)peak=Math.max(peak,voltage);
            double drop=(s.chemistry==BatteryChemistry.NICD?.010:.005)*s.series;
            boolean fell=qualified&&peak-voltage>=drop&&ah>=.1*s.ah();
            boolean compliance=sufficientBuffer&&load&&voltage>=s.targetV()-.01*s.series&&amps<=s.amps*.15;
            taper=fell||compliance?taper+dt:0;
            // Independent conservative delivered-charge ceiling; no indefinite trickle.
            done=taper>=30||ah>=s.ah()*1.35||load&&seconds>=3600*(s.ah()/s.amps)*1.6;
        }
        return new State(load,done,seconds,ah,peak,taper);
    }
}
