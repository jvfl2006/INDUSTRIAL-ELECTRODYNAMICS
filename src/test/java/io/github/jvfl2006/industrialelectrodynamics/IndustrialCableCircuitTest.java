package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile;
import io.github.jvfl2006.industrialelectrodynamics.physics.ContactPhysics;
import io.github.jvfl2006.industrialelectrodynamics.physics.ExposureProfile;
import org.junit.jupiter.api.Test;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.ElectricWire;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.ElectricalNetwork;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.FloatingNode;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.VoltageSourceCoupling;
import static org.junit.jupiter.api.Assertions.*;

/** Solver-level integration: real PG MNA, IED cable and contact parameters.
 * Not a Forge world/entity lifecycle test. */
class IndustrialCableCircuitTest {
    private static final double EPS=1e-5;
    private static final CableProfile CU=CableProfile.IED_COPPER_2_5;
    private static final CableProfile AL=CableProfile.IED_ALUMINIUM_240;
    private static final class Circuit {
        final ElectricalNetwork n=new ElectricalNetwork(true);
        final FloatingNode positive=node(),negative=node();
        final VoltageSourceCoupling source=new VoltageSourceCoupling(positive,negative,0,0);
        Circuit(double v){n.addNode(source);source.setVoltage(v);}
        FloatingNode node(){var a=new FloatingNode();n.addNode(a);return a;}
        ElectricWire wire(double r,FloatingNode a,FloatingNode b){var w=new ElectricWire(r,a,b);n.addWire(w);return w;}
        void start(){n.warmUp(-1);solve();}
        void solve(){n.calculate(1);assertTrue(n.isConverged());}
    }
    private static double amps(ElectricWire w){return Math.abs(w.current());}
    private static double watts(ElectricWire w){return w.current()*w.current()*w.getResistance();}

    @Test void everyCableCarriesLoadWithOhmicDropAndEnergyBalance(){
        for(var p:CableProfile.values()){
            var c=new Circuit(24);var supply=c.node();var loadIn=c.node();var loadOut=c.node();
            var sourceR=c.wire(.5,c.positive,supply);
            double r=p.resistance(20,20);
            var outgoing=c.wire(r,supply,loadIn);var load=c.wire(2,loadIn,loadOut);var ret=c.wire(r,loadOut,c.negative);
            c.start();double i=24/(.5+2+2*r);
            assertEquals(i,amps(outgoing),EPS,p.id);assertEquals(i,amps(ret),EPS,p.id);
            assertEquals(i*r,Math.abs(outgoing.potentialDifference()),EPS,p.id);
            assertEquals(24*i,watts(sourceR)+watts(outgoing)+watts(load)+watts(ret),.001,p.id);
        }
    }
    @Test void parallelCablesDivideCurrentByConductance(){
        var c=new Circuit(48);var a=c.node();var supply=c.wire(1,c.positive,a);
        var x=c.wire(CU.resistance(20,20),a,c.negative);var y=c.wire(AL.resistance(20,20),a,c.negative);
        c.start();assertEquals(amps(x)+amps(y),amps(supply),EPS);
        assertEquals(y.getResistance()/x.getResistance(),amps(x)/amps(y),EPS);
        assertEquals(Math.abs(x.potentialDifference()),Math.abs(y.potentialDifference()),EPS);
    }
    @Test void warmingOneSegmentChangesCurrentThroughWholeCircuit(){
        var c=new Circuit(24);var a=c.node();var b=c.node();
        var hot=c.wire(CU.resistance(20,20),c.positive,a);var cold=c.wire(AL.resistance(20,20),a,b);var load=c.wire(.5,b,c.negative);
        c.start();double before=amps(hot),fixed=cold.getResistance();
        hot.setResistance(CU.resistance(20,90));c.solve();
        assertTrue(amps(hot)<before);assertEquals(fixed,cold.getResistance(),0);
        assertEquals(24/(hot.getResistance()+fixed+.5),amps(load),EPS);
        assertEquals(amps(load),amps(hot),EPS);
    }
    @Test void acInstantaneousSamplesFollowOhmsLawAndRms(){
        var c=new Circuit(0);var a=c.node();var cable=c.wire(CU.resistance(20,20),c.positive,a);var load=c.wire(2,a,c.negative);
        c.start();double sumI2=0,sumP=0;int samples=64;
        for(int k=0;k<samples;k++){
            double v=24*Math.sqrt(2)*Math.sin(2*Math.PI*k/samples);
            c.source.setVoltage(v);c.solve();
            assertEquals(Math.abs(v)/(2+cable.getResistance()),amps(cable),EPS);
            sumI2+=cable.current()*cable.current();sumP+=watts(cable);
        }
        double rms=24/(2+cable.getResistance());
        assertEquals(rms,Math.sqrt(sumI2/samples),EPS);
        assertEquals(rms*rms*cable.getResistance(),sumP/samples,EPS);
    }
    @Test void groundedContactAddsRealLoadAndConservesCurrent(){
        var c=new Circuit(100);var bus=c.node();
        var cable=c.wire(CU.resistance(10,20),c.positive,bus);var load=c.wire(100,bus,c.negative);
        var earth=c.wire(2,c.negative,null);c.start();double before=amps(cable);var body=c.node();
        var gear=new ExposureProfile.Gear(0,0,0,0,false);
        var path=ContactPhysics.Path.HAND_GROUND;
        var touch=c.wire(ExposureProfile.resistance(gear,false,path,1),bus,body);
        var returnPath=c.wire(ExposureProfile.resistance(gear,true,path,1),body,null);
        c.start();
        assertTrue(amps(touch)>0);assertTrue(amps(cable)>before);
        assertEquals(amps(touch),amps(returnPath),EPS);
        assertEquals(amps(touch),amps(earth),EPS);
        assertEquals(amps(load)+amps(touch),amps(cable),EPS);
        assertEquals(100*amps(cable),watts(cable)+watts(load)+watts(touch)+watts(returnPath)+watts(earth),.001);
    }
    @Test void singleContactOnIdealFloatingSourceHasNoClosedReturn(){
        var c=new Circuit(100);var bus=c.node();var body=c.node();
        var cable=c.wire(CU.resistance(10,20),c.positive,bus);c.wire(100,bus,c.negative);
        var touch=c.wire(1000,bus,body);c.wire(1000,body,null);
        c.start();assertEquals(0,amps(touch),EPS);assertTrue(amps(cable)>0);
    }
    @Test void twoPolesCloseContactWithoutEarthAndGearReducesCurrent(){
        var c=new Circuit(100);var bus=c.node();var body=c.node();
        var cable=c.wire(CU.resistance(10,20),c.positive,bus);
        var path=ContactPhysics.Path.HAND_HAND;
        var bare=new ExposureProfile.Gear(0,0,0,0,false);
        var gloves=new ExposureProfile.Gear(.95,0,0,0,false);
        double r=ExposureProfile.resistance(bare,false,path,1);
        var x=c.wire(r,bus,body);var y=c.wire(r,body,c.negative);c.start();
        double before=amps(x);assertTrue(before>0);assertEquals(before,amps(y),EPS);
        assertEquals(before,amps(cable),EPS);
        x.setResistance(ExposureProfile.resistance(gloves,false,path,1));
        y.setResistance(ExposureProfile.resistance(gloves,false,path,1));c.solve();
        assertTrue(amps(x)<before);assertEquals(amps(x),amps(y),EPS);
    }
}
