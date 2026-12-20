package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.*;
import net.minecraft.nbt.*;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.jvfl2006.industrialelectrodynamics.ReliabilityExpandedAuditTest.*;
import static io.github.jvfl2006.industrialelectrodynamics.DeepNumericalContainmentTest.*;

class RenewedSixTest {
    static void meters(EmbeddedPermanentGrid g){
        g.monitorCable(id(101));g.monitorCable(id(109));
        g.connectInstrument(id(900),new EmbeddedDM300Session.Spec(DM300Mode.DCV,
            new EmbeddedPermanentGrid.Terminal(id(1),0),new EmbeddedPermanentGrid.Terminal(id(1),1),null,false,1,1));
    }
    @Test void monitoredStormRollback(){
        try(var g=new EmbeddedPermanentGrid(2);var ref=new EmbeddedPermanentGrid(0)){
            five(g);five(ref);meters(g);meters(ref);
            for(int t=1;t<=25;t++){g.tick(t,32);ref.tick(t,32);}
            assertTrue(g.meterReading(id(109)).isPresent());
            var before=joules(g.save(),1);
            assertTrue(g.lightning(new EmbeddedPermanentGrid.Terminal(id(1),0),new EmbeddedPermanentGrid.Terminal(id(1),1),false));
            var release=new CountDownLatch(1);var entered=new AtomicReference<String>();
            hook(network(g,1),r->{
                entered.set(Thread.currentThread().getName());
                try{release.await(10,TimeUnit.SECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}
            });
            try{
                g.tick(26,32);ref.tick(26,32);
                assertEquals("IED-island-worker",entered.get());
                assertEquals(1,g.retiredNumericalCount());assertEquals(before,joules(g.save(),1));
                assertEquals(ref.meterReading(id(109)),g.meterReading(id(109)));
                assertTrue(g.meterReading(id(101)).isEmpty());assertTrue(g.readInstrument(id(900)).isPresent());
                g.tick(27,32);ref.tick(27,32);
                assertTrue(joules(g.save(),1)>before);assertEquals(joules(ref.save(),9),joules(g.save(),9),1e-7);
            }finally{release.countDown();}
        }
    }
    @Test void allFamiliesScheduled(){
        try(var g=new EmbeddedPermanentGrid(2)){
            populate(g,true);
            var tag=new CompoundTag();var ac=new CompoundTag();ac.putDouble("voltageLimit",50000);tag.put("IEDGenerator",ac);
            g.putDevice(new EmbeddedPermanentGrid.Device(id(6),800,EmbeddedGeneratorDevices.AC_SINGLE,tag));
            g.generatorDrive(id(6),1800,1000,244,.5);
            g.tick(1,32);
            assertEquals(g.status().islands(),g.lastWorkload().parallelIslands());
            assertFalse(g.suspended(id(3)));assertTrue(joules(g.save(),3)>0);
        }
    }
    @Test void fixedPoolUnderRepeatedPressure()throws Exception{
        try(var g=new EmbeddedPermanentGrid(2)){
            five(g);g.tick(0,32);
            var release=new CountDownLatch(1);
            try{
                for(int i=0;i<4;i++){
                    hook(network(g,1),r->{
                        while(release.getCount()>0)try{release.await();}catch(InterruptedException ignored){}
                    });
                    g.tick(i+1,32);
                }
                assertEquals(4,g.retiredNumericalCount());double before=joules(g.save(),9);
                for(int i=5;i<40;i++)g.tick(i,32);
                assertTrue(joules(g.save(),9)>before);assertFalse(g.suspended(id(9)));
                assertEquals(4,g.retiredNumericalCount());
            }finally{release.countDown();}
            long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(3);
            while(g.retiredNumericalCount()>0&&System.nanoTime()<end)Thread.sleep(2);
            assertEquals(0,g.retiredNumericalCount());g.tick(40,32);assertFalse(g.suspended(id(1)));
        }
    }
}
