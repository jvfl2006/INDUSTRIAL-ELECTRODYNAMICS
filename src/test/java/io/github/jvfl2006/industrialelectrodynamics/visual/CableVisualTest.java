package io.github.jvfl2006.industrialelectrodynamics.visual;

import java.util.*;
import org.junit.jupiter.api.Test;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import static org.junit.jupiter.api.Assertions.*;

final class CableVisualTest {
    private static CableVisual wire(Vec3 a,Vec3 b){
        return new CableVisual(UUID.randomUUID(),a,b,1.04,1.04,.035f,new ResourceLocation("powergrid","textures/special/copper_wire.png"),-1);
    }
    @Test void roundTripKeepsExactTerminalAndAppearanceData(){
        var v=wire(new Vec3(-234.125,-55.5,350.25),new Vec3(-235.5,-52.125,440.25));
        assertEquals(v,CableVisual.read(v.write()));
        assertEquals(v.id(),v.exposed().id());
        var bad=v.write();bad.putDouble("H",Double.NaN);
        assertThrows(IllegalArgumentException.class,()->CableVisual.read(bad));
        assertThrows(IllegalArgumentException.class,()->CableVisual.read(new CompoundTag()));
    }
    @Test void syncIncludesIntermediateColumnsWithBothEndpointsOutside(){
        var v=wire(new Vec3(-35,80,-8),new Vec3(35,80,-8));
        for(double step:new double[]{.5,2}){
            var columns=v.mesh(step).columns();
            assertEquals(6,columns.size());
            for(int x=-3;x<=2;x++)assertTrue(columns.containsKey(ChunkPos.asLong(x,-1)));
            var intermediate=columns.get(ChunkPos.asLong(0,-1));
            assertFalse(intermediate.isEmpty());
            for(var s:intermediate){assertTrue(s.a().x>=-1e-8&&s.b().x<=16+1e-8);}
            var all=columns.values().stream().flatMap(Collection::stream).sorted(Comparator.comparingDouble(CableVisual.Segment::offset)).toList();
            assertEquals(v.a().x,all.get(0).a().x,1e-4);
            assertEquals(v.b().x,all.get(all.size()-1).b().x,1e-4);
            for(int i=1;i<all.size();i++)assertTrue(all.get(i-1).b().distanceToSqr(all.get(i).a())<1e-8);
            assertTrue(all.stream().mapToDouble(CableVisual.Segment::length).sum()>70);
        }
    }
    @Test void verticalAndDiagonalWiresHaveFiniteGeometry(){
        for(var v:List.of(wire(new Vec3(-.25,90,-.25),new Vec3(-.25,20,-.25)),
                          wire(new Vec3(-49,64,-49),new Vec3(49,68,49)))){
            var mesh=v.mesh(.5);assertFalse(mesh.columns().isEmpty());
            for(var list:mesh.columns().values())for(var s:list){
                assertTrue(Float.isFinite(s.length())&&s.length()>0);
                assertTrue(Double.isFinite(s.a().x)&&Double.isFinite(s.a().y)&&Double.isFinite(s.b().z));
            }
        }
    }
    @Test void nativeCatenaryMatchesPinnedLegacyGeometry(){
        for(var v:List.of(wire(new Vec3(-35,80,-8),new Vec3(35,80,-8)),
                          wire(new Vec3(-.25,90,-.25),new Vec3(-.25,20,-.25)),
                          wire(new Vec3(-49,64,-49),new Vec3(49,68,49)),
                          wire(new Vec3(18,10,15),new Vec3(-32,140,-12)))){
            var own=new CableCurve(v.a(),v.b(),v.horizontal(),v.vertical(),v.thickness());
            var legacy=new org.patryk3211.powergrid.electricity.wire.CurveParameters(v.a(),v.b(),v.horizontal(),v.vertical(),v.thickness());
            assertEquals(legacy.cross1,own.cross1);assertEquals(legacy.cross2,own.cross2);
            for(double step:new double[]{.25,.5,2,4}){
                var expected=new ArrayList<List<Double>>();var actual=new ArrayList<List<Double>>();
                legacy.runForSegments((x,y,z,X,Y,Z,o,l)->expected.add(List.of(x,y,z,X,Y,Z,o,l)),step);
                own.runForSegments((x,y,z,X,Y,Z,o,l)->actual.add(List.of(x,y,z,X,Y,Z,o,l)),step);
                assertEquals(expected,actual);
            }
        }
    }
}
