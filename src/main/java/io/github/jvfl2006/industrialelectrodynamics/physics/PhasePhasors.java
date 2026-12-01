package io.github.jvfl2006.industrialelectrodynamics.physics;

/** Least-squares fundamental phasor estimate with DC offset removed.
 * Frequency comes from interpolated rising crossings of measured phase A.
 * Requires at least two crossings and a sufficiently sinusoidal signal.
 */
public final class PhasePhasors {
    private PhasePhasors(){}
    public record Reading(double hz,double a,double b,double c,double angleB,double angleC){}
    private record Fit(double rms,double angle){}
    public static Reading estimate(double[] a,double[] b,double[] c,double dt){
        if(a.length<8||a.length!=b.length||a.length!=c.length||!Double.isFinite(dt)||dt<=0)return null;
        double mean=0;for(double v:a){if(!Double.isFinite(v))return null;mean+=v;}mean/=a.length;
        double first=Double.NaN,last=0;int crossings=0;
        for(int j=1;j<a.length;j++)if(a[j-1]<=mean&&a[j]>mean){
            double x=(j-1+(mean-a[j-1])/(a[j]-a[j-1]))*dt;
            if(crossings++==0)first=x;last=x;
        }
        if(crossings<2||last<=first)return null;
        double hz=(crossings-1)/(last-first);
        if(hz*dt>.1||hz<=0)return null;
        var fa=fit(a,dt,hz);var fb=fit(b,dt,hz);var fc=fit(c,dt,hz);
        if(fa==null||fb==null||fc==null)return null;
        return new Reading(hz,fa.rms,fb.rms,fc.rms,angle(fb.angle-fa.angle),angle(fc.angle-fa.angle));
    }
    private static double angle(double x){return Math.toDegrees(Math.IEEEremainder(x,2*Math.PI));}
    private static Fit fit(double[] v,double dt,double hz){
        double sm=0,cm=0,vm=0;
        for(int j=0;j<v.length;j++){
            if(!Double.isFinite(v[j]))return null;
            double x=2*Math.PI*hz*j*dt;sm+=Math.sin(x);cm+=Math.cos(x);vm+=v[j];
        }
        sm/=v.length;cm/=v.length;vm/=v.length;
        double ss=0,cc=0,sc=0,sv=0,cv=0,vv=0;
        for(int j=0;j<v.length;j++){
            double x=2*Math.PI*hz*j*dt,s=Math.sin(x)-sm,c=Math.cos(x)-cm,z=v[j]-vm;
            ss+=s*s;cc+=c*c;sc+=s*c;sv+=s*z;cv+=c*z;vv+=z*z;
        }
        double det=ss*cc-sc*sc;
        if(det<=1e-12||vv<1e-6)return null;
        double x=(sv*cc-cv*sc)/det,y=(cv*ss-sv*sc)/det;
        double rms=Math.hypot(x,y)/Math.sqrt(2);
        double error=Math.max(0,vv-x*sv-y*cv);
        if(rms<.01||error>.04*vv)return null;
        return new Fit(rms,Math.atan2(y,x));
    }
}
