package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Backward Euler series RL armature with a separately audited numerical loss.
 * Current is positive into the generator. The source limit only constrains
 * mechanical energy extraction; reflected reactive current remains bidirectional. */
public final class ArmatureCircuitPhysics {
    private ArmatureCircuitPhysics(){}
    public static final double LEAKAGE_TIME_SECONDS=.010;
    public record Companion(double target,double resistance){}
    public static Companion companion(double emf,double r,double l,double previous,double dt){
        if(!Double.isFinite(emf)||!Double.isFinite(r)||r<=0||!Double.isFinite(l)||l<0||!Double.isFinite(previous)||!Double.isFinite(dt)||dt<=0)throw new IllegalArgumentException("invalid armature companion");
        return new Companion(emf-l/dt*previous,r+l/dt);
    }
    public record Work(double shaftJ,double outputJ,double copperJ,double leakageJ,double clampJ,double magneticDeltaJ,double dampingJ,double residualJ){
        public double heatJ(){return copperJ+leakageJ+clampJ;}
    }
    public static Work work(double emf,double v,double i,double r,double l,double prev,double dt,double leak){
        var c=companion(emf,r,l,prev,dt);
        if(!Double.isFinite(v)||!Double.isFinite(i)||!Double.isFinite(leak)||leak<0)throw new ArithmeticException("invalid armature sample");
        double shaft=-emf*i*dt,output=-v*(i+leak*v)*dt,copper=r*i*i*dt,leakage=leak*v*v*dt;
        double di=i-prev,delta=l*di*(prev+.5*di),damping=.5*l*di*di;
        double clamp=(v-c.target()-c.resistance()*i)*i*dt;
        double scale=Math.max(1,Math.abs(shaft)+Math.abs(output)+copper+leakage+Math.abs(delta)+damping);
        if(!Double.isFinite(scale)||!Double.isFinite(clamp)||clamp < -1e-7*scale)throw new ArithmeticException("active armature clamp "+clamp+" J");
        clamp=Math.max(0,clamp);
        double residual=shaft-output-copper-leakage-clamp-delta-damping;
        if(!Double.isFinite(residual)||Math.abs(residual)>1e-7*scale)throw new ArithmeticException("armature energy residual "+residual+" J");
        return new Work(shaft,output,copper,leakage,clamp,delta,damping,residual);
    }
}
