package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class InverterProtectionTest {
    @Test void shortTripsWithinThreeMillisecondsAndIdentifiesPhase(){
        var p=new InverterProtection(3);InverterProtection.Fault f=null;
        for(int j=0;j<3;j++)f=p.sample(2,150,2,160,160,160,.00078125,true);
        assertNotNull(f);assertEquals(2,f.phase());assertTrue(f.code().contains("SHORT CIRCUIT"));
    }
    @Test void normalRatedSineDoesNotTrip(){
        var p=new InverterProtection(1);double dt=1./1280;
        for(int j=0;j<12800;j++){double x=Math.sin(2*Math.PI*60*j*dt);
            assertNull(p.sample(0,180*x,172*x,160*x,160,160,dt,true));}
    }
    @Test void sustainedOverloadTripsWithoutVoltageCollapse(){
        var p=new InverterProtection(1);InverterProtection.Fault f=null;
        for(int j=0;j<1280&&f==null;j++)f=p.sample(0,100,85,160,160,160,1./1280,true);
        assertNotNull(f);assertTrue(f.code().contains("OVERLOAD"));
    }
    @Test void energyLimitedOutputDoesNotLookLikeShort(){
        var p=new InverterProtection(1);
        for(int j=0;j<1280;j++)assertNull(p.sample(0,100,0,10,10,160,1./1280,true));
    }
    @Test void conductionLossIsDebitedFromEnergyLedger(){
        double loss=InverterProtection.conductionJ(100,.01);
        var s=ConverterEnergy.step(100,200,0,10,.94,loss);
        assertEquals(100,s.storedJ()+s.deliveredJ()+s.dissipatedJ(),1e-9);
        assertEquals(100-10/.94-loss,s.storedJ(),1e-9);
        double limit=InverterProtection.budgetLimit(1,.94,.001,3,180,160);
        assertTrue(3*.001*(180*limit/.94+InverterProtection.CONDUCTION_R*limit*limit)<=1+1e-9);
    }
}
