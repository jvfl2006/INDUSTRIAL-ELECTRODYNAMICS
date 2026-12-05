package io.github.jvfl2006.industrialelectrodynamics.solverlab;

import io.github.jvfl2006.industrialelectrodynamics.physics.ReactiveCompanion.Kind;
import io.github.jvfl2006.industrialelectrodynamics.physics.ReactiveCompanion.State;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Actual pinned Java network and relocated network, each assembling its own matrices.
 * Identity-hash iteration may differ, so tolerance is reported, not bit parity claimed.
 */
class FullNetworkParityTest {
    private static void near(double reference,double own,String what){
        assertTrue(Double.isFinite(reference)&&Double.isFinite(own),what);
        assertEquals(reference,own,Math.max(1e-7,Math.abs(reference)*1e-8),what);
    }
    @Test void iedRlcWithMultitickAndResistanceChanges(){
        var a=new FloatingNode();var b=new FloatingNode();var c=new FloatingNode();
        var n=new ElectricalNetwork(true);n.addNodes(a,b,c);
        var src=new VoltageSourceCoupling(a,b,.25f,0);n.addNode(src);
        var r=new ElectricWire(10,a,c);n.addWire(r);
        var l=new IedReactivePort(Kind.INDUCTOR,.02,.1,State.ZERO,c,b);n.addWire(l);
        var cap=new IedReactivePort(Kind.CAPACITOR,.002,.1,State.ZERO,c,b);n.addWire(cap);

        var pa=new org.patryk3211.powergrid.electricity.sim.node.FloatingNode();
        var pb=new org.patryk3211.powergrid.electricity.sim.node.FloatingNode();
        var pc=new org.patryk3211.powergrid.electricity.sim.node.FloatingNode();
        var pg=new org.patryk3211.powergrid.electricity.sim.ElectricalNetwork(true);pg.addNodes(pa,pb,pc);
        var ps=new org.patryk3211.powergrid.electricity.sim.node.VoltageSourceCoupling(pa,pb,.25f,0);pg.addNode(ps);
        var pr=new org.patryk3211.powergrid.electricity.sim.ElectricWire(10,pa,pc);pg.addWire(pr);
        var pl=new io.github.jvfl2006.industrialelectrodynamics.TrapezoidalReactiveWire(Kind.INDUCTOR,.02,.1,State.ZERO,pc,pb);pg.addWire(pl);
        var pp=new io.github.jvfl2006.industrialelectrodynamics.TrapezoidalReactiveWire(Kind.CAPACITOR,.002,.1,State.ZERO,pc,pb);pg.addWire(pp);
        int steps=0,converged=0;
        for(int tick=0;tick<100;tick++){
            int multi=tick<50?32:64;
            if(tick==40){r.setResistance(20);pr.setResistance(20);}
            n.prepare(multi);pg.prepare(multi);
            for(int sub=0;sub<multi;sub++){
                double v=24+120*Math.sin(2*Math.PI*60*(tick*.05+sub*.05/multi));
                src.setVoltage(v);ps.setVoltage(v);
                n.singleTick();pg.singleTick();steps++;
                assertEquals(pg.isConverged(),n.isConverged(),"convergence at "+steps);
                if(n.isConverged())converged++;
                near(pa.getVoltage()-pb.getVoltage(),a.getVoltage()-b.getVoltage(),"source V "+steps);
                near(pc.getVoltage()-pb.getVoltage(),c.getVoltage()-b.getVoltage(),"load V "+steps);
                near(pr.current(),r.current(),"R current "+steps);
                near(pl.current(),l.current(),"L current "+steps);
                near(pp.current(),cap.current(),"C current "+steps);
                near(pl.history().voltage(),l.history().voltage(),"L history voltage "+steps);
                near(pl.history().current(),l.history().current(),"L history current "+steps);
                near(pp.history().voltage(),cap.history().voltage(),"C history voltage "+steps);
                near(pp.history().current(),cap.history().current(),"C history current "+steps);
            }
        }
        assertTrue(converged>steps*.95);
    }
    @Test void transformerAndSourceSwitching(){
        var n=new ElectricalNetwork(true);var p=new FloatingNode();var q=new FloatingNode();var s=new FloatingNode();var z=new FloatingNode();
        n.addNodes(p,q,s,z);var v=new VoltageSourceCoupling(p,q,.1f,120);n.addNode(v);
        var tr=TransformerCoupling.create(.5f,.01f,p,q,s,z);n.addNode(tr);
        var r=new ElectricWire(20,s,z);n.addWire(r);
        var pg=new org.patryk3211.powergrid.electricity.sim.ElectricalNetwork(true);
        var p0=new org.patryk3211.powergrid.electricity.sim.node.FloatingNode();
        var q0=new org.patryk3211.powergrid.electricity.sim.node.FloatingNode();
        var s0=new org.patryk3211.powergrid.electricity.sim.node.FloatingNode();
        var z0=new org.patryk3211.powergrid.electricity.sim.node.FloatingNode();
        pg.addNodes(p0,q0,s0,z0);
        var v0=new org.patryk3211.powergrid.electricity.sim.node.VoltageSourceCoupling(p0,q0,.1f,120);pg.addNode(v0);
        var tr0=org.patryk3211.powergrid.electricity.sim.node.TransformerCoupling.create(.5f,.01f,p0,q0,s0,z0);pg.addNode(tr0);
        var r0=new org.patryk3211.powergrid.electricity.sim.ElectricWire(20,s0,z0);pg.addWire(r0);
        int settled=0;
        for(int t=0;t<80;t++){
            if(t==20){tr.setRatio(1);tr0.setRatio(1);}
            if(t==40){r.setResistance(40);r0.setResistance(40);}
            if(t==60){v.remove();v0.remove();}
            n.calculate(8);pg.calculate(8);
            assertEquals(pg.isConverged(),n.isConverged());
            if(n.isConverged())settled++;
            near(r0.potentialDifference(),r.potentialDifference(),"secondary V "+t);
            near(r0.current(),r.current(),"secondary I "+t);
        }
        assertTrue(settled>70);
    }
}
