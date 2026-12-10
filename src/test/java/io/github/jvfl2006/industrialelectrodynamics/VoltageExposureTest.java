package io.github.jvfl2006.industrialelectrodynamics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class VoltageExposureTest {
 @Test void nominalAcAndDcAreNotPeakFailures(){
   for(var c:ElectricalClass.values()){
     var ac=new VoltageExposure(c);var dc=new VoltageExposure(c);
     for(int n=0;n<4000;n++){
       assertFalse(ac.sample(Math.sqrt(2)*c.nominalRms*Math.sin(2*Math.PI*50*n*.001),.001),c.label);
       assertFalse(dc.sample(-c.nominalRms,.001),c.label);
     }
     assertEquals(c.nominalRms,ac.state().rms(),c.nominalRms*1e-8);
     assertEquals(c.nominalRms,dc.state().rms(),c.nominalRms*1e-8);
   }
 }
 @Test void transientAndSustainedOverloadAndAbsolutePeakAreDifferent(){
   for(var c:ElectricalClass.values()){
     var x=new VoltageExposure(c);
     assertFalse(x.sample(2*c.nominalRms,.01));
     for(int i=0;i<99;i++)assertFalse(x.sample(0,.01));
     assertEquals(0,x.state().stress(),1e-10);
     for(int i=0;i<100;i++)assertFalse(x.sample(1.5*c.nominalRms,.005));
     for(int i=0;i<99;i++)x.sample(1.5*c.nominalRms,.005);
     assertTrue(x.sample(1.5*c.nominalRms,.005));
     var y=new VoltageExposure(c);assertTrue(y.sample(-c.withstandPeak*1.001,.0001));
   }
 }
 @Test void subcriticalOverloadRecoversAndRepeatedExposureAccumulates(){
   for(var c:ElectricalClass.values()){
     var x=new VoltageExposure(c);
     assertFalse(x.sample(Math.sqrt(1.5)*c.nominalRms,1));
     assertEquals(.5,x.state().stress(),1e-12);
     assertFalse(x.sample(.5*c.nominalRms,1));
     assertEquals(0,x.state().stress(),1e-12);
     assertFalse(x.sample(Math.sqrt(1.6)*c.nominalRms,1));
     assertTrue(x.sample(Math.sqrt(1.6)*c.nominalRms,1));
     assertTrue(x.sample(0,1),"failure remains latched");
   }
 }
 @Test void savedPartialWindowContinuesExactlyAndInvalidSampleDoesNotMutate(){
   var a=new VoltageExposure(ElectricalClass.UHV);var b=new VoltageExposure(ElectricalClass.UHV);
   for(int i=0;i<37;i++)a.sample(2e6,.01);
   b.restore(a.state());
   assertThrows(IllegalArgumentException.class,()->a.sample(Double.NaN,.01));
   assertEquals(a.state(),b.state());
   for(int i=0;i<63;i++)assertEquals(a.sample(2e6,.01),b.sample(2e6,.01));
   assertTrue(a.state().failed());assertEquals(a.state(),b.state());
 }
}
