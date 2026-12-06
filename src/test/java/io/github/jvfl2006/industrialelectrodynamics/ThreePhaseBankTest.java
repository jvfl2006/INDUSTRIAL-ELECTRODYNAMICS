package io.github.jvfl2006.industrialelectrodynamics;

import org.junit.jupiter.api.Test;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.ElectricalNetwork;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.ElectricWire;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.FloatingNode;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.TransformerCoupling;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.VoltageSourceCoupling;
import io.github.jvfl2006.industrialelectrodynamics.physics.WindingConnections;
import static org.junit.jupiter.api.Assertions.*;

/** Stiff source and idealized coupling reference for a wired bank of three
 * single-phase transformers. Does not claim to model a common three-leg core. */
class ThreePhaseBankTest {
    private static FloatingNode node(ElectricalNetwork net){
        var n=new FloatingNode();net.addNode(n);return n;
    }
    private void verify(boolean primaryDelta,boolean secondaryDelta){
        var net=new ElectricalNetwork(true);
        var neutral=node(net);var sn=secondaryDelta?null:node(net);
        var primary=new FloatingNode[3];var secondary=new FloatingNode[3];
        var source=new VoltageSourceCoupling[3];var load=new ElectricWire[3];
        for(int j=0;j<3;j++){primary[j]=node(net);secondary[j]=node(net);}
        for(int j=0;j<3;j++){
            var sourceNode=primary[j];
            source[j]=new VoltageSourceCoupling(sourceNode,neutral,0,0);net.addNode(source[j]);
            var pEnd=node(net);var sEnd=node(net);
            net.addWire(new ElectricWire(WindingConnections.LINK_R,pEnd,primaryDelta?primary[WindingConnections.destination(true,j)]:neutral));
            net.addWire(new ElectricWire(WindingConnections.LINK_R,sEnd,secondaryDelta?secondary[WindingConnections.destination(true,j)]:sn));
            net.addNode(TransformerCoupling.create(.5f,.001f,primary[j],pEnd,secondary[j],sEnd));
        }
        // Balanced three-wire resistive delta load, independent of winding connection.
        for(int j=0;j<3;j++){load[j]=new ElectricWire(100,secondary[j],secondary[(j+1)%3]);net.addWire(load[j]);}
        net.warmUp(-1);
        double ab2=0,bc2=0,ca2=0;
        for(int k=0;k<60;k++){
            double angle=2*Math.PI*k/60;
            for(int j=0;j<3;j++)source[j].setVoltage(220*Math.sqrt(2)*Math.sin(angle-j*2*Math.PI/3));
            net.calculate(1);assertTrue(net.isConverged());
            double ab=secondary[0].getVoltage()-secondary[1].getVoltage();
            double bc=secondary[1].getVoltage()-secondary[2].getVoltage();
            double ca=secondary[2].getVoltage()-secondary[0].getVoltage();
            ab2+=ab*ab/60;bc2+=bc*bc/60;ca2+=ca*ca/60;
            double input=0,output=0;
            for(int j=0;j<3;j++){input-=source[j].getVoltage()*source[j].getCurrent();output+=load[j].power();}
            assertTrue(input+1e-3>=output,"Passive bank cannot export more than input");
        }
        double expected=220*.5*(primaryDelta?Math.sqrt(3):1)*(secondaryDelta?1:Math.sqrt(3));
        assertEquals(expected,Math.sqrt(ab2),.1);
        assertEquals(expected,Math.sqrt(bc2),.1);
        assertEquals(expected,Math.sqrt(ca2),.1);
    }
    @Test void starStar(){verify(false,false);}
    @Test void deltaStar(){verify(true,false);}
    @Test void starDelta(){verify(false,true);}
    @Test void deltaDelta(){verify(true,true);}
}
