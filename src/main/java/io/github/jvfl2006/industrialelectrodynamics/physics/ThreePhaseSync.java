package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Three phase differential (no absolute ground required) synch-check. */
public final class ThreePhaseSync {
    private ThreePhaseSync(){}
    public record Vector(double angle,double lineRms){}
    public static Vector vector(double a,double b,double c){
        double alpha=(2*a-b-c)/3,beta=(b-c)/Math.sqrt(3);
        return new Vector(Math.atan2(beta,alpha),Math.hypot(alpha,beta)*Math.sqrt(1.5));
    }
    public static double delta(double a,double b){return Math.IEEEremainder(a-b,2*Math.PI);}
    public record Sample(double volts,double hz,double angle,boolean valid){}
    public static final class Tracker{
        private double last,filtered;private int count;
        public void reset(){count=0;last=filtered=0;}
        public Sample sample(Vector v,double dt){
            if(!Double.isFinite(v.lineRms)||v.lineRms<1||!Double.isFinite(dt)||dt<=0){reset();return new Sample(0,0,0,false);}
            if(count==0){last=v.angle;count++;return new Sample(v.lineRms,0,v.angle,false);}
            double f=delta(v.angle,last)/(2*Math.PI*dt);last=v.angle;
            if(!Double.isFinite(f)||Math.abs(f)>500){reset();return new Sample(v.lineRms,0,v.angle,false);}
            filtered=count==1?f:filtered+(f-filtered)*Math.min(1,dt/.025);count=Math.min(100000,count+1);
            return new Sample(v.lineRms,filtered,v.angle,count>4&&Math.abs(filtered)>=1);
        }
    }
    public record Limits(double voltageFraction,double hz,double degrees,double seconds){
        public Limits{if(!Double.isFinite(voltageFraction)||voltageFraction<.005||voltageFraction>.1||!Double.isFinite(hz)||hz<.01||hz>.5||!Double.isFinite(degrees)||degrees<1||degrees>15||!Double.isFinite(seconds)||seconds<.05||seconds>1)throw new IllegalArgumentException("Sync limits");}
    }
    public static boolean ready(Sample generator,Sample bus,Limits limits){
        return generator.valid&&bus.valid&&Math.signum(generator.hz)==Math.signum(bus.hz)&&Math.abs(generator.volts-bus.volts)<=bus.volts*limits.voltageFraction
            &&Math.abs(generator.hz-bus.hz)<=limits.hz&&Math.abs(Math.toDegrees(delta(generator.angle,bus.angle)))<=limits.degrees;
    }
}
