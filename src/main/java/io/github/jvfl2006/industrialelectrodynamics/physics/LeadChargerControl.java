package io.github.jvfl2006.industrialelectrodynamics.physics;

/** Averaged one-quadrant DC charger. Values are game equipment ratings, not certification. */
public final class LeadChargerControl {
    public static final double EFFICIENCY=.92, CAPACITY_J=500, MAX_INPUT_A=40,
        MAX_INPUT_V=120, MIN_INPUT_V=8, MAX_OUTPUT_A=40, MAX_OUTPUT_V=60,
        LEAK=1e-8, OUTPUT_R=.005;
    private LeadChargerControl(){}
    public record Settings(double absorptionV,double floatV,double amps,boolean enabled){
        public Settings {
            if(!Double.isFinite(absorptionV)||!Double.isFinite(floatV)||!Double.isFinite(amps)
                ||absorptionV<2||absorptionV>MAX_OUTPUT_V||floatV<1||floatV>=absorptionV
                ||amps<.1||amps>MAX_OUTPUT_A)throw new IllegalArgumentException("Charger: absorption 2-60 V, float below absorption, current 0.1-40 A");
        }
    }
    public static boolean validInput(double v){return Double.isFinite(v)&&v>=MIN_INPUT_V&&v<=MAX_INPUT_V;}
    public static double outputLimit(double stored,double target,double dt,double requested){
        if(!Double.isFinite(stored)||!Double.isFinite(target)||!Double.isFinite(dt)||!Double.isFinite(requested)||dt<=0||target<=0||stored<=0)return 0;
        return Math.max(0,Math.min(requested,stored*EFFICIENCY/(target*dt)));
    }
    public static double inputAmps(double bus,double stored,double previousOutput){
        if(!validInput(bus))return 0;
        double watts=Math.max(0,previousOutput/EFFICIENCY+(CAPACITY_J*.6-stored)/.25);
        return Math.min(MAX_INPUT_A,Math.min(2700,watts)/bus);
    }
    /** Positive current enters the positive terminal. No active sink above target. */
    public static double outputCurrent(double v,double target,double limit){
        return LEAK*v+Math.max(-limit,Math.min(0,(v-target)/OUTPUT_R));
    }
    public record Chord(double g,double intercept){}
    public static Chord chord(double v,double target,double limit){
        double slope=limit<=0||v>=target?0:Math.min(1/OUTPUT_R,limit/Math.max(1e-30,target-v));
        return new Chord(LEAK+slope,-target*slope);
    }
    /** Float after sustained taper. Open output alone cannot qualify. */
    public static final class Stage {
        private boolean floating,seenLoad; private double taper,restart;
        public void reset(){floating=false;seenLoad=false;taper=restart=0;}
        public boolean floating(){return floating;}
        public record Snapshot(boolean floating,boolean seenLoad,double taper,double restart){
            public Snapshot{
                if(!Double.isFinite(taper)||!Double.isFinite(restart)||taper<0||restart<0)
                    throw new IllegalArgumentException("invalid charger stage");
            }
        }
        public Snapshot snapshot(){return new Snapshot(floating,seenLoad,taper,restart);}
        public void restore(Snapshot s){floating=s.floating();seenLoad=s.seenLoad();taper=s.taper();restart=s.restart();}
        public void sample(Settings s,double v,double a,double dt){
            if(!Double.isFinite(v)||!Double.isFinite(a)||!Double.isFinite(dt)||dt<=0)return;
            if(a>=Math.max(.05,s.amps()*.1))seenLoad=true;
            if(!floating){
                boolean ready=seenLoad&&a>.005&&a<=Math.max(.02,s.amps()*.02)&&v>=s.absorptionV()-.15;
                taper=ready?taper+dt:0;
                if(taper>=30){floating=true;restart=0;}
            }else{
                boolean demand=v<s.floatV()-.3&&a>=s.amps()*.8;
                restart=demand?restart+dt:0;
                if(restart>=5)reset();
            }
        }
    }
}
