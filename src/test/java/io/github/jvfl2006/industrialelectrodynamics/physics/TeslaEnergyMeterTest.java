package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class TeslaEnergyMeterTest {
 @Test void windowConservesEnergyWithPulsedDischarges(){
  var c=new TeslaController(new TeslaDesign(2,5,200,800,1).config(.25));c.enable(true);double dt=1./1280;
  for(int i=0;i<2560;i++){double v=220*Math.sqrt(2)*Math.sin(i*dt*2*Math.PI*60);c.sample(v,v/10,dt,i%256<32?3000*dt:0);}
  var m=c.reading();assertNotNull(m);assertEquals(1,m.seconds(),1e-8);assertTrue(m.arcW()>0);assertEquals(m.inputW(),m.arcW()+m.lossW()+m.reserveW(),1e-7);
 }
 @Test void freeArcBudgetCannotCreateEnergy(){var c=new TeslaController(new TeslaDesign(1,2,50,200,1).config(.25));c.enable(true);
  for(int i=0;i<1280;i++)c.sample(0,0,1./1280,100);
  assertEquals(0,c.reading().arcW());assertEquals(0,c.reading().residualW());}
}
