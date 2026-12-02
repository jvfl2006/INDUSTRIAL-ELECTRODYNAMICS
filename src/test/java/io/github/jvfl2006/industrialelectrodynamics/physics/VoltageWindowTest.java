package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class VoltageWindowTest {
 @Test void peakNotLastTick(){double[] a={0,100,0,-100,0};assertEquals(100,VoltageWindow.peak(a,null,a.length));}
 @Test void commonModeCancels(){double[] a={0,100,0,-100,0};assertEquals(0,VoltageWindow.peak(a,a,a.length));}
 @Test void oppositePhases(){assertEquals(200,VoltageWindow.peak(new double[]{0,100,0},new double[]{0,-100,0},3));}
}
