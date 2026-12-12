package io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class LeviathanFoundationTest {
    @Test void everySteamStageConservesEquivalentMassAndHonorsCapacity(){
        for(var grade:SteamGrade.values()){
            var t=grade.plan(10000,123,1000);
            assertTrue(t.consumedMb()<=1000);assertTrue(t.producedMb()<=123);
            assertEquals(grade.massUnits(t.consumedMb()),t.massUnits());
            if(grade.next()!=null)assertEquals(grade.next().massUnits(t.producedMb()),t.massUnits());
            assertEquals(0,grade.plan(100,0,100).consumedMb());
        }
        assertEquals(0,SteamGrade.NORMAL.plan(99,100,100).consumedMb());
        assertEquals(100,SteamGrade.NORMAL.plan(100,1,100).consumedMb());
    }
    @Test void expansionBudgetCannotSpendExhaustEnergy(){
        var in=new SteamExpansion.State(1000000,600,3000000,6500);
        var out=new SteamExpansion.State(100000,400,2600000,7000);
        var b=SteamExpansion.budget(2,in,out,2400000,.8,.9);
        assertEquals(b.inputJ(),b.exhaustJ()+b.shaftAvailableJ()+b.rejectedJ(),1e-6);
        assertTrue(b.shaftAvailableJ()<b.inputJ()-b.exhaustJ());
        assertThrows(IllegalArgumentException.class,()->SteamExpansion.budget(1,out,in,2400000,.8,.9));
    }
    @Test void rotorConservationAcrossLongRunAndLoadChanges(){
        var state=new LeviathanRotorDynamics.State(0);
        for(int t=0;t<100000;t++){
            double work=t<50000?1000:0;
            var result=LeviathanRotorDynamics.step(state,1000,work,t%2==0?300:0,20,100);
            assertEquals(state.kineticJ()+work,result.next().kineticJ()+result.deliveredWorkJ()+result.frictionJ()+result.unusedSteamWorkJ()+result.brakingJ(),1e-7);
            assertTrue(result.rpm()<=100.00000001);
            state=result.next();
        }
        assertEquals(0,state.kineticJ());
        assertThrows(IllegalArgumentException.class,()->LeviathanRotorDynamics.step(stateForTest(),1,Double.NaN,0,0,100));
    }
    private static LeviathanRotorDynamics.State stateForTest(){return new LeviathanRotorDynamics.State(0);}
    @Test void longitudinalAnchorsDoNotOverlap(){
        double last=0;
        for(var b:LeviathanGeometry.BODIES){
            assertTrue(b.from()>=last);assertTrue(b.to()<=LeviathanGeometry.LENGTH);
            assertTrue(b.radius()<LeviathanGeometry.AXIS_Y);last=b.to();
        }
        for(int q=0;q<4;q++){
            var a=LeviathanGeometry.rotate(LeviathanGeometry.shaftStart(),q);
            var b=LeviathanGeometry.rotate(LeviathanGeometry.shaftEnd(),q);
            assertEquals(43,Math.hypot(b.x()-a.x(),b.z()-a.z()),1e-9);
            assertEquals(a.y(),b.y());
        }
    }
}
