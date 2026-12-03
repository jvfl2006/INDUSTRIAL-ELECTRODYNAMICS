package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.physics.DM300Math;

enum DM300Mode {
    OFF("OFF","",0,false,false), DCV("V DC","V",2000,true,false), ACV("V AC","V",1500,true,false),
    AC_DC_V("V AC+DC","V",2000,true,false), DCA("A DC","A",2000,false,true), ACA("A AC","A",2000,false,true),
    AC_DC_I("A AC+DC","A",2000,false,true), HZ("Hz","Hz",1e6,true,false), HZ_I("Hz (clamp)","Hz",1e6,false,true),
    PEAK_V("Peak V","V",Math.sqrt(2)*1500,true,false), PEAK_I("Peak A","A",Math.sqrt(2)*2000,false,true),
    WATTS("Active P","W",3e6,true,true), VA("Apparent S","VA",3e6,true,true),
    PF("Power factor","",1,true,true), ENERGY("Energy","Wh",Double.MAX_VALUE,true,true),
    IMPEDANCE("Magnitude Z","ohm",60e6,true,true),
    OHMS("Resistance","ohm",60e6,true,false), CONT("Continuity","ohm",60e6,true,false),
    DIODE("Diode","V",3,true,false), CAP("Capacitance","F",.1,true,false), IND("Inductance","H",100,true,false),
    DUTY("Duty cycle","%",100,true,false), NCV("NCV","",0,false,false), INRUSH("Inrush","A",2000,false,true),
    VAR("Reactive Q","var",3e6,true,true), PHASE("Phase","deg",180,true,true), THD("THD","%",Double.MAX_VALUE,true,false),
    THREE_PHASE("3-phase","",0,true,true), SHUNT_DC("Shunt DC","A",20,true,false), SHUNT_AC("Shunt AC","A",20,true,false);
    final String label,unit;final double limit;final boolean probes,clamp;
    DM300Mode(String label,String unit,double limit,boolean probes,boolean clamp){this.label=label;this.unit=unit;this.limit=limit;this.probes=probes;this.clamp=clamp;}
    static DM300Mode read(String name){try{return valueOf(name);}catch(IllegalArgumentException e){return DCA;}}
    boolean activeTest(){return this==OHMS||this==CONT||this==DIODE||this==CAP||this==IND;}
    boolean shunt(){return this==SHUNT_DC||this==SHUNT_AC;}
    int spectralHarmonics(){return this==THD?20:this==VAR||this==PHASE?1:0;}
    boolean supported(){return ordinal()<=IMPEDANCE.ordinal()||activeTest()||shunt()||this==DUTY||spectralHarmonics()>0;}
    double value(DM300Math.Reading r){return switch(this){
        case DCV->r.vdc();case ACV->r.vac();case AC_DC_V->r.vrms();
        case DCA,SHUNT_DC->r.idc();case ACA,SHUNT_AC->r.iac();case AC_DC_I->r.irms();
        case HZ->r.hzV();case HZ_I->r.hzI();case PEAK_V->r.peakV();case PEAK_I->r.peakI();
        case WATTS->r.watts();case VA->r.va();case PF->r.pf();case ENERGY->r.wh();
        case IMPEDANCE->r.irms()>1e-9?r.vrms()/r.irms():Double.NaN;
        case VAR->r.spectral().fundamentalVar();case PHASE->r.spectral().phaseDegrees();case THD->r.spectral().thdPercent();case DUTY->r.spectral().duty();
        default->Double.NaN;
    };}
}
