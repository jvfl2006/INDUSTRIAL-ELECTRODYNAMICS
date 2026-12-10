package io.github.jvfl2006.industrialelectrodynamics;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.CoreMagnetics;

class MagneticCoreGeometryTest {
 @Test void squareFillsExactlyFourCellsInEveryOrientation(){
  var origin=BlockPos.ZERO;
  for(var a:Direction.values())for(var b:Direction.values()){
   if(a.getAxis()==b.getAxis())continue;
   var square=new HashSet<>(Set.of(origin,origin.relative(a),origin.relative(b),origin.relative(a).relative(b)));
   for(var p:square)assertTrue(MagneticCoreGeometry.solidAt(p,square::contains));
   square.remove(origin.relative(a).relative(b));
   for(var p:square)assertFalse(MagneticCoreGeometry.solidAt(p,square::contains));
  }
 }
 @Test void lineAndElbowRemainThin(){
  var p=BlockPos.ZERO;
  var line=Set.of(p,p.north(),p.south());
  var elbow=Set.of(p,p.north(),p.east());
  assertFalse(MagneticCoreGeometry.solidAt(p,line::contains));
  assertFalse(MagneticCoreGeometry.solidAt(p,elbow::contains));
 }
 @Test void solidCoreUsesFullNominalCubicMetreThermalMass(){
  assertEquals(4*7870.0*450,CoreMagnetics.thermalCapacity(4,true,4),1e-8);
  assertEquals(7*.25*7870*450,CoreMagnetics.thermalCapacity(4,true,1),1e-8);
  assertThrows(IllegalArgumentException.class,()->CoreMagnetics.thermalCapacity(4,false,1));
 }
}
