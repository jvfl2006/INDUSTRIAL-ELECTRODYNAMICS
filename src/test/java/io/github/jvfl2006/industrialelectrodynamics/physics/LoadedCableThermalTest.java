package io.github.jvfl2006.industrialelectrodynamics.physics;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LoadedCableThermalTest {
    @Test void heatingAndCoolingMatchJouleEnergyBalance(){
        var hot=LoadedCableThermal.step(20,0,20,100,.1f,2,20,50,175);
        assertEquals(21f,hot.temperature());
        var cool=LoadedCableThermal.step(40,4,20,0,.1f,2,20,50,175);
        assertEquals(39.96f,cool.temperature(),.0001f);
        assertEquals(0,cool.overheatTicks());
    }
    @Test void burnoutLatchMatchesLegacyTickTiming(){
        var next=LoadedCableThermal.step(180,19,20,100,.1f,0,20,50,175);
        assertEquals(20,next.overheatTicks());assertFalse(next.overheated());
        var stopped=LoadedCableThermal.step(next.temperature(),20,20,100,.1f,0,20,50,175);
        assertTrue(stopped.overheated());assertEquals(next.temperature(),stopped.temperature());
    }
    @Test void invalidStateDoesNotCreateNanOrFakeHeat(){
        assertEquals(new LoadedCableThermal.Sample(20,0,false),
            LoadedCableThermal.step(20,0,20,100,.1f,0,20,0,175));
        assertEquals(new LoadedCableThermal.Sample(20,0,false),
            LoadedCableThermal.step(20,0,20,Float.POSITIVE_INFINITY,.1f,0,20,50,175));
    }
}
