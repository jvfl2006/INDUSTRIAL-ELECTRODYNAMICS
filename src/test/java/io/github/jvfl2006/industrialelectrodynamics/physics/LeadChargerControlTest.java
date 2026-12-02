package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class LeadChargerControlTest {
 @Test void currentAndVoltageLimit(){for(double v=-60;v<=120;v+=.1){double i=LeadChargerControl.outputCurrent(v,14.4,20);var c=LeadChargerControl.chord(v,14.4,20);assertEquals(i,c.g()*v+c.intercept(),1e-9);assertTrue(-v*i<=14.4*20+1e-8);assertTrue(i>=-20-1e-6);if(v>14.4)assertEquals(v*LeadChargerControl.LEAK,i,1e-10);}}
 @Test void budgetBoundsEveryExport(){for(double dt:new double[]{.0001,.001,.05,1})for(double stored:new double[]{0,.1,10,500}){double limit=LeadChargerControl.outputLimit(stored,14.4,dt,20);assertTrue(14.4*limit*dt<=stored*LeadChargerControl.EFFICIENCY+1e-9);}}
 @Test void stageRequiresRealTaper(){var s=new LeadChargerControl.Settings(14.4,13.6,20,true);var stage=new LeadChargerControl.Stage();for(int j=0;j<100;j++)stage.sample(s,14.4,0,1);assertFalse(stage.floating());stage.sample(s,12,20,1);for(int j=0;j<31;j++)stage.sample(s,14.39,.2,1);assertTrue(stage.floating());for(int j=0;j<5;j++)stage.sample(s,12,20,1);assertFalse(stage.floating());}
}
