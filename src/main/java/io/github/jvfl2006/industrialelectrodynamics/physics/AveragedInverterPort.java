package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Current-limited averaged voltage port, passive sign convention.
 * Positive exported power is bounded by |target|*limit even with an external source. */
public record AveragedInverterPort(double target,double resistance,double limit) {
    public static final double LEAK=1e-8;
    public AveragedInverterPort {
        if(!Double.isFinite(target)||!Double.isFinite(resistance)||resistance<=0
            ||!Double.isFinite(limit)||limit<0)throw new IllegalArgumentException("Invalid port");
    }
    public record Tangent(double g,double intercept){}
    public Tangent tangent(double v){
        double i=(v-target)/resistance;
        if(i>limit)return new Tangent(LEAK,limit);
        if(i< -limit)return new Tangent(LEAK,-limit);
        if(limit==0)return new Tangent(LEAK,0);
        return new Tangent(LEAK+1/resistance,-target/resistance);
    }
    /** Chord linearization anchored at the desired voltage. Unlike the
     * nearly-zero derivative in saturation, it does not predict huge open-circuit
     * voltages. It has exactly the same residual at the current iterate. */
    public Tangent chord(double v){
        double delta=v-target;
        double slope=limit==0?0:Math.min(1/resistance,limit/Math.max(1e-30,Math.abs(delta)));
        return new Tangent(LEAK+slope,-target*slope);
    }
    public double current(double v){
        return Math.max(-limit,Math.min(limit,(v-target)/resistance))+LEAK*v;
    }
    public static double limit(double stored,double efficiency,double dt,int phases,double peak,double rating){
        if(!Double.isFinite(stored)||!Double.isFinite(efficiency)||!Double.isFinite(dt)||!Double.isFinite(peak)
            ||!Double.isFinite(rating)||stored<0||efficiency<=0||efficiency>1||dt<=0||phases<1||rating<0)
            throw new IllegalArgumentException("Invalid limit");
        return Math.min(rating,stored*efficiency/(dt*phases*Math.max(.1,Math.abs(peak))));
    }
    /** Conservative sinusoidal modulation: full H bridge or symmetric four-leg approximation. */
    public static double peak(double dcVolts,double requestedRms,boolean three){
        return Math.max(0,Math.min(Math.max(0,dcVolts)*(three?.5:1),requestedRms*Math.sqrt(2)));
    }
}
