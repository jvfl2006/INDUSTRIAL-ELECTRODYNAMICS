package io.github.jvfl2006.industrialelectrodynamics.physics;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HotPathWorkspaceTest {
    @Test void diodeCurrentMatchesTangentIncludingKnee(){
        var diode=new PowerDiode(.7,.04,1e-8);
        for(double v:new double[]{-100,-0.0,0,.7,Math.nextUp(.7),1,100}){
            assertEquals(Double.doubleToLongBits(diode.tangent(v).current(v)),Double.doubleToLongBits(diode.current(v)));
        }
        assertThrows(IllegalArgumentException.class,()->diode.current(Double.NaN));
    }
    @Test void magneticWorkspaceMatchesImmutableCompanionAndRejectsInvalidUpdate(){
        var core=new CoreMagnetics(2,1,.2);
        var workspace=new CoreMagnetics.CompanionWorkspace();
        for(double theta:new double[]{.5,1})for(double v:new double[]{-100,-10,0,10,100}){
            var reference=core.companion(.9,0,v,.05,theta,.01);
            core.companionInto(.9,0,v,.05,theta,.01,workspace);
            assertEquals(reference.flux(),workspace.flux(),0);
            assertEquals(reference.current(),workspace.current(),0);
            assertEquals(reference.conductance(),workspace.conductance(),0);
            assertEquals(reference.intercept(),workspace.intercept(),0);
            assertEquals(reference.inductance(),workspace.inductance(),0);
        }
        double accepted=workspace.flux();
        assertThrows(ArithmeticException.class,()->core.companionInto(.9,0,Double.NaN,.05,.5,.01,workspace));
        assertEquals(accepted,workspace.flux(),0);
    }
}
