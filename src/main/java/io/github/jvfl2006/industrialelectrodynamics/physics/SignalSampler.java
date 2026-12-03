package io.github.jvfl2006.industrialelectrodynamics.physics;

/** Solver-time, time-weighted measurements. Frequency from interpolated rising
 * crossings, with a recentered threshold for signals with a DC component.
 * Uniform display traces never span a change of solver timestep. */
public final class SignalSampler {
    private final double[] ring=new double[512];
    private int cursor,count;
    private double time,prev=Double.NaN,lastCross=Double.NaN,periodSum,centerV,centerI,maxDt,traceDt;
    private int periods;
    private final boolean currentFallback;
    private double prevI=Double.NaN,lastICross=Double.NaN,iPeriodSum;
    private int iPeriods;
    public SignalSampler(){this(false);}
    public SignalSampler(boolean currentFallback){this.currentFallback=currentFallback;}
    private MeasurementWindow window=new MeasurementWindow();
    private double elapsed;
    public record Snapshot(MeasurementWindow.Reading reading,double frequency,double dt,double[] trace,double instantaneousV,double instantaneousI){}
    public void reset(){
        cursor=count=periods=iPeriods=0;time=periodSum=iPeriodSum=elapsed=centerV=centerI=maxDt=traceDt=0;
        prev=prevI=lastCross=lastICross=Double.NaN;window=new MeasurementWindow();
    }
    public Snapshot add(double v,double i,double dt){
        if(!Double.isFinite(v)||!Double.isFinite(i)||!Double.isFinite(dt)||dt<=0||!Double.isFinite(v*v)||!Double.isFinite(i*i)||!Double.isFinite(v*i)){reset();return null;}
        if(traceDt>0&&Math.abs(dt-traceDt)>Math.max(1e-12,traceDt*1e-6))cursor=count=0;
        traceDt=dt;ring[cursor]=v;cursor=(cursor+1)%ring.length;count=Math.min(count+1,ring.length);
        double a=v-centerV,b=i-centerI;
        if(Double.isFinite(prev)&&prev<=0&&a>0&&a-prev>1e-7){
            double cross=time+dt*(-prev)/(a-prev);
            if(Double.isFinite(lastCross)&&cross>lastCross){periodSum+=cross-lastCross;periods++;}
            lastCross=cross;
        }
        if(currentFallback&&Double.isFinite(prevI)&&prevI<=0&&b>0&&b-prevI>1e-8){
            double cross=time+dt*(-prevI)/(b-prevI);
            if(Double.isFinite(lastICross)&&cross>lastICross){iPeriodSum+=cross-lastICross;iPeriods++;}
            lastICross=cross;
        }
        prevI=b;prev=a;time+=dt;elapsed+=dt;maxDt=Math.max(maxDt,dt);window.add(v,i,dt);
        if(elapsed<1-1e-9)return null;
        var m=window.reading();
        double acRms=Math.sqrt(Math.max(0,m.rmsVolts()*m.rmsVolts()-m.meanVolts()*m.meanVolts()));
        double acI=Math.sqrt(Math.max(0,m.rmsAmps()*m.rmsAmps()-m.meanAmps()*m.meanAmps()));
        double frequency=frequency(periods,periodSum,acRms,.01,maxDt);
        if(currentFallback){
            if(!Double.isFinite(frequency))frequency=frequency(iPeriods,iPeriodSum,acI,.001,maxDt);
            if(!Double.isFinite(frequency)&&acRms<.01&&acI<.001&&(Math.abs(m.meanVolts())>=.01||Math.abs(m.meanAmps())>=.001))frequency=0;
        }
        if(acRms<.01||Math.abs(centerV-m.meanVolts())>Math.max(1e-6,acRms*.05)||time-lastCross>2)prev=lastCross=Double.NaN;
        if(acI<.001||Math.abs(centerI-m.meanAmps())>Math.max(1e-7,acI*.05)||time-lastICross>2)prevI=lastICross=Double.NaN;
        centerV=m.meanVolts();centerI=m.meanAmps();
        int n=Math.min(count,Double.isFinite(frequency)&&frequency>0?Math.max(16,(int)Math.min(512,Math.ceil(2/(frequency*dt)))):count);
        double[] trace=new double[n];for(int j=0;j<n;j++)trace[j]=ring[(cursor-n+j+ring.length)%ring.length];
        var snap=new Snapshot(m,frequency,dt,trace,v,i);
        window=new MeasurementWindow();elapsed=periodSum=iPeriodSum=maxDt=0;periods=iPeriods=0;
        return snap;
    }
    private static double frequency(int n,double sum,double ac,double floor,double dt){
        if(n<1||sum<=0||ac<floor)return Double.NaN;
        double f=n/sum;return Double.isFinite(f)&&f>0&&f*dt<=.1?f:Double.NaN;
    }
}
