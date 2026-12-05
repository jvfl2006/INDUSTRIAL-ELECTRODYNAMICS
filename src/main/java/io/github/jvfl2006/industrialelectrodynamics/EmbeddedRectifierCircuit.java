package io.github.jvfl2006.industrialelectrodynamics;

// Embedded backend port of RectifierCircuit; physics and callbacks unchanged.

import io.github.jvfl2006.industrialelectrodynamics.physics.PowerDiode;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.IElectricNode;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;

/** Shared topology for the four-diode and six-diode converter assemblies.
 * All terminals remain actual electrical nodes. No AC neutral is required,
 * and neither DC rail is implicitly connected to ground.
 */
final class EmbeddedRectifierCircuit {
    private EmbeddedRectifierCircuit(){}
    static final PowerDiode INDUSTRIAL_DIODE=new PowerDiode(.8,.05,1e-8);
    static List<EmbeddedPowerDiodeWire> bridge(PowerDiode model,IElectricNode positive,IElectricNode negative,IElectricNode... ac) {
        if(ac==null||(ac.length!=2&&ac.length!=3))
            throw new IllegalArgumentException("Expected two or three AC terminals");
        var nodes=new IdentityHashMap<IElectricNode,Boolean>();
        if(positive==null||negative==null||positive==negative)
            throw new IllegalArgumentException("Distinct DC rails required");
        nodes.put(positive,true);nodes.put(negative,true);
        for(var phase:ac)if(phase==null||nodes.put(phase,true)!=null)
            throw new IllegalArgumentException("Distinct bridge terminals required");
        var diodes=new ArrayList<EmbeddedPowerDiodeWire>(2*ac.length);
        for(var phase:ac){
            diodes.add(new EmbeddedPowerDiodeWire(model,phase,positive));
            diodes.add(new EmbeddedPowerDiodeWire(model,negative,phase));
        }
        return List.copyOf(diodes);
    }
}
