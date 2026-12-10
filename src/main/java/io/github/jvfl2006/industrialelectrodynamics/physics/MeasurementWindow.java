package io.github.jvfl2006.industrialelectrodynamics.physics;

/** Time-weighted statistics. Compute variance around the first sample rather
 * than subtracting two nearly equal squared large DC quantities. */
public final class MeasurementWindow {
    private double duration, originV, originI, meanV, meanI, m2V, m2I, joules, correction;
    public void add(double voltage,double current,double dtSeconds){
        if(!Double.isFinite(voltage)||!Double.isFinite(current)||!Double.isFinite(dtSeconds)||dtSeconds<=0)
            throw new IllegalArgumentException("Invalid sample");
        double ov=duration==0?voltage:originV,oi=duration==0?current:originI;
        double x=voltage-ov,y=current-oi,weight=duration+dtSeconds,ratio=dtSeconds/weight;
        double dv=x-meanV,di=y-meanI;
        double mv=meanV+ratio*dv,mi=meanI+ratio*di;
        double vv=m2V+dtSeconds*dv*(x-mv),ii=m2I+dtSeconds*di*(y-mi);
        double work=voltage*current*dtSeconds;
        double delta=work-correction,sum=joules+delta,nextCorrection=(sum-joules)-delta;
        if(!Double.isFinite(weight)||!Double.isFinite(mv)||!Double.isFinite(mi)||!Double.isFinite(vv)
           ||!Double.isFinite(ii)||!Double.isFinite(sum)||!Double.isFinite(nextCorrection))
            throw new ArithmeticException("nonfinite measurement accumulator");
        originV=ov;originI=oi;duration=weight;meanV=mv;meanI=mi;m2V=vv;m2I=ii;joules=sum;correction=nextCorrection;
    }
    public double acRmsVolts(){if(duration==0)throw new IllegalStateException("No samples");return Math.sqrt(Math.max(0,m2V/duration));}
    public double acRmsAmps(){if(duration==0)throw new IllegalStateException("No samples");return Math.sqrt(Math.max(0,m2I/duration));}
    public Reading reading(){
        if(duration==0)throw new IllegalStateException("No samples");
        double v=originV+meanV,i=originI+meanI;
        double vrms=Math.hypot(v,acRmsVolts()),irms=Math.hypot(i,acRmsAmps());
        double active=joules/duration,apparent=vrms*irms;
        if(!Double.isFinite(vrms)||!Double.isFinite(irms)||!Double.isFinite(active)||!Double.isFinite(apparent))
            throw new ArithmeticException("nonfinite measurement result");
        return new Reading(duration,v,i,vrms,irms,active,apparent,joules,
            apparent==0?0:Math.max(-1,Math.min(1,active/apparent)));
    }
    public record Reading(double seconds,double meanVolts,double meanAmps,
                          double rmsVolts,double rmsAmps,double activeWatts,
                          double apparentVA,double energyJoules,double powerFactor){}
}
