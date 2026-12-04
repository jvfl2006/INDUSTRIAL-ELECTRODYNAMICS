package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import io.github.jvfl2006.industrialelectrodynamics.persistence.*;
import net.minecraft.nbt.CompoundTag;
import java.util.UUID;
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

    @Test void savedDetachedSourceRestoresIntoNewNativeCircuit() {
        for(boolean ac:new boolean[]{false,true}){
            var continuous=new Circuit(2000,ac);
            for(int tick=0;tick<4;tick++)continuous.tick(tick);
            var snap=continuous.source.snapshot();var cfg=snap.settings();
            var state=new CompoundTag();var c=new CompoundTag();
            c.putBoolean("Enabled",cfg.enabled());c.putBoolean("Tripped",snap.tripped());
            c.putDouble("DC",cfg.dc());c.putDouble("RMS",cfg.rms());c.putDouble("Hz",cfg.hz());
            c.putDouble("Phase",cfg.phaseDegrees());c.putDouble("Resistance",cfg.resistance());c.putDouble("TripAmps",cfg.tripAmps());
            c.putDouble("Angle",snap.angle());c.putDouble("DeliveredJ",snap.deliveredJ());c.putDouble("InternalLossJ",snap.internalLossJ());
            state.put("IEDSource",c);var token=UUID.randomUUID();
            var catalog=new ComponentCatalog("minecraft:overworld");
            var entry=catalog.place(42,"source",2,PersistentGridRuntime.encode(token,state,true));
            var saved=ComponentCatalogNbt.write(catalog.snapshot());
            var fresh=ComponentCatalogNbt.read("minecraft:overworld",saved);
            var record=PersistentGridRuntime.decode(fresh.find(entry.id()).orElseThrow().state());
            assertEquals(token,record.getUUID("Token"));assertTrue(record.getBoolean("Detached"));
            var detached=(PersistentGridDevice.Source)PersistentGridDevice.create("source",record.getCompound("State"));
            assertEquals(snap,detached.model.snapshot());
            // No loaded source object from the old network is reused.
            var newNetwork=new ElectricalNetwork(true);
            var a=new FloatingNode();var b=new FloatingNode();newNetwork.addNode(a);newNetwork.addNode(b);
            var load=new Cable(100,a,b);newNetwork.addWire(load);
            detached.bind(newNetwork,a,b);newNetwork.warmUp(-1);
            newNetwork.calculate(128);assertTrue(newNetwork.isConverged());
            assertTrue(detached.model.snapshot().deliveredJ()>snap.deliveredJ());
            assertTrue(load.joules>0);
            detached.unbind();
        }
    }

    @Test void detachedGroundReferenceSuppliesDynamicEarthReturnButFloatingDoesNot(){
        for(boolean ac:new boolean[]{false,true})for(boolean grounded:new boolean[]{false,true}){
            var state=new CompoundTag();var c=new CompoundTag();
            c.putBoolean("Enabled",true);c.putBoolean("EarthReference",grounded);c.putDouble("EarthQuality",.6);
            c.putDouble("DC",ac?0:240);c.putDouble("RMS",ac?240:0);c.putDouble("Hz",ac?60:0);
            c.putDouble("Phase",0);c.putDouble("Resistance",.1);c.putDouble("TripAmps",100);
            state.put("IEDSource",c);
            var source=(PersistentGridDevice.Source)PersistentGridDevice.create("source",state);
            var network=new ElectricalNetwork(true);
            var a=new FloatingNode();var b=new FloatingNode();var far=new FloatingNode();
            network.addNode(a);network.addNode(b);network.addNode(far);
            var line=new Cable(.2,a,far);network.addWire(line);
            source.bind(network,a,b);network.warmUp(-1);network.calculate(128);
            // Late attachment: a generic resistive earth-return load (not a biological model).
            var contact=new Cable(1000,far,null);network.addWire(contact);
            network.warmUp(-1);network.calculate(128);
            // Exclude topology-change and warm-up transients from steady-state energy.
            contact.joules=0;
            network.calculate(128);assertTrue(network.isConverged());
            if(grounded)assertTrue(contact.joules>1,"grounded detached source must supply late earth load: "+contact.joules);
            else assertTrue(contact.joules<.001,"floating source must not supply sustained earth load: "+contact.joules+" J, V="+contact.potentialDifference()+", I="+contact.current()+", source earth R="+source.earthResistance);
            var restored=(PersistentGridDevice.Source)PersistentGridDevice.create("source",source.snapshot());
            assertEquals(source.earthResistance,restored.earthResistance,0);
            contact.remove();source.unbind();assertNull(source.wire);
        }
        assertEquals(GridProtection.OPEN_R,SourceEarthReference.resistance(true,SourceEarthReference.quality(new CompoundTag())),0);
    }
}
