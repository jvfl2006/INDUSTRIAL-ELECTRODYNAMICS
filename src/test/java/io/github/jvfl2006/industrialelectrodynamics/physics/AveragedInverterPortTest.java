package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AveragedInverterPortTest {
    @Test void exportedPowerBoundEvenWithExternalSource(){
        for(double target:new double[]{-300,0,300}){
            var p=new AveragedInverterPort(target,.1,10);
            for(int v=-1000;v<=1000;v++){
                double i=p.current(v);var t=p.tangent(v);
                assertEquals(i,t.g()*v+t.intercept(),1e-8);
                var chord=p.chord(v);assertEquals(i,chord.g()*v+chord.intercept(),1e-8);
                assertTrue(-v*i<=Math.abs(target)*10+1e-8);
            }
        }
    }
    @Test void budgetAndModulation(){
        double dt=1.0/1280,stored=20,eta=.94,peak=200;
        double i=AveragedInverterPort.limit(stored,eta,dt,3,peak,160);
        assertTrue(3*i*peak*dt<=stored*eta+1e-8);
        assertEquals(0,AveragedInverterPort.limit(0,.94,dt,3,peak,160));
        assertEquals(400,AveragedInverterPort.peak(400,1000,false));
        assertEquals(200,AveragedInverterPort.peak(400,1000,true));
    }
}
