package io.github.jvfl2006.industrialelectrodynamics.battery;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class LeadAcidDesignTest {
 @Test void defaultFitsEveryCase(){for(var c:LeadAcidDesign.Case.values()){var r=LeadAcidDesign.defaults().calculate(c);assertEquals(12,r.profile().nominalV,1e-9);assertTrue(r.profile().ah>0);assertTrue(r.occupiedFraction()<1);}}
 @Test void seriesParallelAndGeometry(){var c=LeadAcidDesign.Case.CENTRAL;var a=new LeadAcidDesign(6,1,5,12,15,3,2,80,false).calculate(c).profile();var b=new LeadAcidDesign(12,2,5,12,15,3,2,80,false).calculate(c).profile();assertEquals(2*a.nominalV,b.nominalV,1e-9);assertEquals(2*a.ah,b.ah,1e-9);assertEquals(a.r0,b.r0,1e-12);var thick=new LeadAcidDesign(6,1,5,12,15,6,2,80,false).calculate(c).profile();assertTrue(thick.ah>a.ah);assertTrue(thick.cycleLife>a.cycleLife);}
 @Test void rejectsImpossibleConstruction(){assertThrows(IllegalArgumentException.class,()->new LeadAcidDesign(256,128,128,200,200,20,15,95,false).calculate(LeadAcidDesign.Case.COMPACT));assertThrows(IllegalArgumentException.class,()->new LeadAcidDesign(0,1,5,12,15,3,2,80,false).calculate(LeadAcidDesign.Case.COMPACT));}
 @Test void energyLedger(){var p=LeadAcidDesign.defaults().calculate(LeadAcidDesign.Case.COMPACT).profile();var s=BatteryPhysics.fresh(.5);for(int j=0;j<2000;j++){var step=BatteryPhysics.prepare(p,s,.05);double i=j%2==0?10:-8;double v=BatteryPhysics.terminalV(step,i);var n=BatteryPhysics.advance(p,step,v,i,25);assertTrue(n.heatJ()>=s.heatJ());assertEquals(BatteryPhysics.storedJ(p,s)-BatteryPhysics.storedJ(p,n),v*i*.05+n.heatJ()-s.heatJ(),.001);s=n;}}
}
