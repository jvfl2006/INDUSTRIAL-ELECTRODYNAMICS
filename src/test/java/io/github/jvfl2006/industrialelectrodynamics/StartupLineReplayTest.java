package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class StartupLineReplayTest {
    record Edge(int a,int b){}
    @Test void reconstructsLongSavedChainsWithoutLoadedIntermediateHolders(){
        for(int metres:new int[]{2000,10000,50000}){
            int spans=(metres+79)/80;
            var edges=new ArrayList<Edge>();var resolved=new HashSet<Edge>();
            for(int i=0;i<spans;i++)edges.add(new Edge(i,i+1));
            // A disconnected saved component must not be powered/reconstructed by this pass.
            var orphan=new Edge(-2,-1);edges.add(orphan);
            Collections.reverse(edges);
            var result=StartupLineReplay.replay(List.of(0),edges,Edge::a,Edge::b,
                n->true,resolved::contains,resolved::add,4096);
            assertEquals(spans,result.resolved());assertEquals(spans+1,result.visited());
            assertFalse(resolved.contains(orphan));assertTrue(resolved.contains(new Edge(spans-1,spans)));
            assertEquals(0,StartupLineReplay.replay(List.of(0),edges,Edge::a,Edge::b,n->true,resolved::contains,resolved::add,4096).attempted());
        }
    }
    @Test void respectsInvalidLoadedEndpointsAndResumesAfterBoundedPass(){
        var edges=List.of(new Edge(0,1),new Edge(1,2),new Edge(2,3));
        var resolved=new HashSet<Edge>();
        var blocked=StartupLineReplay.replay(List.of(0),edges,Edge::a,Edge::b,n->n!=2,resolved::contains,resolved::add,4096);
        assertEquals(1,blocked.resolved());assertFalse(resolved.contains(edges.get(1)));
        var bounded=StartupLineReplay.replay(List.of(0),edges,Edge::a,Edge::b,n->true,resolved::contains,resolved::add,1);
        assertEquals(1,bounded.resolved());assertEquals(1,bounded.deferred());
        var retry=StartupLineReplay.replay(List.of(0),edges,Edge::a,Edge::b,n->true,resolved::contains,resolved::add,4096);
        assertEquals(1,retry.resolved());assertEquals(3,resolved.size());
    }
}
