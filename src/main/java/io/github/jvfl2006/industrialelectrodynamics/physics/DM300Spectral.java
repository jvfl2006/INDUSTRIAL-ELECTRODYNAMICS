package io.github.jvfl2006.industrialelectrodynamics.physics;

/** Windowed, time-weighted fundamental and harmonic analysis.
 * No invented samples: reject insufficient solver bandwidth. */
public final class DM300Spectral {
    private DM300Spectral(){}
    public record Result(double phaseDegrees,double fundamentalVar,double thdPercent,int harmonics,double duty){}
    public static Result unavailable(){return new Result(Double.NaN,Double.NaN,Double.NaN,0,Double.NaN);}
    public static Result analyze(double[] v,double[] i,double[] dt,int n,double hz,double largestDt,int requested,boolean dutyMode){
        if(n<16||!Double.isFinite(hz)||hz<=0||largestDt<=0||hz*largestDt>1d/12)return unavailable();
        double duration=0;for(int k=0;k<n;k++)duration+=dt[k];
        int cycles=(int)Math.floor(duration*hz+1e-8);if(cycles<2)return unavailable();
        double start=Math.max(0,duration-cycles/hz);
        int harmonics=Math.min(requested,(int)Math.floor(1/(12*largestDt*hz)+1e-9));
        double[] vr=new double[harmonics+1],vi=new double[harmonics+1],ir=new double[harmonics+1],ii=new double[harmonics+1];
        double time=0,span=0,min=Double.POSITIVE_INFINITY,max=Double.NEGATIVE_INFINITY;
        for(int k=0;k<n;k++){
            double end=time+dt[k],a=Math.max(time,start),weight=end-a;
            if(weight>0){
                double phase=2*Math.PI*hz*((a+end)/2-start);
                for(int h=1;h<=harmonics;h++){double c=Math.cos(h*phase)*weight,s=-Math.sin(h*phase)*weight;vr[h]+=v[k]*c;vi[h]+=v[k]*s;ir[h]+=i[k]*c;ii[h]+=i[k]*s;}
                min=Math.min(min,v[k]);max=Math.max(max,v[k]);span+=weight;
            }time=end;
        }
        double phase=Double.NaN,q=Double.NaN,thd=Double.NaN,duty=Double.NaN;
        if(harmonics>=1&&span>0){
            double v1=Math.hypot(vr[1],vi[1])*Math.sqrt(2)/span,i1=Math.hypot(ir[1],ii[1])*Math.sqrt(2)/span;
            if(v1>=.01&&i1>=.001){
                double phi=Math.IEEEremainder(Math.atan2(vi[1],vr[1])-Math.atan2(ii[1],ir[1]),2*Math.PI);
                phase=Math.toDegrees(phi);q=v1*i1*Math.sin(phi);
            }
            if(harmonics>=2&&v1>=.01){double sum=0;for(int h=2;h<=harmonics;h++)sum+=vr[h]*vr[h]+vi[h]*vi[h];thd=100*Math.sqrt(sum)/Math.hypot(vr[1],vi[1]);}
        }
        if(dutyMode&&max-min>.02&&span>0){
            double high=0,rails=0,range=max-min,mid=(max+min)/2;time=0;
            for(int k=0;k<n;k++){
                double end=time+dt[k],weight=end-Math.max(time,start);
                if(weight>0){if(v[k]>=mid)high+=weight;if(v[k]<=min+range*.1||v[k]>=max-range*.1)rails+=weight;}
                time=end;
            }
            if(rails/span>=.92&&high>0&&high<span)duty=100*high/span;
        }
        return new Result(phase,q,thd,harmonics,duty);
    }
}
