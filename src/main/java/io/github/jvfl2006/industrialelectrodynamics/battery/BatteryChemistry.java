package io.github.jvfl2006.industrialelectrodynamics.battery;

/**
 * Reference packs, not universal chemistry specifications. All resistance values used by
 * the model are effective DC parameters; see docs/battery-core.md for provenance/calibration.
 */
public enum BatteryChemistry {
    LEAD_AGM("CSB GPL121000",6,1,12,100,14.4,10.5,30,30,50,800,-15,40,-15,50,
        .0032,.006,35,25_000,8,.90,.034,400,110,33.5,
        new double[]{0,11.7,11.88,11.98,12.08,12.18,12.28,12.38,12.48,12.58,12.68,12.8}),
    NICD("Saft SBM 84",10,1,12,84,14.5,10,16.8,42,84,168,-20,45,-20,50,
        .0102,.004,18,42_000,9,.85,.15,1500,130,49,
        new double[]{0,10.8,12,12.4,12.5,12.6,12.7,12.8,12.9,13,13.2,13.5}),
    LI_ION("Samsung INR21700-50E",3,30,10.8,147,12.6,7.5,73.5,147,294,441,0,45,-20,60,
        .0045,.0035,20,6500,5,.99,.02,500,140,6.21,
        new double[]{0,9,10.35,10.65,10.86,11.04,11.22,11.43,11.64,11.94,12.24,12.6}),
    LFP("EVE LF280K",4,1,12.8,280,14.6,10,140,280,280,280,0,55,-20,55,
        .0014,.0018,30,22_000,8,.995,.02,6000,200,21.68,
        new double[]{0,10,12.8,13.04,13.12,13.16,13.2,13.24,13.28,13.32,13.4,13.6}),
    // New reference-cell estimates, not validated abuse or lifetime measurements.
    NMC("NGE NMC5",1,1,3.66,5.45,4.2,2.8,2.725,5.45,54.5,54.5,0,45,-20,55,
        .006,.004,20,180,0.4,.99,.025,4000,140,.190,
        new double[]{0,2.8,3.35,3.5,3.58,3.65,3.72,3.8,3.88,3.98,4.08,4.2}),
    LTO("Toshiba SCiB 23Ah",1,1,2.3,23,2.7,1.5,23,46,69,92,-10,45,-30,55,
        .0015,.001,12,500,0.6,.995,.015,10000,200,.550,
        new double[]{0,1.5,2.0,2.12,2.19,2.23,2.28,2.33,2.38,2.43,2.52,2.7}),
    NIMH("Panasonic eneloop BK-3MCC",1,1,1.2,1.9,1.5,1.0,.19,.95,1.9,3.8,0,40,-20,50,
        .035,.025,45,28,.10,.78,.01,1000,110,.027,
        new double[]{0,1.0,1.12,1.18,1.21,1.23,1.25,1.27,1.29,1.31,1.35,1.42}),
    SODIUM_ION("HiNa NaCR32140-MP10",1,1,3.0,10,3.95,1.5,5,10,30,50,0,45,-20,55,
        .008,.005,30,260,.35,.97,.03,3000,150,.273,
        new double[]{0,1.5,2.1,2.35,2.55,2.72,2.9,3.08,3.25,3.42,3.6,3.95});

    // First point is true exhaustion, second is 1% remaining; other points are 10% increments.
    private static final double[] SOC={0,.01,.1,.2,.3,.4,.5,.6,.7,.8,.9,1};
    public final String reference;
    public final int series,parallel;
    public final double nominalV,ah,chargeV,cutV,standardCharge,maxCharge,continuous,pulse;
    public final double chargeMinC,chargeMaxC,dischargeMinC,dischargeMaxC;
    public final double r0,r1,tau,heatCapacity,cooling,efficiency,monthlyLoss,cycleLife,failureC,massKg;
    private final double[] ocv;
    BatteryChemistry(String reference,int series,int parallel,double nominalV,double ah,double chargeV,double cutV,
            double standardCharge,double maxCharge,double continuous,double pulse,double chargeMinC,double chargeMaxC,
            double dischargeMinC,double dischargeMaxC,double r0,double r1,double tau,double heatCapacity,double cooling,
            double efficiency,double monthlyLoss,double cycleLife,double failureC,double massKg,double[] ocv){
        this.reference=reference;this.series=series;this.parallel=parallel;this.nominalV=nominalV;this.ah=ah;
        this.chargeV=chargeV;this.cutV=cutV;this.standardCharge=standardCharge;this.maxCharge=maxCharge;
        this.continuous=continuous;this.pulse=pulse;this.chargeMinC=chargeMinC;this.chargeMaxC=chargeMaxC;
        this.dischargeMinC=dischargeMinC;this.dischargeMaxC=dischargeMaxC;this.r0=r0;this.r1=r1;this.tau=tau;
        this.heatCapacity=heatCapacity;this.cooling=cooling;this.efficiency=efficiency;this.monthlyLoss=monthlyLoss;
        this.cycleLife=cycleLife;this.failureC=failureC;this.massKg=massKg;this.ocv=ocv.clone();
    }
    public double voltage(double soc){
        double s=Math.max(0,Math.min(1,soc));
        for(int j=1;j<SOC.length;j++)if(s<=SOC[j])
            return ocv[j-1]+(ocv[j]-ocv[j-1])*(s-SOC[j-1])/(SOC[j]-SOC[j-1]);
        return ocv[ocv.length-1];
    }
    /** Exact integral of piecewise-linear OCV, in volts per unit SOC. */
    public double integral(double soc){
        double s=Math.max(0,Math.min(1,soc)),sum=0;
        for(int j=1;j<SOC.length;j++){
            double width=Math.max(0,Math.min(s,SOC[j])-SOC[j-1]);
            double slope=(ocv[j]-ocv[j-1])/(SOC[j]-SOC[j-1]);
            sum+=width*(ocv[j-1]+.5*slope*width);
            if(s<=SOC[j])break;
        }
        return sum;
    }
    public double maxSlope(){
        double max=0;for(int j=1;j<SOC.length;j++)max=Math.max(max,(ocv[j]-ocv[j-1])/(SOC[j]-SOC[j-1]));
        return max;
    }
    public double resistance(double soc,double temperature,double soh){
        double empty=1-Math.max(0,Math.min(1,soc));
        double chargeFactor=this==NICD?1+.8*Math.pow(empty,2.5)/Math.pow(.9,2.5):1+2*Math.pow(empty,4);
        double cold=this==NICD?Math.pow(1.4,Math.max(0,25-temperature)/25):
            Math.exp(Math.min(4,Math.max(0,25-temperature)*(this==LEAD_AGM?.025:.04)));
        return r0*chargeFactor*cold*(1+2*(1-soh));
    }
    public double nominalWh(){return nominalV*ah;}
}
