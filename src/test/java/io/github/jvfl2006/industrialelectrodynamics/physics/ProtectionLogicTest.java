package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.jvfl2006.industrialelectrodynamics.physics.ProtectionLogic.*;
class ProtectionLogicTest {
    private static final double DT=1d/1280;
    private static final Settings S=Settings.DEFAULT;
    @Test void differentialDoesNotConfuseUnbalancedLoadWithLeakage(){
        var m=new Monitor(Mode.DIFFERENTIAL,4);
        for(int j=0;j<1280;j++){
            double a=10*Math.sin(j*DT*377),b=3*Math.sin(j*DT*377-2.094),c=7*Math.sin(j*DT*377+2.094);
            assertEquals(Cause.NONE,m.sample(S,new double[4],new double[]{a,b,c,-a-b-c},DT,true));
        }
        for(int j=0;j<1280;j++)m.sample(S,new double[4],new double[]{10,3,7,-19.9},DT,true);
        assertEquals(Cause.LEAKAGE,m.cause());
    }
    @Test void breakerAndThermalHaveDifferentTimingAndRememberHeat(){
        var b=new Monitor(Mode.BREAKER,2);var t=new Monitor(Mode.THERMAL,3);
        assertEquals(Cause.SHORT_CIRCUIT,b.sample(S,new double[2],new double[]{1200,-1200},DT,true));
        for(int j=0;j<1280;j++)t.sample(S,new double[3],new double[]{150,150,150},DT,true);
        assertEquals(Cause.NONE,t.cause());
        for(int j=0;j<1280*12;j++)t.sample(S,new double[3],new double[]{150,150,150},DT,true);
        assertEquals(Cause.OVERLOAD,t.cause());assertFalse(t.reset());
        var restored=new Monitor(Mode.THERMAL,3);restored.restore(t.heatState(),t.cause());assertEquals(t.heat(),restored.heat(),1e-9);
        for(int j=0;j<1280*15;j++)restored.sample(S,new double[3],new double[3],DT,false);
        assertTrue(restored.reset());assertEquals(Cause.NONE,restored.cause());
    }
    @Test void voltageDelayAndLatchedReset(){
        var m=new Monitor(Mode.VOLTAGE,2);
        for(int j=0;j<128;j++)m.sample(S,new double[]{300,0},new double[2],DT,true);
        assertEquals(Cause.NONE,m.cause());
        for(int j=0;j<1280;j++)m.sample(S,new double[]{300,0},new double[2],DT,true);
        assertEquals(Cause.OVERVOLTAGE,m.cause());
        assertTrue(m.reset());
        for(int j=0;j<1280;j++)m.sample(S,new double[]{100,0},new double[2],DT,true);
        assertEquals(Cause.UNDERVOLTAGE,m.cause());
    }
    @Test void phaseSequenceAndLoss(){
        for(int mode=0;mode<3;mode++){
            var m=new Monitor(Mode.PHASE,4);
            for(int j=0;j<1280;j++){
                double x=j*DT*2*Math.PI*60,peak=220*Math.sqrt(2),sign=mode==1?-1:1;
                m.sample(S,new double[]{peak*Math.sin(x),mode==2?0:peak*Math.sin(x-sign*2*Math.PI/3),peak*Math.sin(x+sign*2*Math.PI/3),0},new double[4],DT,true);
            }
            assertEquals(mode==0?Cause.NONE:mode==1?Cause.PHASE_REVERSED:Cause.PHASE_LOSS,m.cause());
        }
    }
    @Test void surgeAlwaysPassiveAndEnergyLimited(){
        var s=new SurgeClamp(400,.2,1e-8,2000);
        for(int v=-2000;v<=2000;v++){double i=s.current(v,false);assertTrue(v*i>=0);assertEquals(-i,s.current(-v,false),1e-9);}
        assertEquals(2000,s.advance(0,1000,s.current(1000,false),1));
        assertEquals(.00001,s.current(1000,true),1e-12);
    }
}
