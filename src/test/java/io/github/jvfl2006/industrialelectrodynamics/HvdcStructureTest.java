package io.github.jvfl2006.industrialelectrodynamics;
import org.junit.jupiter.api.Test;
import java.util.HashSet;
import static org.junit.jupiter.api.Assertions.*;
class HvdcStructureTest {
    @Test void uniqueModulePositionsAndCompleteRatingCounts(){
        for(var r:HvdcRating.values()){
            var slots=HvdcStructure.slots(r);var positions=new HashSet<String>();
            for(var s:slots)assertTrue(positions.add(s.x()+":"+s.y()+":"+s.z()));
            assertEquals(r.valves()+r.capacitors()+r.coolers+7,slots.size());
            assertEquals(r.valves(),slots.stream().filter(s->s.role()==HvdcModuleBlock.Role.VALVE).count());
            assertEquals(r.capacitors(),slots.stream().filter(s->s.role()==HvdcModuleBlock.Role.CAPACITOR).count());
        }
    }
}
