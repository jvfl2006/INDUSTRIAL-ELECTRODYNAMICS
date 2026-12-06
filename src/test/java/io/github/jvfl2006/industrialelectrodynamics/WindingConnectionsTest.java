package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.WindingConnections;
import org.junit.jupiter.api.Test;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.ElectricalNetwork;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.ElectricWire;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.FloatingNode;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.VoltageSourceCoupling;
import static org.junit.jupiter.api.Assertions.*;

class WindingConnectionsTest {
    private double[] solve(boolean delta,boolean floating,boolean unbalanced) {
        var net=new ElectricalNetwork(true);
        var n=new FloatingNode[7];for(int j=0;j<7;j++){if(delta&&j==3)continue;n[j]=new FloatingNode();net.addNode(n[j]);}
        var neutral=new FloatingNode();net.addNode(neutral);
        var ac=new VoltageSourceCoupling[3];var loads=new ElectricWire[3];
        for(int j=0;j<3;j++){
            ac[j]=new VoltageSourceCoupling(n[j],neutral,0,0);net.addNode(ac[j]);
            loads[j]=new ElectricWire(unbalanced&&j==1?44:22,n[j],n[j+4]);net.addWire(loads[j]);
            net.addWire(new ElectricWire(WindingConnections.LINK_R,n[j+4],n[WindingConnections.destination(delta,j)]));
        }
        ElectricWire neutralWire=null;
        if(!delta&&!floating){neutralWire=new ElectricWire(.0005,neutral,n[3]);net.addWire(neutralWire);}
        double[] sum=new double[4];
        net.warmUp(-1);
        for(int k=0;k<120;k++){
            for(int j=0;j<3;j++)ac[j].setVoltage(220*Math.sqrt(2)*Math.sin(2*Math.PI*k/120-j*2*Math.PI/3));
            net.calculate(1);assertTrue(net.isConverged());
            for(int j=0;j<3;j++){double v=loads[j].potentialDifference();sum[j]+=v*v/120;}
            if(neutralWire!=null){double i=neutralWire.current();sum[3]+=i*i/120;}
        }
        for(int j=0;j<4;j++)sum[j]=Math.sqrt(sum[j]);return sum;
    }
    @Test void balancedStarAndDelta(){
        var star=solve(false,false,false);var delta=solve(true,true,false);
        for(int j=0;j<3;j++){
            assertEquals(220,star[j],.02);
            assertEquals(220*Math.sqrt(3),delta[j],.02);
        }
    }
    @Test void unbalancedStarNeutralAndFloatingStar(){
        assertEquals(5,solve(false,false,true)[3],.01);
        var floating=solve(false,true,true);
        assertTrue(Math.abs(floating[1]-220)>20);
    }
    @Test void neutralIsNotPartOfDelta(){
        assertEquals(1,WindingConnections.destination(true,0));
        assertEquals(2,WindingConnections.destination(true,1));
        assertEquals(0,WindingConnections.destination(true,2));
        for(int j=0;j<3;j++)assertEquals(3,WindingConnections.destination(false,j));
    }
}
