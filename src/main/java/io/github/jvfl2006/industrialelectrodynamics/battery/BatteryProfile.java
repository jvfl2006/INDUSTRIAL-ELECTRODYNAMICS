package io.github.jvfl2006.industrialelectrodynamics.battery;

/** Immutable pack parameters; reference fixtures and constructed lead packs share the same solver. */
public final class BatteryProfile {
    public final BatteryChemistry chemistry;
    public final String reference;
    public final double nominalV,ah,chargeV,cutV,standardCharge,maxCharge,continuous,pulse;
    public final double chargeMinC,chargeMaxC,dischargeMinC,dischargeMaxC,r0,r1,tau,heatCapacity,cooling,efficiency,monthlyLoss,cycleLife,failureC,massKg;
    private final double voltageScale;
    private BatteryProfile(BatteryChemistry c,String reference,double v,double ah,double r0,double r1,double heatCapacity,double cooling,double massKg,double cycleLife){
        this.chemistry=c;this.reference=reference;this.voltageScale=v/c.nominalV;this.nominalV=v;this.ah=ah;
        double a=ah/c.ah;
        chargeV=c.chargeV*voltageScale;cutV=c.cutV*voltageScale;
        standardCharge=c.standardCharge*a;maxCharge=c.maxCharge*a;continuous=c.continuous*a;pulse=c.pulse*a;
        chargeMinC=c.chargeMinC;chargeMaxC=c.chargeMaxC;dischargeMinC=c.dischargeMinC;dischargeMaxC=c.dischargeMaxC;
        this.r0=r0;this.r1=r1;tau=c.tau;this.heatCapacity=heatCapacity;this.cooling=cooling;
        efficiency=c.efficiency;monthlyLoss=c.monthlyLoss;this.cycleLife=cycleLife;failureC=c.failureC;this.massKg=massKg;
        for(double n:new double[]{v,ah,r0,r1,heatCapacity,cooling,massKg,cycleLife})if(!Double.isFinite(n)||n<=0)throw new IllegalArgumentException("Invalid pack parameter");
    }
    private static final BatteryProfile[] REFERENCES=java.util.Arrays.stream(BatteryChemistry.values()).map(c->new BatteryProfile(c,c.reference,c.nominalV,c.ah,c.r0,c.r1,c.heatCapacity,c.cooling,c.massKg,c.cycleLife)).toArray(BatteryProfile[]::new);
    public static BatteryProfile reference(BatteryChemistry c){return REFERENCES[c.ordinal()];}
    static BatteryProfile lead(double v,double ah,double r0,double r1,double thermal,double cooling,double mass,double cycles){
        return new BatteryProfile(BatteryChemistry.LEAD_AGM,"Constructed lead-acid",v,ah,r0,r1,thermal,cooling,mass,cycles);
    }
    public double voltage(double s){return chemistry.voltage(s)*voltageScale;}
    public double integral(double s){return chemistry.integral(s)*voltageScale;}
    public double maxSlope(){return chemistry.maxSlope()*voltageScale;}
    public double resistance(double s,double t,double h){return chemistry.resistance(s,t,h)*r0/chemistry.r0;}
    public double nominalWh(){return nominalV*ah;}
}
