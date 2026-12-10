package io.github.jvfl2006.industrialelectrodynamics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ElectricalClassTest {
 @Test void sharedEnvelopesAndGridRatings(){
    assertEquals(8,ElectricalClass.values().length);
    double last=0;for(var c:ElectricalClass.values()){assertTrue(c.nominalRms>last);assertTrue(c.withstandPeak>Math.sqrt(2)*c.nominalRms);last=c.nominalRms;}
    for(var k:GridKind.values())assertEquals(k.voltage,k.electricalClass.nominalRms);
    assertEquals(ElectricalClass.HV_PLUS,ElectricalClass.containing(240000));
    assertThrows(IllegalArgumentException.class,()->ElectricalClass.containing(Double.NaN));
 }
}
