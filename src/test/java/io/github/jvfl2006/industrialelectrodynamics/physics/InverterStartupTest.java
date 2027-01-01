package io.github.jvfl2006.industrialelectrodynamics.physics;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class InverterStartupTest {
    @Test void prechargeThenSoftStartBothVariants(){
        double dt=1.0/1280;
        for(boolean three:new boolean[]{false,true}){
            var c=new InverterStartup();double capacity=three?5000:2000,energy=0;
            assertEquals(0,c.command(0,0,capacity,127,three,160,.94,dt).chargeA());
            boolean live=false;
            for(int k=0;k<1280;k++){
                var cmd=c.command(520,energy,capacity,127,three,160,.94,dt);
                if(energy<capacity*.05){assertEquals(0,cmd.peak());assertTrue(cmd.chargeA()<=5);}
                double p=cmd.peak()>0?200:0;
                double limit=AveragedInverterPort.limit(energy,.94,dt,three?3:1,cmd.peak(),160);
                double export=Math.min(p*dt,energy*.94);
                var step=ConverterEnergy.step(energy,capacity,520*cmd.chargeA()*dt,export,.94);
                assertEquals(export,step.deliveredJ(),1e-9);
                assertTrue(energy+520*cmd.chargeA()*dt>=step.storedJ()+step.deliveredJ()-1e-8);
                energy=step.storedJ();c.solved(dt,export/dt);
                if(cmd.peak()>170){live=true;assertTrue(limit>0);}
            }
            assertTrue(live);
        }
    }
    @Test void recoverFromTransientButTripOnSustainedFailure(){
        var c=new InverterStartup();double dt=1.0/1280;
        for(int i=0;i<5;i++)assertFalse(c.failed(dt));
        c.solved(dt,0);
        assertEquals(0,c.failedSeconds());
        for(int i=0;i<190;i++)assertFalse(c.failed(dt));
        assertFalse(c.failed(dt));
        boolean timeout=c.failed(dt);if(!timeout)timeout=c.failed(dt);assertTrue(timeout);
    }

    @Test void sustainsExcitationLoadWithoutPrechargeLoop(){
        double dt=1.0/1280;
        var c=new InverterStartup();
        double capacity=5000, energy=0;
        boolean reachedRunning=false;
        for(int k=0;k<2560;k++){
            var cmd=c.command(245,energy,capacity,60,true,160,.94,dt);
            double p=cmd.peak()>0?1600:0;
            double export=Math.min(p*dt,energy*.94);
            var step=ConverterEnergy.step(energy,capacity,245*cmd.chargeA()*dt,export,.94);
            energy=step.storedJ();
            c.solved(dt,export/dt);
            if("RUNNING".equals(cmd.status()))reachedRunning=true;
            if(reachedRunning)assertEquals("RUNNING",cmd.status());
        }
        assertTrue(reachedRunning);
    }
}
