package io.github.jvfl2006.industrialelectrodynamics.ics;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IcsNetworkRoutesTest {
    private static IcsNetworkRoutes.Node n(int x,int y,int z){return new IcsNetworkRoutes.Node(x,y,z);}
    @Test void physicallyConnectedControllersCanObserveTarget(){
        var cable=Set.of(n(1,0,0),n(2,0,0),n(3,0,0),n(4,0,0));
        assertEquals(IcsNetworkRoutes.Status.CONNECTED,
                IcsNetworkRoutes.route(n(0,0,0),n(5,0,0),v->true,cable::contains,100));
    }
    @Test void noCableAndIsolatedRelaysCannotFakeConnection(){
        var cable=Set.of(n(1,0,0),n(3,0,0));
        assertEquals(IcsNetworkRoutes.Status.DISCONNECTED,
                IcsNetworkRoutes.route(n(0,0,0),n(4,0,0),v->true,cable::contains,100));
        assertEquals(IcsNetworkRoutes.Status.DISCONNECTED,
                IcsNetworkRoutes.route(n(0,0,0),n(1,0,0),v->true,v->false,100));
    }
    @Test void missingWorldChunkIsNotForceLoadedOrDeclaredConnected(){
        var cable=Set.of(n(1,0,0),n(2,0,0),n(3,0,0));
        assertEquals(IcsNetworkRoutes.Status.UNLOADED,
                IcsNetworkRoutes.route(n(0,0,0),n(4,0,0),
                        v->v.x()!=2,cable::contains,100));
        assertEquals(IcsNetworkRoutes.Status.UNLOADED,
                IcsNetworkRoutes.route(n(0,0,0),n(4,0,0),
                        v->v.x()!=4,cable::contains,100));
    }
    @Test void boundedAdversarialCableGridStopsExploration(){
        var cable=new HashSet<IcsNetworkRoutes.Node>();
        for(int x=-15;x<=15;x++)for(int z=-15;z<=15;z++)cable.add(n(x,0,z));
        assertEquals(IcsNetworkRoutes.Status.BUDGET_EXCEEDED,
                IcsNetworkRoutes.route(n(0,0,0),n(50,0,0),v->true,cable::contains,32));
        assertThrows(IllegalArgumentException.class,()->IcsNetworkRoutes.route(
                n(0,0,0),n(3,0,0),v->true,cable::contains,100000));
    }
}
