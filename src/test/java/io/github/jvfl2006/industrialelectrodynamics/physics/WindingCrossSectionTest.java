package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.jvfl2006.industrialelectrodynamics.physics.WindingCrossSection.*;

class WindingCrossSectionTest {
    @Test void oneSideJoinsWithoutOverlapOrGap(){
        var cells=Set.of(new Cell(0,0),new Cell(1,0));
        assertEquals(List.of(new Rect(1,1,31,15)),rectangles(cells,1));
    }
    @Test void fourSidesAndNestedCornerHaveContinuousDisjointFootprints(){
        var cells=Set.of(new Cell(0,0),new Cell(1,0),new Cell(-1,0),new Cell(0,1),new Cell(0,-1),new Cell(1,1),new Cell(2,1));
        for(double margin:new double[]{.6,1,3.1,3.2}){
            var r=rectangles(cells,margin);
            for(int i=0;i<r.size();i++)for(int j=i+1;j<r.size();j++){
                var a=r.get(i);var b=r.get(j);
                assertFalse(Math.min(a.xx(),b.xx())>Math.max(a.x(),b.x())&&Math.min(a.zz(),b.zz())>Math.max(a.z(),b.z()));
            }
            for(var c:cells){
                assertTrue(covered(r,c.u()*16+8,c.v()*16+8));
                if(cells.contains(new Cell(c.u()+1,c.v())))assertTrue(covered(r,c.u()*16+16,c.v()*16+8));
                if(cells.contains(new Cell(c.u(),c.v()+1)))assertTrue(covered(r,c.u()*16+8,c.v()*16+16));
            }
            assertFalse(covered(r,-8,-8));
        }
    }
    private static boolean covered(List<Rect> rs,double x,double z){
        return rs.stream().anyMatch(r->x>=r.x()&&x<=r.xx()&&z>=r.z()&&z<=r.zz());
    }
    @Test void solidThreeByThreeMergesToOneRectangle(){
        var c=new HashSet<Cell>();for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++)c.add(new Cell(i,j));
        assertEquals(List.of(new Rect(-15,-15,31,31)),rectangles(c,1));
    }
    @Test void densityFollowsTheActualCapacityRatherThanClampingSectionTurns(){
        int[] cells={2,2,2,2};
        assertEquals(13,WindingGeometry.visualCellTurns(100,4,cells));
        assertEquals(200,WindingGeometry.visualCellTurns(1600,4,cells));
        assertEquals(400,WindingGeometry.visualCellTurns(3200,4,cells));
        assertEquals(400,WindingGeometry.visualCellTurns(1600,4,new int[0]));
        assertTrue(WindingGeometry.bands(13)<WindingGeometry.bands(200));
        assertTrue(WindingGeometry.bands(200)<WindingGeometry.bands(400));
    }
}
