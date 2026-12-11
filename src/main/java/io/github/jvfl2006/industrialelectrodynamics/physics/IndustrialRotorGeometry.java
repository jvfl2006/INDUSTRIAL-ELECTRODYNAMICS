package io.github.jvfl2006.industrialelectrodynamics.physics;

/** First metric calibration of rotating material only. The 1 m and 3 m
 * diameters and 1 m axial length correspond to the two game rotor sizes.
 * Packing, density and bore are engineering estimates, not measured meshes.
 * Stationary field windings and housings are deliberately excluded. */
public final class IndustrialRotorGeometry {
    public static final double METAL_DENSITY=8050, PACKING=.60, BORE_RATIO=.20, LENGTH_METERS=1;
    public static final double SMALL_DIAMETER=1, LARGE_DIAMETER=3;
    private IndustrialRotorGeometry(){}
    public static double massKg(double diameter){
        if(!Double.isFinite(diameter)||diameter<=0)throw new IllegalArgumentException("invalid rotor diameter");
        double r=diameter/2,bore=r*BORE_RATIO;
        return METAL_DENSITY*PACKING*Math.PI*(r*r-bore*bore)*LENGTH_METERS;
    }
    public static double inertiaKgM2(double diameter){
        double r=diameter/2,bore=r*BORE_RATIO;
        return .5*massKg(diameter)*(r*r+bore*bore);
    }
    public static float segmentInertia(boolean large){
        return (float)inertiaKgM2(large?LARGE_DIAMETER:SMALL_DIAMETER);
    }
}
