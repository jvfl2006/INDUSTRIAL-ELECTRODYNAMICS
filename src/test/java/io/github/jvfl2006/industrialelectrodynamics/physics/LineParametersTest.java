package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class LineParametersTest{
 @Test void lengthAndPi(){var p=new LineParameters(200,.0001,1e-6,1e-11);assertEquals(.02,p.resistance(),1e-12);assertEquals(.0002,p.inductance(),1e-12);assertEquals(1e-9,p.endCapacitance(),1e-15);assertEquals(2,p.copperLoss(10),1e-12);}
 @Test void balanced(){for(double angle:new double[]{0,.7,1.5,3.14}){double s=0;for(int i=0;i<3;i++)s+=Math.sin(angle+LineParameters.phaseOffset(i));assertEquals(0,s,1e-12);}}
 @Test void insulationAndWeather(){assertTrue(GridProtection.coronaResistance(90000,100000,true)<GridProtection.coronaResistance(90000,100000,false));assertFalse(GridProtection.flashover(10000,100000,1,false));assertTrue(GridProtection.gameExposure(1,60,true)>GridProtection.gameExposure(1,60,false));}
}
