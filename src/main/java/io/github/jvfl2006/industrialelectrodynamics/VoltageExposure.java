package io.github.jvfl2006.industrialelectrodynamics;
/** Fictional game envelope, not a real insulation coordination standard.
 * Accepted solver-time samples only. A peak above the declared absolute
 * withstand fails immediately; a one-second mean-square window tracks
 * sustained overload independently of the instantaneous waveform. */
final class VoltageExposure {
    record State(double elapsed,double squareSeconds,double peak,double rms,double stress,boolean failed){}
    private final ElectricalClass rating;
    private double elapsed,squareSeconds,peak,rms,stress;
    private boolean failed;
    VoltageExposure(ElectricalClass rating){this.rating=rating;}
    State state(){return new State(elapsed,squareSeconds,peak,rms,stress,failed);}
    void restore(State s){
        if(!Double.isFinite(s.elapsed())||s.elapsed()<0||s.elapsed()>=1||
           !Double.isFinite(s.squareSeconds())||s.squareSeconds()<0||
           !Double.isFinite(s.peak())||s.peak()<0||!Double.isFinite(s.rms())||s.rms()<0||
           !Double.isFinite(s.stress())||s.stress()<0||s.stress()>1)
            throw new IllegalArgumentException("Invalid insulation exposure state");
        elapsed=s.elapsed();squareSeconds=s.squareSeconds();peak=s.peak();rms=s.rms();stress=s.stress();failed=s.failed();
    }
    boolean sample(double voltage,double dt){
        if(!Double.isFinite(voltage)||!Double.isFinite(dt)||dt<=0||dt>1)throw new IllegalArgumentException("Invalid accepted voltage exposure sample");
        if(failed)return true;
        double magnitude=Math.abs(voltage);
        peak=Math.max(peak,magnitude);
        if(magnitude>rating.withstandPeak){failed=true;return true;}
        double normalized=magnitude/rating.nominalRms;
        while(dt>0){
            double part=Math.min(dt,1-elapsed);
            squareSeconds+=normalized*normalized*part;elapsed+=part;dt-=part;
            if(elapsed>=1-1e-12){
                double ratio=squareSeconds/elapsed;rms=Math.sqrt(ratio)*rating.nominalRms;
                // Excess normalized mean-square seconds; below nominal permits recovery.
                stress=Math.max(0,Math.min(1,stress+ratio-1));
                elapsed=squareSeconds=0;
                if(stress>=1){failed=true;return true;}
            }
        }
        return false;
    }
}
