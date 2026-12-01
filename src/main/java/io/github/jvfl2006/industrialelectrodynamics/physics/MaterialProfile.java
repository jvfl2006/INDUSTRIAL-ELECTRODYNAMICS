package io.github.jvfl2006.industrialelectrodynamics.physics;
/** Dimensionless gameplay profiles. Do not interpret as measured material
 * resistivity, dielectric strength, temperature limit or real safety data. */
public enum MaterialProfile {
 HIGH_METAL(true,1,.85), METAL(true,.83,1), RESISTIVE(true,.55,1.4),
 DIELECTRIC(false,0,1), COATED(false,0,1), SEMICONDUCTOR(false,0,1), UNKNOWN(false,0,1);
 public final boolean exposed;public final double coupling,leakage;
 MaterialProfile(boolean exposed,double coupling,double leakage){this.exposed=exposed;this.coupling=coupling;this.leakage=leakage;}
}
