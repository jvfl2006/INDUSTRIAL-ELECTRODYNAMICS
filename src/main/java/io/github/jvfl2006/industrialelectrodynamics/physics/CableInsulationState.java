package io.github.jvfl2006.industrialelectrodynamics.physics;

/** Backend-independent, irreversible insulation failure of an installed cable. */
public final class CableInsulationState {
    private CableInsulationState(){}
    public static boolean failedAfterHeating(CableProfile profile,boolean previouslyFailed,double temperature){
        return !profile.legacy()&&profile.insulated&&(previouslyFailed||(Double.isFinite(temperature)&&temperature>=profile.insulationTemperature));
    }
}
