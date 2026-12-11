package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.CyclePowerWindow;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CyclePowerWindowTest{
 @Test void fullCyclesDoNotAliasReactivePower(){
  var w=new CyclePowerWindow();double f=56,dt=.05/128;CyclePowerWindow.Result last=null;
  for(int k=1;k<=25600;k++){double a=2*Math.PI*f*k*dt;double v=1000*Math.sin(a),i=10*Math.cos(a);
   var next=w.add(new double[]{v},new double[]{i},v*i/100,v*i,dt,2*Math.PI*f*dt);if(next!=null)last=next;}
  assertNotNull(last);assertEquals(10/f,last.seconds(),1e-8);assertEquals(707.1,last.phases()[0].rmsVolts(),2);assertEquals(7.071,last.phases()[0].rmsAmps(),.02);assertEquals(0,last.phases()[0].activeWatts(),20);assertEquals(0,last.torqueNm(),.2);
 }
}
