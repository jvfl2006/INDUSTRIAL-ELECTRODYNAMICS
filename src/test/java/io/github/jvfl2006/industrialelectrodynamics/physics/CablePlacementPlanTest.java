package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CablePlacementPlanTest {
    @Test void originalRoundingAndSpanLimit(){
        assertEquals(1,CablePlacementPlan.plan(.1,32,.5f).items());
        assertEquals(1,CablePlacementPlan.plan(2.99,32,.5f).items());
        assertEquals(2,CablePlacementPlan.plan(3,32,.5f).items());
        assertEquals(16,CablePlacementPlan.plan(32,32,.5f).items());
        assertThrows(IllegalArgumentException.class,()->CablePlacementPlan.plan(32.01,32,.5f));
    }
    @Test void invalidGeometryNeverProducesFreeCable(){
        for(double d:new double[]{0,-1,Double.NaN,Double.POSITIVE_INFINITY})
            assertThrows(IllegalArgumentException.class,()->CablePlacementPlan.plan(d,32,.5f));
        assertThrows(IllegalArgumentException.class,()->CablePlacementPlan.plan(2,32,Float.NaN));
        assertThrows(IllegalArgumentException.class,()->CablePlacementPlan.plan(2,32,Float.MAX_VALUE));
    }
}
