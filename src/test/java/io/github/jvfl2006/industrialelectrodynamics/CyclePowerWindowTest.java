package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.CyclePowerWindow;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CyclePowerWindowTest{
 @Test void balancedStarLineAndPhaseShareFullCycleWindowAfterStartup(){
  var w=new CyclePowerWindow(1);double f=4.2666667,dt=.001,da=2*Math.PI*f*dt;CyclePowerWindow.Result last=null;
  for(int k=1;k<=12000;k++){
   double a=k*da,amplitude=100*Math.min(1,k*dt/2);
   double[] v=new double[6];
   for(int j=0;j<3;j++)v[j]=amplitude*Math.sin(a-j*2*Math.PI/3);
   for(int j=0;j<3;j++)v[3+j]=v[j]-v[(j+1)%3];
   var next=w.add(v,new double[6],0,0,dt,da);if(next!=null)last=next;
  }
  assertNotNull(last);assertEquals(10/f,last.seconds(),1e-8);
  for(int j=0;j<3;j++){
   assertEquals(100/Math.sqrt(2),last.phases()[j].rmsVolts(),.1);
   assertEquals(Math.sqrt(3)*last.phases()[j].rmsVolts(),last.phases()[3+j].rmsVolts(),.1);
  }
 }
 @Test void fullCyclesDoNotAliasReactivePower(){
  var w=new CyclePowerWindow();double f=56,dt=.05/128;CyclePowerWindow.Result last=null;
  for(int k=1;k<=25600;k++){double a=2*Math.PI*f*k*dt;double v=1000*Math.sin(a),i=10*Math.cos(a);
   var next=w.add(new double[]{v},new double[]{i},v*i/100,v*i,dt,2*Math.PI*f*dt);if(next!=null)last=next;}
  assertNotNull(last);assertEquals(10/f,last.seconds(),1e-8);assertEquals(707.1,last.phases()[0].rmsVolts(),2);assertEquals(7.071,last.phases()[0].rmsAmps(),.02);assertEquals(0,last.phases()[0].activeWatts(),20);assertEquals(0,last.torqueNm(),.2);
 }
}
