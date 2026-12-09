package io.github.jvfl2006.industrialelectrodynamics.physics;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GameCorePathGroupsTest {
    private static CoreReluctanceNetwork.Edge e(int a,int b){return new CoreReluctanceNetwork.Edge(a,b);}
    private static CoreReluctanceNetwork.Winding w(int edge){return new CoreReluctanceNetwork.Winding(edge,1);}
    @Test void separateClosedGameLoopsAreGroupedWithoutCrossCoupling(){
        var edges=List.of(e(0,1),e(0,2),e(1,2),e(2,3),e(3,4),e(3,5),e(4,5));
        var windings=List.of(w(0),w(4),w(1),w(5));
        var groups=GameCorePathGroups.split(new int[]{1,1,1,1,1,1},edges,windings,new boolean[]{false,false,true,true}).orElseThrow();
        assertEquals(2,groups.size());assertEquals(List.of(0,2),groups.get(0).slots());assertEquals(List.of(1,3),groups.get(1).slots());
        assertEquals(3,groups.get(0).geometry().reluctanceLength(),1e-8);
        assertTrue(GameCorePathGroups.split(new int[]{1,1,1,1,1,1},edges,windings,new boolean[]{false,false,false,true}).isEmpty());
        assertTrue(GameCorePathGroups.split(new int[]{1,1,1,1,1,1},edges,List.of(w(0),w(3),w(1),w(5)),new boolean[]{false,false,true,true}).isEmpty());
    }
    @Test void sharedEdgesAreNotSilentlyTreatedAsIndependentGamePaths(){
        var edges=List.of(e(0,1),e(0,2),e(1,3),e(2,3),e(2,4),e(3,4));
        assertTrue(GameCorePathGroups.split(new int[]{1,1,1,1,1},edges,List.of(w(0),w(1),w(4),w(5)),new boolean[]{false,true,false,true}).isEmpty());
    }
}
