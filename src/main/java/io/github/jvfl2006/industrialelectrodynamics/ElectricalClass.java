package io.github.jvfl2006.industrialelectrodynamics;
/** Shared fictional IED insulation envelope; not real engineering ratings. */
public enum ElectricalClass {
    LV("LV",1000d,5000d,0x8b939e),
    MV("MV",36000d,150000d,0x42a66f),
    HV("HV",145000d,550000d,0x528cd8),
    HV_PLUS("HV+",245000d,900000d,0x9671dc),
    EHV("EHV",550000d,1500000d,0xd9a23c),
    UHV("UHV",1200000d,5000000d,0xde813b),
    UHV_PLUS("UHV+",5000000d,15000000d,0xd65050),
    EXPERIMENTAL("Experimental",10000000d,30000000d,0xcf65ab);
    public final String label;public final double nominalRms,withstandPeak;public final int color;
    ElectricalClass(String label,double nominalRms,double withstandPeak,int color){this.label=label;this.nominalRms=nominalRms;this.withstandPeak=withstandPeak;this.color=color;}
    public static ElectricalClass exactNominal(double volts){
        for(var c:values())if(c.nominalRms==volts)return c;
        throw new IllegalArgumentException("No exact nominal class for "+volts);
    }
    public static ElectricalClass containing(double rms){
        if(!Double.isFinite(rms)||rms<0)throw new IllegalArgumentException("invalid RMS voltage");
        for(var c:values())if(rms<=c.nominalRms)return c;
        throw new IllegalArgumentException("Voltage outside IED class envelope");
    }
}
