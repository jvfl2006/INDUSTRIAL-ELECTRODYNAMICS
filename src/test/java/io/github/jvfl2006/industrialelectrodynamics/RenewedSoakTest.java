package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.jvfl2006.industrialelectrodynamics.ReliabilityExpandedAuditTest.*;
import static io.github.jvfl2006.industrialelectrodynamics.DeepNumericalContainmentTest.*;

@EnabledIfEnvironmentVariable(named="IED_SOAK",matches="1")
class RenewedSoakTest {
    static void continuousLoad(EmbeddedPermanentGrid g){
        for(int i=1;i<=9;i+=2){
            g.configureSource(id(i),new io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings(true,24,0,0,0,.25,100));
            g.configureResistor(id(i+1),1000);
        }
    }
    @Test void longRun(){
        try(var g=new EmbeddedPermanentGrid(4)){
            five(g);continuousLoad(g);long start=System.nanoTime();double j=0;int completed=0;
            for(int t=1;t<=1000000;t++){
                g.tick(t,4);
                if(t%10000==0){
                    double now=joules(g.save(),9);assertTrue(Double.isFinite(now)&&now-j>275&&now-j<300,"delivered J over 10000 ticks="+(now-j));
                    assertEquals(0,g.suspendedIslandCount());assertEquals(t,g.status().solvedTicks());
                    j=now;completed=t;System.out.println("IED_SOAK ticks="+t+" J="+j+" sec="+(System.nanoTime()-start)/1e9);
                }
            }
            assertEquals(1000000,completed);
        }
    }
    @Test void churn()throws Exception{
        var g=new EmbeddedPermanentGrid(4);int faults=0,edits=0,cycles=0,loads=0;double control=0;
        try{
            five(g);continuousLoad(g);
            for(int t=1;t<=10000;t++){
                for(int n=0;n<(t%2==0?3:2);n++){
                    g.disconnect(id(101));g.connect(cable(101,1,0,2,0,.25));edits+=2;
                }
                g.viewPresent(id(1),true);g.viewPresent(id(1),false);cycles++;
                var fired=new AtomicBoolean();
                hook(network(g,3),r->{fired.set(true);r.add(0,Double.NaN);});
                g.tick(t,16);assertTrue(fired.get());faults++;
                assertFalse(g.suspended(id(9)));assertFalse(g.status().faulted());
                if(t%10==0){
                    var old=g;var cp=old.save();double j=joules(cp,9);assertTrue(j-control>.27&&j-control<.30&&Double.isFinite(j));control=j;
                    var bytes=new java.io.ByteArrayOutputStream();NbtIo.writeCompressed(cp,bytes);
                    g=EmbeddedPermanentGrid.restore(NbtIo.readCompressed(new java.io.ByteArrayInputStream(bytes.toByteArray())));old.close();
                    assertEquals(j,joules(g.save(),9));loads++;
                }
            }
            System.out.println("IED_CHURN faults="+faults+" edits="+edits+" residency="+cycles+" nbt="+loads+" J="+control);
            assertEquals(10000,faults);assertEquals(50000,edits);assertEquals(10000,cycles);assertEquals(1000,loads);
        }finally{g.close();}
    }
    @Test void held500()throws Exception{
        try(var g=new EmbeddedPermanentGrid(4)){
            five(g);g.tick(0,32);
            for(int t=1;t<=500;t++){
                var release=new CountDownLatch(1);var entered=new AtomicBoolean();
                double j=joules(g.save(),9);var target=1+2*(t%4);
                hook(network(g,target),r->{entered.set(true);try{release.await(5,TimeUnit.SECONDS);}catch(InterruptedException ex){Thread.currentThread().interrupt();}});
                try{
                    g.tick(t,32);assertTrue(entered.get());assertTrue(g.suspended(id(target)));
                    assertEquals(1,g.retiredNumericalCount());assertTrue(joules(g.save(),9)>j);assertFalse(g.suspended(id(9)));
                }finally{release.countDown();}
                long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(2);
                while(g.retiredNumericalCount()!=0&&System.nanoTime()<deadline)Thread.sleep(1);
                assertEquals(0,g.retiredNumericalCount());
                if(t%50==0)System.out.println("IED_HOLDS count="+t);
            }
        }
    }
}
