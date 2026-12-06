package io.github.jvfl2006.industrialelectrodynamics.solverlab;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class GeneratorRegulationTest {
 @Test void rheostatThreeTerminalSplit() {
   for(double arm : new double[]{0,.5,1}) {
     var r=GeneratorRegulation.rheostat(100,arm);
     assertEquals(100,r.firstOhms()+r.secondOhms(),1e-10);
     assertTrue(r.firstOhms()>0 && r.secondOhms()>0);
   }
   assertEquals(1,GeneratorRegulation.rheostat(100,0).secondOhms(),1e-10);
 }
 @Test void pileResponseAndOpenCircuit() {
   double pull=GeneratorRegulation.coilPull(0,.4);
   assertEquals(1,pull,1e-10);
   assertEquals(1.5,GeneratorRegulation.coilPull(pull,.4),1e-10);
   assertEquals(0.5,GeneratorRegulation.coilPull(pull,0),1e-10);
   assertEquals(10,GeneratorRegulation.pileResistance(10,1,0,1),1e-10);
   assertEquals(20,GeneratorRegulation.pileResistance(10,1,1,1),1e-10);
   assertTrue(Double.isInfinite(GeneratorRegulation.pileResistance(0,1,1,1)));
 }
}
