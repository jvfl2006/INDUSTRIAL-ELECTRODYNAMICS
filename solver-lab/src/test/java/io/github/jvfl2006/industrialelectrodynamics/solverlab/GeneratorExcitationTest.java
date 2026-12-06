package io.github.jvfl2006.industrialelectrodynamics.solverlab;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class GeneratorExcitationTest {
 @Test void residualFieldAndSaturation() {
  assertEquals(.001, GeneratorExcitation.field(0), 1e-12);
  assertTrue(GeneratorExcitation.field(2) > GeneratorExcitation.field(1));
  assertTrue(GeneratorExcitation.field(2)-GeneratorExcitation.field(1) > GeneratorExcitation.field(4)-GeneratorExcitation.field(3));
 }
 @Test void rotorGeometryAndWinding() {
  assertEquals(1, GeneratorExcitation.rotorField(false,4,0,0,0), 1e-12);
  assertEquals(4, GeneratorExcitation.rotorField(true,1,1,1,1,1,1,1,1,1,1,1,1), 1e-12);
  assertEquals(.02, GeneratorExcitation.windingInductance(2), 1e-12);
  assertThrows(IllegalArgumentException.class, () -> GeneratorExcitation.rotorField(false,1));
 }
}
