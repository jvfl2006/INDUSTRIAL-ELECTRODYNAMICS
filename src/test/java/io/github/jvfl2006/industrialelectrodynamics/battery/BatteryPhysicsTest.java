package io.github.jvfl2006.industrialelectrodynamics.battery;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class BatteryPhysicsTest {
    private static BatteryPhysics.State step(BatteryChemistry p,BatteryPhysics.State s,double i,double dt){
        var b=BatteryPhysics.prepare(p,s,dt);
        var n=BatteryPhysics.advance(p,b,BatteryPhysics.terminalV(b,i),i,25);
        assertEquals(BatteryPhysics.storedJ(p,s)-BatteryPhysics.storedJ(p,n),
            n.terminalJ()-s.terminalJ()+n.heatJ()-s.heatJ(),1e-4);
        assertTrue(n.heatJ()>=s.heatJ());
        return n;
    }
    @Test void allProfilesDischargeChargeAndConserve(){
        for(var p:BatteryChemistry.values()){
            var s=BatteryPhysics.fresh(.5);
            for(int j=0;j<1000;j++)s=step(p,s,p.ah*.2,.05);
            assertTrue(s.soc()<.5);assertTrue(s.polarization()>0);
            double discharged=s.soc();
            for(int j=0;j<1000;j++)s=step(p,s,-p.ah*.2,.05);
            assertTrue(s.soc()>discharged);assertFalse(s.failed());
        }
    }
    @Test void relaxationAndBoundaries(){
        for(var p:BatteryChemistry.values()){
            var s=step(p,BatteryPhysics.fresh(.5),p.ah,1);
            var n=BatteryPhysics.idle(p,s,p.tau,25);
            assertEquals(s.polarization()/Math.E,n.polarization(),1e-9);
            assertTrue(n.heatJ()>s.heatJ());
            var empty=BatteryPhysics.fresh(0);
            assertEquals(0,BatteryPhysics.prepare(p,empty,.05).emf(),1e-10);
            var full=step(p,BatteryPhysics.fresh(1),-p.ah,1);
            assertTrue(full.soc()<=1);assertTrue(full.heatJ()>0);
            var almost=BatteryPhysics.fresh(.00001);
            var exhausted=step(p,almost,p.ah,1);
            assertEquals(0,exhausted.soc(),1e-12);
        }
    }
    @Test void shortCircuitAndFailureLatch(){
        var p=BatteryChemistry.LI_ION;var s=BatteryPhysics.fresh(.9);
        for(int j=0;j<4000&&!s.failed();j++){
            var b=BatteryPhysics.prepare(p,s,.05);
            s=step(p,s,b.emf()/(b.resistance()+.0001),.05);
        }
        assertTrue(s.failed());assertEquals(1,s.damage(),0);
        var n=BatteryPhysics.idle(p,s,100,25);
        assertTrue(n.failed());assertEquals(0,BatteryPhysics.prepare(p,n,.05).emf(),0);
    }
    @Test void polarityAndSeriesParallel(){
        var p=BatteryChemistry.LFP;
        var a=BatteryPhysics.prepare(p,BatteryPhysics.fresh(.9),.05);
        var b=BatteryPhysics.prepare(p,BatteryPhysics.fresh(.2),.05);
        double i=(a.emf()-b.emf())/(a.resistance()+b.resistance());
        assertTrue(i>0);
        assertEquals(BatteryPhysics.terminalV(a,i),BatteryPhysics.terminalV(b,-i),1e-9);
        var sa=step(p,a.initial(),i,.05);var sb=step(p,b.initial(),-i,.05);
        assertTrue(sa.soc()<a.initial().soc());assertTrue(sb.soc()>b.initial().soc());
        var reversed=step(p,BatteryPhysics.fresh(.5),5000,.05);
        assertTrue(reversed.damage()>0);
    }
    @Test void exothermicReactionConsumesFiniteStoredEnergy(){
        var p=BatteryChemistry.LI_ION;
        var s=BatteryPhysics.restore(.8,1,0,145,0,1,0,0,true);
        var n=BatteryPhysics.idle(p,s,1,25);
        assertTrue(n.failed());assertTrue(n.soc()<s.soc());
        assertEquals(BatteryPhysics.storedJ(p,s)-BatteryPhysics.storedJ(p,n),n.heatJ()-s.heatJ(),1e-5);
        assertTrue(n.celsius()>s.celsius());
    }
    @Test void alternatingCurrentAndVariableStepRemainPassive(){
        for(var p:BatteryChemistry.values()){
            var s=BatteryPhysics.fresh(.6);
            for(int j=0;j<1200;j++)s=step(p,s,60*Math.sin(j*.1),.0005+(j%4)*.0002);
            assertTrue(s.heatJ()>0);assertTrue(s.soc()>=0&&s.soc()<=1);
        }
    }
    @Test void inconsistentTerminalSolutionRejected(){
        var p=BatteryChemistry.LEAD_AGM;
        var b=BatteryPhysics.prepare(p,BatteryPhysics.fresh(.5),.05);
        assertThrows(IllegalArgumentException.class,()->BatteryPhysics.advance(p,b,100,1,25));
        assertThrows(IllegalArgumentException.class,()->BatteryPhysics.advance(p,b,Double.NaN,1,25));
    }
    @Test void randomizedPassiveLedgerAndExtremeStates(){
        var random=new java.util.Random(105);
        for(var p:BatteryChemistry.values())for(double initial:new double[]{0,.0001,.01,.5,.99,.9999,1}){
            var s=BatteryPhysics.fresh(initial);
            double start=BatteryPhysics.storedJ(p,s);
            for(int j=0;j<3000;j++){
                double dt=Math.pow(10,-5+4*random.nextDouble());
                var b=BatteryPhysics.prepare(p,s,dt);
                double external=(random.nextDouble()-.5)*4*p.nominalV;
                double i=(b.emf()-external)/(b.resistance()+.001+random.nextDouble());
                s=step(p,s,i,dt);
                assertTrue(Double.isFinite(s.celsius())&&s.soc()>=0&&s.soc()<=1);
            }
            assertEquals(start-BatteryPhysics.storedJ(p,s),s.terminalJ()+s.heatJ(),.002);
        }
    }
    @Test void longRestAndColdResistance(){
        for(var p:BatteryChemistry.values()){
            var s=BatteryPhysics.fresh(.8);
            var rested=BatteryPhysics.idle(p,s,30*86400,25);
            assertEquals(.8*(1-p.monthlyLoss),rested.soc(),1e-10);
            assertTrue(p.resistance(.5,0,1)>p.resistance(.5,25,1));
            assertTrue(p.resistance(.5,25,.8)>p.resistance(.5,25,1));
            assertTrue(rested.heatJ()>0);
        }
    }
    @Test void dataAndRestore(){
        assertEquals(84,BatteryChemistry.NICD.ah,0);
        assertEquals(3584,BatteryChemistry.LFP.nominalWh(),1e-9);
        assertEquals(147,BatteryChemistry.LI_ION.ah,0);
        assertTrue(BatteryPhysics.restore(.5,.8,0,25,2,.3,1,2,true).failed());
        assertThrows(IllegalArgumentException.class,()->BatteryPhysics.prepare(BatteryChemistry.LFP,BatteryPhysics.fresh(.5),0));
    }
}
