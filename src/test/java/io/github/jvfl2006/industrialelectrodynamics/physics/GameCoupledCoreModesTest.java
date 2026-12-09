package io.github.jvfl2006.industrialelectrodynamics.physics;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GameCoupledCoreModesTest {
    @Test void sharedReturnHasTwoModesWithPassiveCrossCoupling(){
        // Abstract two-cycle game graph, sharing one edge.
        var edges=List.of(new CoreReluctanceNetwork.Edge(0,1),new CoreReluctanceNetwork.Edge(0,2),
            new CoreReluctanceNetwork.Edge(0,3),new CoreReluctanceNetwork.Edge(1,2),new CoreReluctanceNetwork.Edge(1,3));
        var windings=List.of(new CoreReluctanceNetwork.Winding(1,1),new CoreReluctanceNetwork.Winding(2,1),
            new CoreReluctanceNetwork.Winding(3,1),new CoreReluctanceNetwork.Winding(4,1));
        var modes=GameCoupledCoreModes.reduce(new int[]{1,1,1,1},edges,windings).orElseThrow();
        assertEquals(2,modes.size());
        assertEquals(modes,GameCoupledCoreModes.reduce(new int[]{1,1,1,1},edges,windings).orElseThrow());
        double cross=0;
        for(var mode:modes)cross+=mode.coefficients().get(0)*mode.coefficients().get(1)/mode.length();
        assertTrue(Math.abs(cross)>1e-5);
        for(double a:new double[]{-3,0,1})for(double b:new double[]{-2,0,5}){
            double energy=0;for(var mode:modes){double v=a*mode.coefficients().get(0)+b*mode.coefficients().get(1);energy+=v*v/mode.length();}
            assertTrue(Double.isFinite(energy)&&energy>=0);
        }
    }
}
