package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.GridProtection;
import io.github.jvfl2006.industrialelectrodynamics.physics.InsulationPhysics;

/** Fictional terminal surface categories and insulation envelopes for the game.
 * This is not an engineering discharge clearance calculation. */
final class CoronaEnvelope {
    private CoronaEnvelope(){}
    static double envelope(GridKind kind){
        double surface=kind.airSwitch?1:kind.compactConnector()?1.5:kind.bus()?1.25:1.35;
        return kind.electricalClass.withstandPeak*surface;
    }
    static double resistance(GridKind kind,double potential,boolean wet,double wear){
        if(!kind.exposed()||!Double.isFinite(potential))return GridProtection.OPEN_R;
        return InsulationPhysics.coronaResistance(potential,envelope(kind),wet,wear);
    }
}
