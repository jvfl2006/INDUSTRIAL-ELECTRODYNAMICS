package io.github.jvfl2006.industrialelectrodynamics.battery;

/**
 * Parametric flooded lead-acid compartment layout. All dimensions use SI internally.
 * Uniform plate stacks in isolated, identical compartments; one series string per row.
 * Capacity derives from the limiting electrode and electrolyte, not the case rating.
 * Engineering game estimates, not manufacturing specifications.
 */
public record LeadAcidDesign(int series,int parallel,int positivePlates,int widthCm,int heightCm,
                             int thicknessMm,int separatorMm,int fillPercent,boolean reversed) {
    public enum Case {
        COMPACT("lead_battery_compact",1,1,1), COMMERCIAL("lead_battery_commercial",2,1,1),
        INDUSTRIAL("lead_battery_industrial",3,1,2), STATIONARY("lead_battery_stationary",3,2,2),
        HIGH_CAPACITY("lead_battery_high_capacity",4,2,3), CENTRAL("lead_battery_central",4,4,3);
        public final String id;public final int width,height,depth;
        Case(String id,int w,int h,int d){this.id=id;width=w;height=h;depth=d;}
        public static Case byId(String id){for(var c:values())if(c.id.equals(id))return c;throw new IllegalArgumentException("Unknown battery case");}
    }
    public static double usableWidth(Case c){return c.width-.16;}
    public static double usableDepth(Case c){return c.depth-.16;}
    public static double usableHeight(Case c){return c.height-.40;}
    public static LeadAcidDesign defaults(){return new LeadAcidDesign(6,1,5,12,15,3,2,80,false);}
    public record Result(BatteryProfile profile,double positiveKg,double negativeKg,double electrolyteLitres,double volumeM3,double occupiedFraction,double massKg,double stackDepthM,double compartmentWidthM,double compartmentDepthM){}
    private static void range(int n,int min,int max,String name){if(n<min||n>max)throw new IllegalArgumentException(name+" out of range ("+min+".."+max+")");}
    public Result calculate(Case c){
        range(series,1,256,"Series");range(parallel,1,128,"Parallel");range(positivePlates,1,128,"Positive plates");
        range(widthCm,2,200,"Plate width");range(heightCm,2,200,"Plate height");range(thicknessMm,1,20,"Plate thickness");
        range(separatorMm,1,15,"Separator");range(fillPercent,30,95,"Electrolyte fill");
        int count=Math.multiplyExact(series,parallel);
        if(count>4096)throw new IllegalArgumentException("Too many compartments");
        double w=widthCm*.01,h=heightCm*.01,t=thicknessMm*.001,gap=separatorMm*.001;
        int negative=positivePlates+1,plates=positivePlates+negative;
        double stack=plates*t+(plates-1)*gap;
        // Allow multiple decks of equal height, with isolated trays and service clearance.
        double cw=w+.025,cd=stack+.025,ch=h+.06;
        int columns=(int)Math.floor(usableWidth(c)/cw),rows=(int)Math.floor(usableDepth(c)/cd),decks=(int)Math.floor(usableHeight(c)/ch);
        if(columns<1||rows<1||decks<1||count>(long)columns*rows*decks)throw new IllegalArgumentException("Plate stacks and isolated compartments do not fit");
        double area=w*h, posVolume=positivePlates*area*t,negVolume=negative*area*t;
        double posKg=posVolume*6500,negKg=negVolume*7800;
        double voidLitres=Math.max(0,(cw*cd*(h+.025)-posVolume-negVolume)*1000);
        double acidL=voidLitres*fillPercent/100;
        // Faraday: 2 mol electrons per mol Pb/PbO2; 1 mol H2SO4 per mol electrons.
        double positiveAh=posKg*223.9*.35,negativeAh=negKg*258.7*.35,acidAh=acidL*1.26*.35/0.098079*26.801*.60;
        double cellAh=Math.min(positiveAh,Math.min(negativeAh,acidAh));
        double wet=Math.min(1,fillPercent/80.0);cellAh*=wet;
        double massCell=posKg+negKg+acidL*1.26+cw*cd*ch*180;
        double mass=massCell*count;
        double gross=(double)c.width*c.height*c.depth;
        if(mass>gross*4500)throw new IllegalArgumentException("Structural mass limit exceeded");
        double activeArea=2*positivePlates*area*wet;
        // Effective ionic path plus plates and interconnects, calibrated against reference AGM.
        double cellR=gap/(45*activeArea)+.000012/activeArea+.00005;
        double r=cellR*series/parallel;
        double thermal=Math.max(100,mass*700),surface=2.0*(c.width*c.height+c.width*c.depth+c.depth*c.height);
        double cooling=surface*4;
        double cycles=400*Math.sqrt(thicknessMm/3.0);
        var profile=BatteryProfile.lead(2.0*series,cellAh*parallel,r,r*1.5,thermal,cooling,mass,cycles);
        return new Result(profile,posKg*count,negKg*count,acidL*count,cw*cd*ch*count,cw*cd*ch*count/gross,mass,stack,cw,cd);
    }
}
