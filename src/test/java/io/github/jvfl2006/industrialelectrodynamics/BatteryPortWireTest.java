package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.battery.BatteryChemistry;
import io.github.jvfl2006.industrialelectrodynamics.battery.BatteryPhysics;
import org.junit.jupiter.api.Test;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.ElectricalNetwork;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.ElectricWire;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.FloatingNode;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.VoltageSourceCoupling;
import static org.junit.jupiter.api.Assertions.*;

/** Exercise the actual Power Grid MNA adapter without instantiating Minecraft block entities. */
class BatteryPortWireTest {
    private static final class Host implements EmbeddedBatteryPortWire.Host {
        EmbeddedBatteryPortWire.Pack pack;
        EmbeddedBatteryPortWire.Pack pending;
        double v,i,seconds;int commits;
        Host(BatteryChemistry p,double soc){pack=new EmbeddedBatteryPortWire.Pack(p,BatteryPhysics.fresh(soc));}
        public EmbeddedBatteryPortWire.Pack beginBatteryStep(){return pending=pack;}
        public void cancelBatteryStep(EmbeddedBatteryPortWire.Pack expected){if(pending==expected)pending=null;}
        public boolean acceptBatteryStep(EmbeddedBatteryPortWire.Pack expected,BatteryPhysics.Step step,double v,double i){
            assertTrue(expected==pending&&expected==pack);
            var s=BatteryPhysics.advance(pack.profile(),step,v,i,25);
            pack=pack.withState(s);pending=null;this.v=v;this.i=i;seconds+=step.dt();commits++;return true;
        }
    }
    private static FloatingNode node(ElectricalNetwork n){var x=new FloatingNode();n.addNode(x);return x;}
    private static void solve(ElectricalNetwork n){n.calculate(1);assertTrue(n.isConverged());}
    @Test void fourChemistriesSupplyPassiveLoad(){
        for(var p:BatteryChemistry.values()){
            var n=new ElectricalNetwork(true);var a=node(n);var b=node(n);
            n.addWire(new ElectricWire(1,b,null));
            var host=new Host(p,.7);var port=new EmbeddedBatteryPortWire(host,a,b);
            n.addWire(port);n.addWire(new ElectricWire(1,a,b));n.warmUp(-1);
            for(int j=0;j<12;j++)solve(n);
            assertTrue(host.commits>0);assertTrue(host.i>0);assertEquals(host.v,host.i,1e-5);
            assertTrue(host.pack.state().soc()<.7);
            assertEquals(a.getVoltage()-b.getVoltage(),host.v,1e-5);
        }
    }
    @Test void constructedLeadShortAndRecoveryInNativeSolver(){
        var p=io.github.jvfl2006.industrialelectrodynamics.battery.LeadAcidDesign.defaults().calculate(
            io.github.jvfl2006.industrialelectrodynamics.battery.LeadAcidDesign.Case.COMPACT).profile();
        var n=new ElectricalNetwork(true);var a=node(n);var b=node(n);n.addWire(new ElectricWire(1,b,null));
        var h=new Host(BatteryChemistry.LEAD_AGM,.5);h.pack=new EmbeddedBatteryPortWire.Pack(p,BatteryPhysics.fresh(.5),false);
        n.addWire(new EmbeddedBatteryPortWire(h,a,b));var load=new ElectricWire(.0001,a,b);n.addWire(load);n.warmUp(-1);
        double start=BatteryPhysics.storedJ(p,h.pack.state());
        solve(n);assertTrue(h.i>p.pulse);assertEquals(h.v,h.i*.0001,.001);
        for(int j=0;j<1000&&h.seconds<.5;j++)solve(n);
        assertTrue(h.seconds>=.5);assertFalse(h.pack.state().failed());assertTrue(h.pack.state().celsius()>25);
        assertTrue(h.pack.state().soc()<.5);
        assertEquals(start-BatteryPhysics.storedJ(p,h.pack.state()),h.pack.state().terminalJ()+h.pack.state().heatJ(),.002);
        load.setResistance(10);solve(n);assertTrue(h.v>1);assertFalse(h.pack.state().failed());
    }
    @Test void isolatedPackIsPassiveWithoutPhysicalFailure(){
        var n=new ElectricalNetwork(true);var a=node(n);var b=node(n);n.addWire(new ElectricWire(1,b,null));
        var h=new Host(BatteryChemistry.LEAD_AGM,.5);h.pack=h.pack.withIsolation(true);
        n.addWire(new EmbeddedBatteryPortWire(h,a,b));n.addWire(new ElectricWire(10,a,b));n.warmUp(-1);solve(n);
        assertTrue(h.pack.isolated());assertFalse(h.pack.state().failed());assertEquals(0,h.v,1e-8);assertEquals(0,h.i,1e-8);
    }
    @Test void constructedBatteryReversedPolarity(){
        var d=io.github.jvfl2006.industrialelectrodynamics.battery.LeadAcidDesign.defaults();
        var p=d.calculate(io.github.jvfl2006.industrialelectrodynamics.battery.LeadAcidDesign.Case.COMPACT).profile();
        var n=new ElectricalNetwork(true);var a=node(n);var b=node(n);n.addWire(new ElectricWire(1,b,null));
        var h=new Host(BatteryChemistry.LEAD_AGM,.6);h.pack=new EmbeddedBatteryPortWire.Pack(p,BatteryPhysics.fresh(.6),true);
        n.addWire(new EmbeddedBatteryPortWire(h,a,b));n.addWire(new ElectricWire(2,a,b));n.warmUp(-1);
        for(int j=0;j<8;j++)solve(n);
        assertTrue(h.i>0);assertTrue(a.getVoltage()<b.getVoltage());assertEquals(b.getVoltage()-a.getVoltage(),h.v,1e-5);
    }
    @Test void externalVoltageChargesAndReversesCurrent(){
        var n=new ElectricalNetwork(true);var a=node(n);var b=node(n);
        n.addWire(new ElectricWire(1,b,null));
        var source=new VoltageSourceCoupling(a,b,0,0);n.addNode(source);source.setVoltage(14);
        var host=new Host(BatteryChemistry.LFP,.5);n.addWire(new EmbeddedBatteryPortWire(host,a,b));n.warmUp(-1);
        for(int j=0;j<8;j++)solve(n);
        assertTrue(host.commits>0);assertTrue(host.i<0);assertTrue(host.pack.state().soc()>.5);
        source.setVoltage(12);
        for(int j=0;j<8;j++)solve(n);
        assertTrue(host.i>0);
    }
    @Test void parallelPacksEqualizeAndSeriesPacksAddVoltage(){
        var p=BatteryChemistry.LEAD_AGM;
        var n=new ElectricalNetwork(true);var a=node(n);var b=node(n);
        n.addWire(new ElectricWire(1,b,null));
        var hi=new Host(p,.9);var lo=new Host(p,.3);
        n.addWire(new EmbeddedBatteryPortWire(hi,a,b));n.addWire(new EmbeddedBatteryPortWire(lo,a,b));n.warmUp(-1);
        for(int j=0;j<8;j++)solve(n);
        assertTrue(hi.i>0&&lo.i<0);assertEquals(hi.i,-lo.i,1e-5);
        assertTrue(hi.pack.state().soc()<.9&&lo.pack.state().soc()>.3);

        var s=new ElectricalNetwork(true);var top=node(s);var mid=node(s);var bottom=node(s);
        s.addWire(new ElectricWire(1,bottom,null));
        var h1=new Host(p,.8);var h2=new Host(p,.8);
        s.addWire(new EmbeddedBatteryPortWire(h1,top,mid));s.addWire(new EmbeddedBatteryPortWire(h2,mid,bottom));
        s.addWire(new ElectricWire(2,top,bottom));s.warmUp(-1);
        for(int j=0;j<8;j++)solve(s);
        assertTrue(h1.i>0&&h2.i>0);assertEquals(h1.i,h2.i,1e-5);
        assertEquals(h1.v+h2.v,top.getVoltage()-bottom.getVoltage(),1e-5);
        assertEquals((h1.v+h2.v)/2,h1.i,1e-5);
    }
}
