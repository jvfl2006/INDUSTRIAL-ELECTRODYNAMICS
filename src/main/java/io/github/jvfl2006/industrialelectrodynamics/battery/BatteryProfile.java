package io.github.jvfl2006.industrialelectrodynamics.battery;

/** Immutable pack parameters; reference fixtures and constructed lead packs share the same solver. */
public final class BatteryProfile {
    public final BatteryChemistry chemistry;
    public final String reference;
    public final double nominalV,ah,chargeV,cutV,standardCharge,maxCharge,continuous,pulse;
    public final double chargeMinC,chargeMaxC,dischargeMinC,dischargeMaxC,r0,r1,tau,heatCapacity,cooling,efficiency,monthlyLoss,cycleLife,failureC,massKg;
    private final double voltageScale;
    public final boolean constructedLead,constructedCell;
    private BatteryProfile(BatteryChemistry c,String reference,double v,double ah,double r0,double r1,double heatCapacity,double cooling,double massKg,double cycleLife,double terminalAmps){
        this.chemistry=c;this.reference=reference;this.constructedLead=reference.equals("Constructed lead-acid");this.constructedCell=reference.startsWith("Cell group: ");this.voltageScale=v/c.nominalV;this.nominalV=v;this.ah=ah;
        double a=ah/c.ah;
        chargeV=c.chargeV*voltageScale;cutV=c.cutV*voltageScale;
        standardCharge=Math.min(c.standardCharge*a,terminalAmps);maxCharge=Math.min(c.maxCharge*a,terminalAmps);continuous=Math.min(c.continuous*a,terminalAmps);pulse=Math.min((constructedCell&&c==BatteryChemistry.LFP?560:c.pulse)*a,terminalAmps*3.2);
        chargeMinC=c.chargeMinC;chargeMaxC=c.chargeMaxC;dischargeMinC=c.dischargeMinC;dischargeMaxC=c.dischargeMaxC;
        this.r0=r0;this.r1=r1;tau=c.tau;this.heatCapacity=heatCapacity;this.cooling=cooling;
        efficiency=c.efficiency;monthlyLoss=c.monthlyLoss;this.cycleLife=cycleLife;failureC=c.failureC;this.massKg=massKg;
        for(double n:new double[]{v,ah,r0,r1,heatCapacity,cooling,massKg,cycleLife})if(!Double.isFinite(n)||n<=0)throw new IllegalArgumentException("Invalid pack parameter");
    }
    private static final BatteryProfile[] REFERENCES=java.util.Arrays.stream(BatteryChemistry.values()).map(c->new BatteryProfile(c,c.reference,c.nominalV,c.ah,c.r0,c.r1,c.heatCapacity,c.cooling,c.massKg,c.cycleLife,Double.POSITIVE_INFINITY)).toArray(BatteryProfile[]::new);
    public static BatteryProfile reference(BatteryChemistry c){return REFERENCES[c.ordinal()];}
    static BatteryProfile lead(double v,double ah,double r0,double r1,double thermal,double cooling,double mass,double cycles){
        return new BatteryProfile(BatteryChemistry.LEAD_AGM,"Constructed lead-acid",v,ah,r0,r1,thermal,cooling,mass,cycles,Double.POSITIVE_INFINITY);
    }
    /** Uniform group of manufactured cells in parallel, independent from flooded-plate geometry. */
    public static BatteryProfile cellGroup(BatteryChemistry c,int parallel,double cooling) {
        if(c==BatteryChemistry.LEAD_AGM||parallel<1||parallel>128||!Double.isFinite(cooling)||cooling<=0)
            throw new IllegalArgumentException("Invalid sealed cell group");
        double count=(double)c.series*c.parallel;
        return new BatteryProfile(c,"Cell group: "+c.reference,c.nominalV/c.series,c.ah/c.parallel*parallel,
            c==BatteryChemistry.LI_ION?.025/parallel:c.r0*c.parallel/c.series/parallel,
            c==BatteryChemistry.LI_ION?.012/parallel:c.r1*c.parallel/c.series/parallel,
            c.heatCapacity/count*parallel,cooling,c.massKg/count*parallel,c.cycleLife,Double.POSITIVE_INFINITY);
    }
    BatteryProfile withBusbar(double totalR,double limit,double copperKg){
        return new BatteryProfile(chemistry,reference,nominalV,ah,totalR,r1,heatCapacity+copperKg*385,cooling,massKg+copperKg,cycleLife,limit);
    }
    public double voltage(double s){return constructedCell&&chemistry==BatteryChemistry.LI_ION?CellPackPerformance.lithiumVoltage(s):chemistry.voltage(s)*voltageScale;}
    public double integral(double s){return constructedCell&&chemistry==BatteryChemistry.LI_ION?CellPackPerformance.lithiumIntegral(s):chemistry.integral(s)*voltageScale;}
    public double maxSlope(){return constructedCell&&chemistry==BatteryChemistry.LI_ION?CellPackPerformance.lithiumMaxSlope():chemistry.maxSlope()*voltageScale;}
    public double resistance(double s,double t,double h){
        if(!constructedCell)return chemistry.resistance(s,t,h)*r0/chemistry.r0;
        return CellPackPerformance.resistance(chemistry,r0,s,t,h);
    }
    public double nominalWh(){return nominalV*ah;}
}
