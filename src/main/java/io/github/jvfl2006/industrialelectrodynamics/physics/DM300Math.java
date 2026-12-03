package io.github.jvfl2006.industrialelectrodynamics.physics;

/** Portable instrument signal processing. Samples are solver-time, not render-time. */
public final class DM300Math {
    private MeasurementWindow window=new MeasurementWindow();
    private double elapsed, time, lastV=Double.NaN,lastI=Double.NaN, crossV=Double.NaN,crossI=Double.NaN;
    private double periodV,periodI, peakV,peakI, maxDt, energy;
    private int periodsV,periodsI, samples;
    private double centerV,centerI;
    private static final int MAX_TRACE=8192;
    private final int harmonicsRequested;
    private final boolean dutyMode;
    private final double[] traceV,traceI,traceDt;
    private int traceCount;private boolean traceOverflow;
    public DM300Math(){this(0,false);}
    public DM300Math(int harmonicsRequested,boolean dutyMode){
        this.harmonicsRequested=Math.max(0,Math.min(20,harmonicsRequested));this.dutyMode=dutyMode;
        boolean enabled=this.harmonicsRequested>0||dutyMode;
        traceV=enabled?new double[MAX_TRACE]:null;traceI=enabled?new double[MAX_TRACE]:null;traceDt=enabled?new double[MAX_TRACE]:null;
    }
    public record Reading(double vdc,double vac,double vrms,double idc,double iac,double irms,
                          double watts,double va,double pf,double wh,double hzV,double hzI,
                          double peakV,double peakI,double dt,int samples,DM300Spectral.Result spectral) {}
    public Reading add(double v,double i,double dt){
        if(!Double.isFinite(v)||!Double.isFinite(i)||!Double.isFinite(dt)||dt<=0||dt>.25||!Double.isFinite(v*v)||!Double.isFinite(i*i)||!Double.isFinite(v*i)){
            window=new MeasurementWindow();elapsed=periodV=periodI=peakV=peakI=maxDt=0;periodsV=periodsI=samples=traceCount=0;traceOverflow=false;
            lastV=lastI=crossV=crossI=Double.NaN;return null;
        }
        double t=time+dt;
        double a=v-centerV,b=i-centerI;
        if(Double.isFinite(lastV)&&lastV<=0&&a>0&&a-lastV>1e-8){
            double c=time+dt*(-lastV)/(a-lastV);
            if(Double.isFinite(crossV)&&c>crossV){periodV+=c-crossV;periodsV++;}
            crossV=c;
        }
        if(Double.isFinite(lastI)&&lastI<=0&&b>0&&b-lastI>1e-9){
            double c=time+dt*(-lastI)/(b-lastI);
            if(Double.isFinite(crossI)&&c>crossI){periodI+=c-crossI;periodsI++;}
            crossI=c;
        }
        lastV=a;lastI=b;time=t;elapsed+=dt;samples++;
        window.add(v,i,dt);energy+=v*i*dt;
        if(traceV!=null){if(traceCount<MAX_TRACE){traceV[traceCount]=v;traceI[traceCount]=i;traceDt[traceCount++]=dt;}else traceOverflow=true;}
        peakV=Math.max(peakV,Math.abs(v));peakI=Math.max(peakI,Math.abs(i));maxDt=Math.max(maxDt,dt);
        if(elapsed<.2-1e-10)return null;
        var r=window.reading();
        double vac=Math.sqrt(Math.max(0,r.rmsVolts()*r.rmsVolts()-r.meanVolts()*r.meanVolts()));
        double iac=Math.sqrt(Math.max(0,r.rmsAmps()*r.rmsAmps()-r.meanAmps()*r.meanAmps()));
        double fv=frequency(periodsV,periodV,vac,.01,maxDt),fi=frequency(periodsI,periodI,iac,.001,maxDt);
        var spectral=traceV==null||traceOverflow?DM300Spectral.unavailable():DM300Spectral.analyze(traceV,traceI,traceDt,traceCount,fv,maxDt,harmonicsRequested,dutyMode);
        var out=new Reading(r.meanVolts(),vac,r.rmsVolts(),r.meanAmps(),iac,r.rmsAmps(),
                r.activeWatts(),r.apparentVA(),r.apparentVA()>1e-9?r.powerFactor():Double.NaN,
                energy/3600,fv,fi,peakV,peakI,maxDt,samples,spectral);
        // Recenter only when publishing; reset crossing state if the threshold moved.
        if(Math.abs(centerV-r.meanVolts())>Math.max(1e-6,vac*.05)){lastV=crossV=Double.NaN;}
        if(Math.abs(centerI-r.meanAmps())>Math.max(1e-7,iac*.05)){lastI=crossI=Double.NaN;}
        centerV=r.meanVolts();centerI=r.meanAmps();
        if(time-crossV>2)crossV=Double.NaN;if(time-crossI>2)crossI=Double.NaN;
        window=new MeasurementWindow();elapsed=periodV=periodI=peakV=peakI=maxDt=0;periodsV=periodsI=samples=traceCount=0;traceOverflow=false;
        return out;
    }
    private static double frequency(int periods,double sum,double ac,double floor,double dt){
        if(periods<1||sum<=0||ac<floor)return Double.NaN;
        double hz=periods/sum;return hz<=1e6&&hz*dt<=1d/12?hz:Double.NaN;
    }
}
