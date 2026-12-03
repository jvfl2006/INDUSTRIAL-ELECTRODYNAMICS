package io.github.jvfl2006.industrialelectrodynamics;

import java.util.Locale;

/** UI metadata only. Ratings and availability come from the existing mode enum. */
final class DM300ModeInfo {
    enum Connection {
        NONE("none"), PROBES("probes"), CLAMP("clamp"), BOTH("both"), SERIES("series");
        final String key;Connection(String key){this.key="ied.dm300.connection."+key;}
    }
    private DM300ModeInfo(){}
    static Connection connection(DM300Mode m){
        if(m.shunt())return Connection.SERIES;
        if(m.probes&&m.clamp)return Connection.BOTH;
        if(m.probes)return Connection.PROBES;
        if(m.clamp)return Connection.CLAMP;
        return Connection.NONE;
    }
    static String titleKey(DM300Mode m){return "ied.dm300.mode."+m.name().toLowerCase(Locale.ROOT);}
    static String helpKey(DM300Mode m){return titleKey(m)+".help";}
    static String rating(DM300Mode m){
        if(!m.supported()||m==DM300Mode.OFF)return "";
        return switch(m){
            case DCV,AC_DC_V->"2 kV";
            case ACV->"1.5 kV RMS";
            case DCA,ACA,AC_DC_I->"2 kA";
            case SHUNT_DC,SHUNT_AC->"20 A";
            case OHMS,CONT->"60 MΩ";
            case CAP->"100 mF";
            case IND->"100 H";
            case DIODE->"3 V";
            case HZ,HZ_I->"1 MHz*";
            case PEAK_V->"2.12 kV";
            case PEAK_I->"2.83 kA";
            case WATTS->"3 MW";
            case VA->"3 MVA";
            case VAR->"3 Mvar";
            case IMPEDANCE->"60 MΩ";
            case PHASE->"±180°";
            case PF->"|PF| ≤ 1";
            case DUTY->"0–100%";
            case THD->"H2–H20*";
            default->"";
        };
    }
}
