package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Display-only integration over ten electrical revolutions. Split the boundary
 * sample in time, never change instantaneous current or shaft reaction. */
public final class CyclePowerWindow {
    public static final double WINDOW_RADIANS=20*Math.PI;
    private MeasurementWindow[] windows;
    private double phase,seconds,torqueIntegral,shaftIntegral,target=WINDOW_RADIANS;
    private final double minimumSeconds;
    public CyclePowerWindow(){this(0);}
    public CyclePowerWindow(double minimumSeconds){if(!Double.isFinite(minimumSeconds)||minimumSeconds<0)throw new IllegalArgumentException("measurement interval");this.minimumSeconds=minimumSeconds;}
    public record Result(double seconds,double torqueNm,double shaftW,MeasurementWindow.Reading[] phases){}
    public void reset(){windows=null;phase=seconds=torqueIntegral=shaftIntegral=0;}
    public Result add(double[] v,double[] i,double torque,double shaftW,double dt,double radians){
        if(v.length!=i.length||v.length==0||!Double.isFinite(dt)||dt<=0||!Double.isFinite(radians)||radians<0||!Double.isFinite(torque)||!Double.isFinite(shaftW))throw new IllegalArgumentException("invalid cycle sample");
        if(radians<1e-12){reset();return null;}
        if(windows==null||windows.length!=v.length){reset();windows=new MeasurementWindow[v.length];for(int j=0;j<v.length;j++)windows[j]=new MeasurementWindow();}
        double left=radians;Result result=null;
        while(left>1e-12){
            if(phase==0)target=2*Math.PI*Math.max(10,Math.ceil(minimumSeconds*radians/(2*Math.PI*dt)-1e-9));
            double portion=Math.min(left,target-phase);
            double time=dt*portion/radians;
            if(time>0){for(int j=0;j<v.length;j++)windows[j].add(v[j],i[j],time);seconds+=time;torqueIntegral+=torque*time;shaftIntegral+=shaftW*time;}
            phase+=portion;left-=portion;
            if(phase>=target-1e-10){var m=new MeasurementWindow.Reading[v.length];for(int j=0;j<m.length;j++){m[j]=windows[j].reading();windows[j]=new MeasurementWindow();}result=new Result(seconds,torqueIntegral/seconds,shaftIntegral/seconds,m);phase=seconds=torqueIntegral=shaftIntegral=0;}
        }
        return result;
    }
}
