package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ArmatureCircuitPhysicsTest{
 @Test void signedReactiveWorkAndDampingAreAudited(){
  double dt=.05/128,l=.08,r=8,prev=0,totalShaft=0,totalOutput=0,totalHeat=0,totalDamping=0;
  for(int k=0;k<25600;k++){
   double e=50000*Math.sin(2*Math.PI*56*k*dt);
   var c=ArmatureCircuitPhysics.companion(e,r,l,prev,dt);
   double i=-c.target()/(c.resistance()+100),v=-100*i;
   var w=ArmatureCircuitPhysics.work(e,v,i,r,l,prev,dt,0);
   totalShaft+=w.shaftJ();totalOutput+=w.outputJ();totalHeat+=w.heatJ();totalDamping+=w.dampingJ();prev=i;
   assertTrue(w.heatJ()>=0);assertEquals(0,w.residualJ(),1e-6);
  }
  assertEquals(totalShaft,totalOutput+totalHeat+totalDamping+.5*l*prev*prev,1e-3);
 }
 @Test void extractionLimitUsesPhysicalEmfNotHistorySource(){
  var p=AveragedInverterPort.armature(-100,10,20,100);
  assertEquals(-20+(-1000)*AveragedInverterPort.LEAK,p.current(-1000),1e-8);
  assertTrue(p.current(1000)>20);
 }
}
