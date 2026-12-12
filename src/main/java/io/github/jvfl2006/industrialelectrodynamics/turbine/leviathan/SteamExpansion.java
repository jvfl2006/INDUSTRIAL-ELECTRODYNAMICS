package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;

/** Conservative batch accounting. A calibrated profile must be supplied by
 * an independently validated thermodynamic adapter; there is no default profile. */
public final class SteamExpansion {
    private SteamExpansion(){}
    public record State(double absolutePressurePa,double kelvin,double enthalpyJkg,double entropyJkgK){
        public State{
            if(!Double.isFinite(absolutePressurePa)||absolutePressurePa<=0||!Double.isFinite(kelvin)||kelvin<=0||
               !Double.isFinite(enthalpyJkg)||enthalpyJkg<0||!Double.isFinite(entropyJkgK)||entropyJkgK<0)
                throw new IllegalArgumentException("invalid steam state");
        }
    }
    public record Budget(double inputJ,double exhaustJ,double shaftAvailableJ,double rejectedJ){}
    public static Budget budget(double massKg,State inlet,State outlet,double isentropicOutletH,double efficiency,double mechanicalEfficiency){
        if(!Double.isFinite(massKg)||massKg<0||!Double.isFinite(isentropicOutletH)||isentropicOutletH<0||
           !Double.isFinite(efficiency)||efficiency<0||efficiency>1||!Double.isFinite(mechanicalEfficiency)||mechanicalEfficiency<0||mechanicalEfficiency>1||
           outlet.absolutePressurePa()>=inlet.absolutePressurePa()||outlet.entropyJkgK()<inlet.entropyJkgK()||
           outlet.enthalpyJkg()>inlet.enthalpyJkg()||isentropicOutletH>outlet.enthalpyJkg())
            throw new IllegalArgumentException("invalid expansion");
        double input=massKg*inlet.enthalpyJkg(),exhaust=massKg*outlet.enthalpyJkg();
        double difference=massKg*(inlet.enthalpyJkg()-outlet.enthalpyJkg());
        double available=Math.min(difference,massKg*(inlet.enthalpyJkg()-isentropicOutletH)*efficiency)*mechanicalEfficiency;
        if(!Double.isFinite(input)||!Double.isFinite(exhaust)||!Double.isFinite(available)||!Double.isFinite(difference))
            throw new IllegalArgumentException("unbounded thermal budget");
        return new Budget(input,exhaust,available,Math.max(0,difference-available));
    }
}
