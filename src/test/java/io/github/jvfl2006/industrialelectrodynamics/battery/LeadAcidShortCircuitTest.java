package io.github.jvfl2006.industrialelectrodynamics.battery;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LeadAcidShortCircuitTest {
    private static BatteryProfile pack(int area){
        var c=LeadAcidDesign.Case.COMPACT;
        return LeadAcidLayout.auto(LeadAcidDesign.defaults(),c,area).compile(c).profile();
    }
    private static BatteryPhysics.State shortStep(BatteryProfile p,BatteryPhysics.State s,double dt,double externalR){
        var step=BatteryPhysics.prepare(p,s,dt);
        double i=step.emf()/(step.resistance()+externalR);
        double v=BatteryPhysics.terminalV(step,i);
        var n=BatteryPhysics.advance(p,step,v,i,25);
        assertEquals(BatteryPhysics.storedJ(p,s)-BatteryPhysics.storedJ(p,n),
            n.heatJ()-s.heatJ()+n.terminalJ()-s.terminalJ(),.001);
        return n;
    }
    @Test void constructedPackSurvivesBriefShortAndRecoversVoltage(){
        for(int area:new int[]{10,50,100}){
            var p=pack(area);var initial=BatteryPhysics.fresh(.5);var s=initial;
            var start=BatteryPhysics.prepare(p,s,.005);
            assertTrue(start.emf()/(start.resistance()+.0001)>p.pulse);
            for(int j=0;j<200;j++)s=shortStep(p,s,.005,.0001);
            assertFalse(s.failed(),"short at ambient must not instantly destroy pack, busbar "+area);
            assertEquals(0,s.damage(),1e-12);
            assertTrue(s.soc()<initial.soc());
            assertTrue(s.celsius()>initial.celsius());
            assertTrue(s.heatJ()>0);
            assertTrue(BatteryPhysics.prepare(p,s,.005).emf()>0);
            var rest=BatteryPhysics.idle(p,s,p.tau,25);
            assertFalse(rest.failed());
            assertTrue(BatteryPhysics.prepare(p,rest,.005).emf()>BatteryPhysics.prepare(p,s,.005).emf());
        }
    }
    @Test void timestepDoesNotReintroduceInstantFailure(){
        var p=pack(50);
        for(double dt:new double[]{.001,.005,.05}){
            var s=BatteryPhysics.fresh(.5);
            for(int j=0;j<Math.round(2/dt);j++)s=shortStep(p,s,dt,0);
            assertFalse(s.failed());assertTrue(s.soc()<.5);assertTrue(s.celsius()>25);
        }
    }
    @Test void referenceAgmAlsoSurvivesBriefShort(){
        var p=BatteryProfile.reference(BatteryChemistry.LEAD_AGM);var s=BatteryPhysics.fresh(.5);
        for(int j=0;j<200;j++)s=shortStep(p,s,.005,.0001);
        assertFalse(s.failed());assertTrue(s.heatJ()>0);
    }
    @Test void actualThermalFailureStillLatches(){
        var p=pack(50);
        var s=BatteryPhysics.restore(.9,1,0,p.failureC-.01,0,0,0,0,false);
        for(int j=0;j<200&&!s.failed();j++)s=shortStep(p,s,.005,.0001);
        assertTrue(s.failed());assertEquals(1,s.damage(),0);
        assertEquals(0,BatteryPhysics.prepare(p,s,.005).emf(),0);
    }
    @Test void chargingAbuseStillAccumulatesDamage(){
        var p=pack(50);var s=BatteryPhysics.fresh(.5);var step=BatteryPhysics.prepare(p,s,.05);
        double i=-p.maxCharge*10;
        var next=BatteryPhysics.advance(p,step,BatteryPhysics.terminalV(step,i),i,25);
        assertTrue(next.damage()>s.damage());
    }
}
