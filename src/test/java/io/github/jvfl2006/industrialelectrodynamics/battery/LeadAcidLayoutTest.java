package io.github.jvfl2006.industrialelectrodynamics.battery;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class LeadAcidLayoutTest {
 @Test void allSizesAndUniquePacking(){for(var c:LeadAcidDesign.Case.values()){var l=LeadAcidLayout.auto(LeadAcidDesign.defaults(),c,50);var r=l.compile(c);assertTrue(r.bridgeMetres()>0);assertTrue(r.profile().r0>r.geometry().profile().r0);assertEquals(12,r.profile().nominalV,1e-9);}}
 @Test void overlapAndBoundsRejected(){var d=LeadAcidDesign.defaults();var c=LeadAcidDesign.Case.COMPACT;var l=LeadAcidLayout.auto(d,c,50);var slots=l.slots();slots[1]=slots[0];assertThrows(IllegalArgumentException.class,()->new LeadAcidLayout(d,50,slots).compile(c));slots[1]=Integer.MAX_VALUE;assertThrows(IllegalArgumentException.class,()->new LeadAcidLayout(d,50,slots).compile(c));}
 @Test void copperAreaAndMovement(){var c=LeadAcidDesign.Case.COMPACT;var d=LeadAcidDesign.defaults();var a=LeadAcidLayout.auto(d,c,10);var b=LeadAcidLayout.auto(d,c,100);assertTrue(a.compile(c).profile().r0>b.compile(c).profile().r0);var move=b.move(0,b.slots()[1]);assertEquals(b.slots()[1],move.slots()[0]);assertEquals(b.slots()[0],move.slots()[1]);move.compile(c);}
 @Test void calendarSulfationConservesEnergy(){var p=LeadAcidLayout.auto(LeadAcidDesign.defaults(),LeadAcidDesign.Case.COMPACT,50).compile(LeadAcidDesign.Case.COMPACT).profile();var a=BatteryPhysics.fresh(.1);var b=BatteryPhysics.idle(p,a,30*86400,25);assertTrue(b.soh()<a.soh());assertTrue(b.heatJ()>=a.heatJ());assertEquals(BatteryPhysics.storedJ(p,a)-BatteryPhysics.storedJ(p,b),b.heatJ()-a.heatJ(),.001);}
}
