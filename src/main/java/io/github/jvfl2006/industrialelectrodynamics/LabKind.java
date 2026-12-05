package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.ResistorPhysics;
public enum LabKind {
    BATTERY_TEST("battery_core_test",0,0.01),
    LEAD_COMPACT("lead_battery_compact",0,0.01),
    LEAD_COMMERCIAL("lead_battery_commercial",0,0.01),
    LEAD_INDUSTRIAL("lead_battery_industrial",0,0.01),
    LEAD_STATIONARY("lead_battery_stationary",0,0.01),
    LEAD_HIGH_CAPACITY("lead_battery_high_capacity",0,0.01),
    LEAD_CENTRAL("lead_battery_central",0,0.01),
    CAPACITOR("industrial_capacitor", 0.0001, 0.05),
    REACTOR("industrial_reactor", 0.1, 0.05),
    MULTIMETER("multimeter", 0, 10_000_000),
    AMMETER("ammeter", 0, 0.001),
    OSCILLOSCOPE("oscilloscope", 0, 10_000_000),
    RESISTOR_BENCH("resistor_bench",new ResistorPhysics.Profile(1,100000,10,100,250,10,180,120,300,0.0004,"Nichrome")),
    RESISTOR_CERAMIC("resistor_ceramic",new ResistorPhysics.Profile(0.1,10000,10,1000,1000,100,900,260,650,0.0004,"Nichrome")),
    RESISTOR_INDUSTRIAL("resistor_industrial",new ResistorPhysics.Profile(0.1,10000,10,10000,3600,300,12000,150,400,0.0004,"Nichrome")),
    RESISTOR_BRAKING("resistor_braking",new ResistorPhysics.Profile(0.01,1000,1,100000,15000,1000,55000,350,750,0.00015,"FeCrAl")),
    RESISTOR_BANK("resistor_bank_module",new ResistorPhysics.Profile(0.1,100000,100,500000,36000,2400,180000,300,850,0.00015,"FeCrAl"));
    public final String id;
    public final double defaultValue, defaultResistance;
    public final ResistorPhysics.Profile resistor;
    LabKind(String id, double value, double resistance) {
        this.id=id; this.defaultValue=value; this.defaultResistance=resistance;this.resistor=null;
    }
    LabKind(String id,ResistorPhysics.Profile p){this.id=id;this.defaultValue=0;this.defaultResistance=p.defaultOhms();this.resistor=p;}
    public boolean leadBattery(){return id.startsWith("lead_battery_");}
    public boolean battery(){return this==BATTERY_TEST||leadBattery();}
    public boolean resistive(){return resistor!=null;}
    public boolean meter(){return this==MULTIMETER||this==AMMETER||this==OSCILLOSCOPE;}
    public boolean passive() { return this==CAPACITOR || this==REACTOR; }
}
