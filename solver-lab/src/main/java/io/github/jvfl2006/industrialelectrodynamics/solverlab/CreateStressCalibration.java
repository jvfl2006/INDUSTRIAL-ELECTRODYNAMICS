package io.github.jvfl2006.industrialelectrodynamics.solverlab;

/** Compatibility convention only, not a Create physical unit or a native mechanical constant. */
public final class CreateStressCalibration {
    private CreateStressCalibration() {}
    // Preserve the earlier bridge's nominal torque limit while separating capacity from demand.
    public static final double NM_PER_IMPACT = Math.PI / 2.0;
    public static double impactForTorque(double torqueNm) {
        return Math.abs(torqueNm) / NM_PER_IMPACT;
    }
    public static double torqueForImpact(double impact) {
        return Math.max(0, impact) * NM_PER_IMPACT;
    }
    public static double stressForTorque(double torqueNm, double rpm) {
        return impactForTorque(torqueNm) * Math.abs(rpm);
    }
    public static double wattsPerStressUnit() {
        return NM_PER_IMPACT * RotationalDynamics.RAD_PER_RPM;
    }
    /** Adjustable SI convention; Create itself has no physical torque unit. */
    public static final double DEFAULT_INDUSTRIAL_SCALE=156;
    public static double impactForTorque(double torqueNm,double scale){return impactForTorque(torqueNm)/checkedScale(scale);}
    public static double torqueForImpact(double impact,double scale){return torqueForImpact(impact)*checkedScale(scale);}
    public static double availableTorque(double capacitySU,double demandSU,double ownImpact,double rpm,double scale){
        return availableTorque(capacitySU,demandSU,ownImpact,rpm)*checkedScale(scale);
    }
    public static double wattsPerStressUnit(double scale){return wattsPerStressUnit()*checkedScale(scale);}
    private static double checkedScale(double scale){
        if(!Double.isFinite(scale)||scale<=0)throw new IllegalArgumentException("Invalid Create SI calibration");
        return scale;
    }
    /** Existing reservation is counted back once; no use of other machines' reserved SU. */
    public static double availableTorque(double capacitySU, double demandSU,
                                         double ownImpact, double rpm) {
        double speed = Math.abs(rpm);
        if (speed == 0 || !Double.isFinite(speed) || !Double.isFinite(capacitySU)
            || !Double.isFinite(demandSU) || !Double.isFinite(ownImpact)) return 0;
        double free = Math.max(0, capacitySU - demandSU + Math.max(0, ownImpact) * speed);
        return torqueForImpact(free / speed);
    }
}
