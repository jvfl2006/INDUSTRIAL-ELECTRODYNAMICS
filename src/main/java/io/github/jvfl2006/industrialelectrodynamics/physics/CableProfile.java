package io.github.jvfl2006.industrialelectrodynamics.physics;

/** Electrical conductor data, one block = one metre. Ampacity is a gameplay
 * nominal reference, not an installation-code rating. No skin/proximity model. */
public enum CableProfile {
    IED_COPPER_2_5("ied_copper_2_5", Material.COPPER, 2.5, 25, 24, false, 175),
    IED_COPPER_16_INSULATED("ied_copper_16_insulated", Material.COPPER, 16, 76, 32, true, 90),
    IED_COPPER_16_BARE("ied_copper_16_bare", Material.COPPER, 16, 76, 32, false, 175),
    IED_COPPER_70("ied_copper_70", Material.COPPER, 70, 240, 48, false, 175),
    IED_ALUMINIUM_240("ied_aluminium_240", Material.ALUMINIUM, 240, 450, 96, false, 175),
    // Original compatibility items use paid-item resistance and heat mass, not
    // inferred cross sections. Their coefficients are the original JSON values.
    LEGACY_OVERHEAD_ALUMINIUM("overhead_aluminium", Material.ALUMINIUM,1000,96,false,.00024,6),
    LEGACY_HEAVY_COPPER("heavy_copper_cable", Material.COPPER,1400,48,false,.00018,8),
    LEGACY_CONTROL_CABLE("insulated_control_cable", Material.COPPER,35,32,true,.0035,2),
    // Appended to preserve the identity of existing cable profiles.
    IED_COPPER_70_INSULATED("ied_copper_70_insulated", Material.COPPER,70,240,48,true,90);
    public enum Material {
        COPPER(1.724e-8, .00393, 8960, 385),
        ALUMINIUM(2.82e-8, .00403, 2700, 900);
        public final double resistivity, alpha, density, specificHeat;
        Material(double rho,double alpha,double density,double cp) {
            this.resistivity=rho;this.alpha=alpha;this.density=density;this.specificHeat=cp;
        }
        public double resistanceFactor(double celsius){
            if(!Double.isFinite(celsius))throw new IllegalArgumentException("temperature");
            return Math.max(.1,1+alpha*(Math.max(-100,Math.min(1000,celsius))-20));
        }
    }
    public final String id;
    public final Material material;
    public final double areaMm2, nominalAmps, maxSpan, insulationTemperature;
    public final boolean insulated;
    public final double legacyResistancePerItem,legacyMassPerItem;
    public boolean legacy(){return legacyResistancePerItem>0;}
    CableProfile(String id,Material material,double area,double amps,double span,boolean insulated,double insulationTemperature) {
        this.id=id;this.material=material;this.areaMm2=area;this.nominalAmps=amps;this.maxSpan=span;
        this.insulated=insulated;this.insulationTemperature=insulationTemperature;
        legacyResistancePerItem=0;legacyMassPerItem=0;
    }
    CableProfile(String id,Material material,double amps,double span,boolean insulated,double resistancePerItem,double massPerItem){
        this.id=id;this.material=material;areaMm2=0;nominalAmps=amps;maxSpan=span;this.insulated=insulated;insulationTemperature=175;
        legacyResistancePerItem=resistancePerItem;legacyMassPerItem=massPerItem;
    }
    public double paidResistance(int items){
        if(!legacy()||items<=0)throw new IllegalArgumentException("legacy paid resistance");
        return (float)legacyResistancePerItem*items;
    }
    public double resistance(double metres,double celsius) {
        if(!Double.isFinite(metres)||metres<=0||!Double.isFinite(celsius))throw new IllegalArgumentException("Cable geometry or temperature");
        if(legacy())return legacyResistancePerItem*metres*.5;
        return material.resistivity*metres/(areaMm2*1e-6)*material.resistanceFactor(celsius);
    }
    public double thermalCapacity(double metres) {
        if(!Double.isFinite(metres)||metres<=0)throw new IllegalArgumentException("Cable length");
        if(legacy())return legacyMassPerItem*metres*.5;
        return material.density*areaMm2*1e-6*metres*material.specificHeat;
    }
    public double loss(double metres,double celsius,double rmsAmps) {
        return rmsAmps*rmsAmps*resistance(metres,celsius);
    }
    public double sagLength(double horizontal,double vertical,double horizontalCoeff,double verticalCoeff) {
        return horizontal==0?Math.abs(vertical):Math.sqrt(horizontal*horizontal*horizontalCoeff+vertical*vertical*verticalCoeff);
    }
}
