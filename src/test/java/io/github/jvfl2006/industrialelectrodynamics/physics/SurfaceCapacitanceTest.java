package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class SurfaceCapacitanceTest {
 @Test void equalizationConservesChargeAndEnergy(){
  var a=new SurfaceEnergy(1200);var b=new SurfaceEnergy(400);
  a.deposit(900,1);b.deposit(20,1);
  double q=a.charge()+b.charge(),before=a.stored()+b.stored();
  var t=a.equalize(b);
  assertTrue(t.removed()>0);assertTrue(t.retained()>0);assertTrue(t.dissipated()>0);
  assertEquals(q,a.charge()+b.charge(),1e-8);
  assertEquals(before,a.stored()+b.stored()+t.dissipated(),1e-8);
  assertEquals(a.field(),b.field(),1e-8);
  assertEquals(0,a.equalize(b).removed(),1e-8);
 }
 @Test void fieldDependsOnGeometry(){
  var small=new SurfaceEnergy(SurfaceEnergy.capacityForSurface(6));
  var large=new SurfaceEnergy(SurfaceEnergy.capacityForSurface(42));
  small.deposit(100,1);large.deposit(100,1);
  assertTrue(small.field()>large.field());assertTrue(large.capacitance()>small.capacitance());
 }
 @Test void floatingLeakageAndGroundingDiffer(){
  var a=new SurfaceEnergy(400);a.deposit(400,1);
  var b=new SurfaceEnergy(400);b.deposit(400,1);
  a.dissipate(2,SurfaceEnergy.leakageSeconds(0,1,false));
  b.dissipate(2,SurfaceEnergy.leakageSeconds(.6,1,false));
  assertTrue(a.stored()>390);assertTrue(b.stored()<a.stored());
  assertTrue(SurfaceEnergy.leakageSeconds(0,1,true)<SurfaceEnergy.leakageSeconds(0,1,false));
 }
 @Test void referenceDischargeBudget(){
  var a=new SurfaceEnergy(400);a.deposit(400,1);
  double j=a.dischargeToReference(1);
  assertEquals(400,j+a.stored(),1e-8);assertEquals(1,a.field(),1e-8);
  assertEquals(0,a.dischargeToReference(2),1e-8);
 }
 @Test void repeatedTransfersCannotIncreaseTotalEnergy(){
  var a=new SurfaceEnergy(1200);var b=new SurfaceEnergy(400);double in=0,loss=0;
  for(int i=0;i<1000;i++){var d=a.deposit(3,1);in+=d.accepted();
   if(a.field()-b.field()>1)loss+=a.equalize(b).dissipated();
   loss+=a.dissipate(.2,120)+b.dissipate(.2,120);
   assertEquals(in,a.stored()+b.stored()+loss,1e-7);}
 }
}
