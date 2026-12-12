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
    CELL_LI_ION_COMPACT("cell_battery_li_ion_compact",0,0.01),
    CELL_LI_ION_COMMERCIAL("cell_battery_li_ion_commercial",0,0.01),
    CELL_LI_ION_INDUSTRIAL("cell_battery_li_ion_industrial",0,0.01),
    CELL_LI_ION_STATIONARY("cell_battery_li_ion_stationary",0,0.01),
    CELL_LI_ION_HIGH_CAPACITY("cell_battery_li_ion_high_capacity",0,0.01),
    CELL_LI_ION_CENTRAL("cell_battery_li_ion_central",0,0.01),
    CELL_NMC_COMPACT("cell_battery_nmc_compact",0,0.01),
    CELL_NMC_COMMERCIAL("cell_battery_nmc_commercial",0,0.01),
    CELL_NMC_INDUSTRIAL("cell_battery_nmc_industrial",0,0.01),
    CELL_NMC_STATIONARY("cell_battery_nmc_stationary",0,0.01),
    CELL_NMC_HIGH_CAPACITY("cell_battery_nmc_high_capacity",0,0.01),
    CELL_NMC_CENTRAL("cell_battery_nmc_central",0,0.01),
    CELL_LFP_COMPACT("cell_battery_lfp_compact",0,0.01),
    CELL_LFP_COMMERCIAL("cell_battery_lfp_commercial",0,0.01),
    CELL_LFP_INDUSTRIAL("cell_battery_lfp_industrial",0,0.01),
    CELL_LFP_STATIONARY("cell_battery_lfp_stationary",0,0.01),
    CELL_LFP_HIGH_CAPACITY("cell_battery_lfp_high_capacity",0,0.01),
    CELL_LFP_CENTRAL("cell_battery_lfp_central",0,0.01),
    CELL_LTO_COMPACT("cell_battery_lto_compact",0,0.01),
    CELL_LTO_COMMERCIAL("cell_battery_lto_commercial",0,0.01),
    CELL_LTO_INDUSTRIAL("cell_battery_lto_industrial",0,0.01),
    CELL_LTO_STATIONARY("cell_battery_lto_stationary",0,0.01),
    CELL_LTO_HIGH_CAPACITY("cell_battery_lto_high_capacity",0,0.01),
    CELL_LTO_CENTRAL("cell_battery_lto_central",0,0.01),
    CELL_NICD_COMPACT("cell_battery_nicd_compact",0,0.01),
    CELL_NICD_COMMERCIAL("cell_battery_nicd_commercial",0,0.01),
    CELL_NICD_INDUSTRIAL("cell_battery_nicd_industrial",0,0.01),
    CELL_NICD_STATIONARY("cell_battery_nicd_stationary",0,0.01),
    CELL_NICD_HIGH_CAPACITY("cell_battery_nicd_high_capacity",0,0.01),
    CELL_NICD_CENTRAL("cell_battery_nicd_central",0,0.01),
    CELL_NIMH_COMPACT("cell_battery_nimh_compact",0,0.01),
    CELL_NIMH_COMMERCIAL("cell_battery_nimh_commercial",0,0.01),
    CELL_NIMH_INDUSTRIAL("cell_battery_nimh_industrial",0,0.01),
    CELL_NIMH_STATIONARY("cell_battery_nimh_stationary",0,0.01),
    CELL_NIMH_HIGH_CAPACITY("cell_battery_nimh_high_capacity",0,0.01),
    CELL_NIMH_CENTRAL("cell_battery_nimh_central",0,0.01),
    CELL_SODIUM_ION_COMPACT("cell_battery_sodium_ion_compact",0,0.01),
    CELL_SODIUM_ION_COMMERCIAL("cell_battery_sodium_ion_commercial",0,0.01),
    CELL_SODIUM_ION_INDUSTRIAL("cell_battery_sodium_ion_industrial",0,0.01),
    CELL_SODIUM_ION_STATIONARY("cell_battery_sodium_ion_stationary",0,0.01),
    CELL_SODIUM_ION_HIGH_CAPACITY("cell_battery_sodium_ion_high_capacity",0,0.01),
    CELL_SODIUM_ION_CENTRAL("cell_battery_sodium_ion_central",0,0.01),
    CAPACITOR("industrial_capacitor", 0.0001, 0.05),
    REACTOR("industrial_reactor", 0.1, 0.05),
    EXPERIMENTAL_RECORDER("experimental_voltage_recorder",100_000_000,1e12),
    QUALITY_RECORDER("industrial_quality_recorder",1000,10_000_000),
    MULTIMETER("multimeter", 0, 10_000_000),
    AMMETER("ammeter", 0, 0.001),
    OSCILLOSCOPE("oscilloscope", 0, 10_000_000),
    RESISTOR_BENCH("resistor_bench",new ResistorPhysics.Profile(1,100000,10,100,250,10,180,120,300,0.0004,"Nichrome")),
    RESISTOR_CERAMIC("resistor_ceramic",new ResistorPhysics.Profile(0.1,10000,10,1000,1000,100,900,260,650,0.0004,"Nichrome")),
    RESISTOR_INDUSTRIAL("resistor_industrial",new ResistorPhysics.Profile(0.1,10000,10,10000,3600,300,12000,150,400,0.0004,"Nichrome")),
    RESISTOR_BRAKING("resistor_braking",new ResistorPhysics.Profile(0.01,1000,1,100000,15000,1000,55000,350,750,0.00015,"FeCrAl")),
    RESISTOR_BANK("resistor_bank_module",new ResistorPhysics.Profile(0.1,100000,100,500000,36000,2400,180000,300,850,0.00015,"FeCrAl")),
    URBAN_STREET_LED("urban_street_led",UrbanLighting.load(220,600)),
    URBAN_STREET_SODIUM("urban_street_sodium",UrbanLighting.load(220,1000)),
    URBAN_FLOODLIGHT("urban_floodlight",UrbanLighting.load(220,3000)),
    URBAN_HIGH_BAY("urban_high_bay",UrbanLighting.load(220,1500)),
    URBAN_CEILING_LED("urban_ceiling_led",UrbanLighting.load(220,60)),
    URBAN_TUBE_LIGHT("urban_tube_light",UrbanLighting.load(220,180));
    public final String id;
    public final double defaultValue, defaultResistance;
    public final ResistorPhysics.Profile resistor;
    LabKind(String id, double value, double resistance) {
        this.id=id; this.defaultValue=value; this.defaultResistance=resistance;this.resistor=null;
    }
    LabKind(String id,ResistorPhysics.Profile p){this.id=id;this.defaultValue=0;this.defaultResistance=p.defaultOhms();this.resistor=p;}
    public boolean leadBattery(){return id.startsWith("lead_battery_");}
    public boolean cellBattery(){return id.startsWith("cell_battery_");}
    public boolean constructedBattery(){return leadBattery()||cellBattery();}
    public io.github.jvfl2006.industrialelectrodynamics.battery.BatteryChemistry cellChemistry(){
        if(!cellBattery())throw new IllegalStateException("Not a manufactured cell pack");
        for(var c:io.github.jvfl2006.industrialelectrodynamics.battery.BatteryChemistry.values())
            if(id.startsWith("cell_battery_"+c.name().toLowerCase(java.util.Locale.ROOT)+"_"))return c;
        throw new IllegalStateException("Missing chemistry");
    }
    public io.github.jvfl2006.industrialelectrodynamics.battery.LeadAcidDesign.Case cellEnclosure(){
        if(!cellBattery())throw new IllegalStateException("Not a manufactured cell pack");
        String prefix="cell_battery_"+cellChemistry().name().toLowerCase(java.util.Locale.ROOT)+"_";
        return io.github.jvfl2006.industrialelectrodynamics.battery.LeadAcidDesign.Case.valueOf(id.substring(prefix.length()).toUpperCase(java.util.Locale.ROOT));
    }
    public boolean battery(){return this==BATTERY_TEST||constructedBattery();}
    public boolean luminaire(){return id.startsWith("urban_");}
    public boolean resistive(){return resistor!=null;}
    public boolean recorder(){return this==EXPERIMENTAL_RECORDER||this==QUALITY_RECORDER;}
    public boolean meter(){return recorder()||this==MULTIMETER||this==AMMETER||this==OSCILLOSCOPE;}
    public boolean passive() { return this==CAPACITOR || this==REACTOR; }
}
