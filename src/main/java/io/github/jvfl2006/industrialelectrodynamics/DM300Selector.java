package io.github.jvfl2006.industrialelectrodynamics;

import static io.github.jvfl2006.industrialelectrodynamics.DM300Mode.*;

/** Rotary detents. SELECT cycles the real instrument's secondary functions. */
final class DM300Selector {
    enum Position {
        POWER_OFF("OFF","",OFF),
        VOLTAGE("V","DC/AC",DCV,ACV,AC_DC_V),
        CLAMP("A","DC/AC",DCA,ACA,AC_DC_I,INRUSH),
        SHUNT("A IN","20A",SHUNT_DC,SHUNT_AC),
        RESISTANCE("Ω","CONT",OHMS,CONT),
        DIODE_TEST("DIODE","",DIODE),
        REACTIVE("C/L","F/H",CAP,IND),
        FREQUENCY("Hz/%","DUTY",HZ,HZ_I,DUTY),
        PEAK("PEAK","V/A",PEAK_V,PEAK_I),
        POWER("PWR","W/VA",WATTS,VA,VAR,ENERGY),
        IMPEDANCE_PHASE("PF/Z","PHASE",PF,PHASE,IMPEDANCE),
        DIAGNOSTIC("DIAG","THD",THD,NCV,THREE_PHASE);
        final String label,marking;final DM300Mode[] modes;
        Position(String label,String marking,DM300Mode... modes){this.label=label;this.marking=marking;this.modes=modes;}
        String titleKey(){return "ied.dm300.group."+name().toLowerCase(java.util.Locale.ROOT);}
        DM300Mode next(DM300Mode m,int step){
            for(int i=0;i<modes.length;i++)if(modes[i]==m)return modes[Math.floorMod(i+step,modes.length)];
            return modes[0];
        }
        int index(DM300Mode m){for(int i=0;i<modes.length;i++)if(modes[i]==m)return i;return 0;}
    }
    static final Position[] POSITIONS=Position.values();
    private DM300Selector(){}
    static Position position(DM300Mode mode){
        for(var p:POSITIONS)for(var m:p.modes)if(m==mode)return p;
        return Position.POWER_OFF;
    }
    static double angle(Position p){return 2*Math.PI*p.ordinal()/POSITIONS.length;}
    static Position at(double dx,double dy){
        double angle=Math.atan2(dx,-dy);
        return POSITIONS[Math.floorMod((int)Math.round(angle*POSITIONS.length/(2*Math.PI)),POSITIONS.length)];
    }
    static Position step(Position p,int step){return POSITIONS[Math.floorMod(p.ordinal()+step,POSITIONS.length)];}
}
