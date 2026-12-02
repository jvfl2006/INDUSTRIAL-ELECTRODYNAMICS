package io.github.jvfl2006.industrialelectrodynamics.physics;
import java.util.Arrays;
/** Solver samples, not game render ticks. Frequency from interpolated rising zero crossings. */
public final class SignalSampler {
    private final double[] ring=new double[512];
    private int cursor,count;
    private double time, prev, lastCross=Double.NaN, periodSum;
    private int periods;
    private final boolean currentFallback;
    private double prevI,lastICross=Double.NaN,iPeriodSum;
    private int iPeriods;
    public SignalSampler(){this(false);}
    public SignalSampler(boolean currentFallback){this.currentFallback=currentFallback;}
    private MeasurementWindow window=new MeasurementWindow();
    private double elapsed;
    public record Snapshot(MeasurementWindow.Reading reading,double frequency,double dt,double[] trace,double instantaneousV,double instantaneousI){}
    public Snapshot add(double v,double i,double dt){
        if(!Double.isFinite(v)||!Double.isFinite(i)||!Double.isFinite(dt)||dt<=0)return null;
        ring[cursor]=v; cursor=(cursor+1)%ring.length; count=Math.min(count+1,ring.length);
        if(count>1 && prev<=0 && v>0 && v-prev>1e-7){
            double cross=time-dt+dt*(-prev)/(v-prev);
            if(Double.isFinite(lastCross)&&cross>lastCross){periodSum+=cross-lastCross;periods++;}
            lastCross=cross;
        }
        if(currentFallback&&count>1&&prevI<=0&&i>0&&i-prevI>1e-8){
            double cross=time-dt+dt*(-prevI)/(i-prevI);
            if(Double.isFinite(lastICross)&&cross>lastICross){iPeriodSum+=cross-lastICross;iPeriods++;}
            lastICross=cross;
        }
        prevI=i;prev=v;time+=dt;elapsed+=dt;window.add(v,i,dt);
        if(elapsed<1-1e-9)return null;
        var m=window.reading();
        // Frequency is undefined below the AC measurement floor, including DC offsets.
        double acRms=Math.sqrt(Math.max(0,m.rmsVolts()*m.rmsVolts()-m.meanVolts()*m.meanVolts()));
        double frequency=periods>0&&periodSum>0&&acRms>=.01?periods/periodSum:Double.NaN;
        if(acRms<.01)lastCross=Double.NaN;
        if(currentFallback){
            double acI=Math.sqrt(Math.max(0,m.rmsAmps()*m.rmsAmps()-m.meanAmps()*m.meanAmps()));
            if(!Double.isFinite(frequency)&&iPeriods>0&&iPeriodSum>0&&acI>=.001)frequency=iPeriods/iPeriodSum;
            if(acI<.001)lastICross=Double.NaN;
            if(!Double.isFinite(frequency)&&acRms<.01&&acI<.001&&(Math.abs(m.meanVolts())>=.01||Math.abs(m.meanAmps())>=.001))frequency=0;
            if(Double.isFinite(lastICross)&&time-lastICross>2)lastICross=Double.NaN;
            iPeriods=0;iPeriodSum=0;
        }
        int n=Math.min(count,Double.isFinite(frequency)?Math.max(16,(int)Math.ceil(2/(frequency*dt))):count);
        double[] trace=new double[n];
        for(int j=0;j<n;j++)trace[j]=ring[(cursor-n+j+ring.length)%ring.length];
        var snap=new Snapshot(m,frequency,dt,trace,v,i);
        window=new MeasurementWindow();elapsed=0;periodSum=0;periods=0;
        if(Double.isFinite(lastCross)&&time-lastCross>2)lastCross=Double.NaN;
        return snap;
    }
}
