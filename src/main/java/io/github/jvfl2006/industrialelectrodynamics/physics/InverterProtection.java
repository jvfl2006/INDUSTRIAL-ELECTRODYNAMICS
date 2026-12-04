package io.github.jvfl2006.industrialelectrodynamics.physics;

/** Game inverter output protection. Rating is a peak semiconductor current limit,
 * continuous RMS rating is peak/sqrt(2). Not a real equipment specification. */
public final class InverterProtection {
    public static final double SHORT_SECONDS=.002, CONDUCTION_R=.005;
    private final double[] shortTime, meanSquare;
    public record Fault(String code,int phase,double measured,double limit){}
    public InverterProtection(int phases){
        if(phases<1||phases>3)throw new IllegalArgumentException("Invalid phase count");
        shortTime=new double[phases];meanSquare=new double[phases];
    }
    public Fault sample(int phase,double target,double voltage,double current,double limit,double rating,double dt,boolean live){
        if(!Double.isFinite(target)||!Double.isFinite(voltage)||!Double.isFinite(current)||!Double.isFinite(limit)||!Double.isFinite(rating)||rating<=0||!Double.isFinite(dt)||dt<=0)return null;
        double i=live?Math.abs(current):0;
        double continuous=rating/Math.sqrt(2);
        meanSquare[phase]+=(i*i-meanSquare[phase])*(-Math.expm1(-dt/.25));
        boolean shorted=live&&limit>=rating*.8&&i>=limit*.95&&Math.abs(target)>=1&&Math.abs(voltage)<=Math.abs(target)*.2;
        shortTime[phase]=shorted?shortTime[phase]+dt:0;
        if(shortTime[phase]>=SHORT_SECONDS)return new Fault("INV-007 SHORT CIRCUIT",phase,i,limit*.95);
        double rms=Math.sqrt(Math.max(0,meanSquare[phase]));
        if(live&&rms>continuous*1.10)return new Fault("INV-008 OVERLOAD RMS",phase,rms,continuous*1.10);
        return null;
    }
    public double[] state(){double[] a=new double[shortTime.length*2];System.arraycopy(shortTime,0,a,0,shortTime.length);System.arraycopy(meanSquare,0,a,shortTime.length,meanSquare.length);return a;}
    public void restore(double[] a){if(a.length!=2*shortTime.length)return;for(double v:a)if(!Double.isFinite(v)||v<0)return;System.arraycopy(a,0,shortTime,0,shortTime.length);System.arraycopy(a,shortTime.length,meanSquare,0,meanSquare.length);}
    public void clearShort(){java.util.Arrays.fill(shortTime,0);}
    public static double conductionJ(double current,double dt){return CONDUCTION_R*current*current*dt;}
    /** Reserve enough energy for both worst-case AC export and conduction loss. */
    public static double budgetLimit(double stored,double efficiency,double dt,int phases,double peak,double rating){
        return AveragedInverterPort.limit(stored,efficiency,dt,phases,peak+CONDUCTION_R*rating*efficiency,rating);
    }
}
