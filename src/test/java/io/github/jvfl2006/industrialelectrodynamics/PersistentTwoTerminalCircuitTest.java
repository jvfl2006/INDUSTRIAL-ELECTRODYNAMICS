package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import org.junit.jupiter.api.Test;
import org.patryk3211.powergrid.electricity.sim.ElectricalNetwork;
import org.patryk3211.powergrid.electricity.sim.node.FloatingNode;
import org.patryk3211.powergrid.electricity.sim.node.IElectricNode;
import org.patryk3211.powergrid.electricity.sim.solver.IOuterHook;
import static org.junit.jupiter.api.Assertions.*;

/** Real native MNA with production source/resistor branches and explicit solver-only handoff.
 * Length is represented by actual conductor resistance, NOT by a loaded Minecraft world.
 */
final class PersistentTwoTerminalCircuitTest {
    private static final ResistorPhysics.Profile PROFILE = new ResistorPhysics.Profile(
        1, 1000, 100, 10000, 1000, 100, 10000, 100, 500, .004, "integration");
    private static final class Cable extends MonitoredResistance implements IOuterHook {
        double joules;
        Cable(double r, IElectricNode a, IElectricNode b){super(r,a,b);}
        @Override public void postUpperSolve(){
            if(getNetwork()!=null&&isConverged())
                joules+=Math.max(0,potentialDifference()*current()*getNetwork().getDeltaTime());
        }
    }
    private static final class Circuit {
        final ElectricalNetwork network=new ElectricalNetwork(true);
        final FloatingNode positive=node(), negative=node(), loadA=node(), loadB=node();
        final PersistentSourceModel source=new PersistentSourceModel();
        final PersistentResistorModel resistor=new PersistentResistorModel(PROFILE);
        final Cable outgoing, returning;
        PersistentSourceCoupling supply;
        PersistentResistorBranch load;
        Circuit(int metres, boolean ac){
            source.configure(new SourceSettings(true,ac?0:240,ac?240:0,ac?60:0,30,.1,100));
            double r=CableProfile.IED_ALUMINIUM_240.resistance(metres,20);
            outgoing=new Cable(r,positive,loadA); returning=new Cable(r,loadB,negative);
            network.addWire(outgoing);network.addWire(returning);
            bind(); network.warmUp(-1);
        }
        FloatingNode node(){var n=new FloatingNode();network.addNode(n);return n;}
        void bind(){
            supply=new PersistentSourceCoupling(source,positive,negative);network.addNode(supply);
            load=new PersistentResistorBranch(resistor,loadA,loadB);network.addWire(load);
        }
        void handoff(){
            supply.remove();load.remove();
            assertNull(supply.getNetwork());assertNull(load.getNetwork());
            bind();
        }
        void tick(int tick){
            network.calculate(128);
            assertTrue(network.isConverged());
            resistor.endTick(tick);
        }
    }
    private static void equal(double expected,double actual){
        assertEquals(expected,actual,Math.max(1e-5,Math.abs(expected)*1e-4));
    }
    @Test void acAndDcAtTwoTenAndFiftyKilometresWithNativeBranchRebind(){
        for(int length:new int[]{2000,10000,50000})for(boolean ac:new boolean[]{false,true}){
            var continuous=new Circuit(length,ac);var rebound=new Circuit(length,ac);
            double start=continuous.source.snapshot().deliveredJ();
            double startLoad=continuous.resistor.heat().energy();
            double startCable=continuous.outgoing.joules+continuous.returning.joules;
            for(int tick=0;tick<8;tick++){
                if(tick>0)rebound.handoff();
                continuous.tick(tick);rebound.tick(tick);
                equal(continuous.outgoing.current(),rebound.outgoing.current());
                assertEquals(continuous.source.snapshot().angle(),rebound.source.snapshot().angle(),1e-9);
                equal(continuous.source.snapshot().deliveredJ(),rebound.source.snapshot().deliveredJ());
                equal(continuous.resistor.heat().celsius(),rebound.resistor.heat().celsius());
                equal(continuous.resistor.heat().energy(),rebound.resistor.heat().energy());
            }
            double delivered=continuous.source.snapshot().deliveredJ()-start;
            double loadEnergy=continuous.resistor.heat().energy()-startLoad;
            double cableEnergy=continuous.outgoing.joules+continuous.returning.joules-startCable;
            assertTrue(delivered>0&&loadEnergy>0&&cableEnergy>0);
            equal(delivered,loadEnergy+cableEnergy);
        }
    }
}
