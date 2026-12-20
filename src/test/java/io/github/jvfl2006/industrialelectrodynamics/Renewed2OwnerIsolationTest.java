package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.jvfl2006.industrialelectrodynamics.ReliabilityExpandedAuditTest.*;

class Renewed2OwnerIsolationTest {
    private static EmbeddedPermanentGrid.Device ground(long id,int x,int z,double quality){
        var c=new CompoundTag();c.putDouble("heat",0);c.putDouble("stress",0);
        c.putDouble("fuseHeat",0);c.putDouble("loss",0);c.putDouble("insulationWear",0);c.putDouble("limit",500);
        new GroundElectrodeState(quality,true).write(c);
        var state=new CompoundTag();state.put("IEDGrid",c);
        return new EmbeddedPermanentGrid.Device(id(id),new BlockPos(x,64,z).asLong(),"grid:GROUND",state);
    }
    private static EmbeddedPermanentGrid.Device source24(long n,int z){
        var s=source(n,z);var state=s.state();state.getCompound("IEDSource").putDouble("DC",24);
        return new EmbeddedPermanentGrid.Device(s.id(),s.position(),s.type(),state);
    }
    @Test void independentFiniteEarthReturnsDoNotShareSuspension(){
        try(var g=new EmbeddedPermanentGrid(4)){
            g.importAll(List.of(source24(1,0),resistor(2,10),ground(5,1,0,1),ground(6,1,10,.5),
                source24(3,30),resistor(4,40),ground(7,1,30,1),ground(8,1,40,.5)),
                List.of(cable(11,1,0,2,0,.01),cable(12,1,1,5,0,.01),cable(15,2,1,6,0,.01),
                    cable(13,3,0,4,0,.01),cable(14,3,1,7,0,.01),cable(16,4,1,8,0,.01)));
            assertEquals(2,g.status().islands());
            for(int t=0;t<20;t++)g.tick(t,8);
            double expected=24/(100+2+4+.25+.03);
            assertEquals(expected,Math.abs(g.cableCurrent(id(11)).orElseThrow()),.003);
            assertEquals(expected,Math.abs(g.cableCurrent(id(13)).orElseThrow()),.003);
            g.suspendIsland(id(1));
            assertFalse(g.suspended(id(3)));
            g.tick(20,8);
            assertEquals(expected,Math.abs(g.cableCurrent(id(13)).orElseThrow()),.003);
            try(var restored=EmbeddedPermanentGrid.restore(g.save())){
                assertEquals(2,restored.status().islands());assertFalse(restored.suspended(id(3)));
                restored.tick(21,8);
                assertEquals(expected,Math.abs(restored.cableCurrent(id(13)).orElseThrow()),.003);
            }
        }
    }
    @Test void actualMetalLinkStillCombinesGroundedCircuits(){
        try(var g=new EmbeddedPermanentGrid(4)){
            populate(g,false);g.configureSourceEarth(id(1),true,.8);g.configureSourceEarth(id(3),true,.8);
            assertEquals(2,g.status().islands());
            g.setWorldConnections(List.of(new NativeEarthTopology.Contact(
                new EmbeddedPermanentGrid.Terminal(id(1),1),new EmbeddedPermanentGrid.Terminal(id(3),1))),Map.of());
            assertEquals(1,g.status().islands());
        }
    }
    @Test void timedOutSynchronousCommandFencesOldOwnerAndPreservesEnergy()throws Exception{
        try(var o=owner()){
            var old=(NativeAuthorityTickWorker)field(o,"tickWorker");var before=o.checkpoint();
            var entered=new CountDownLatch(1);var release=new CountDownLatch(1);var ran=new AtomicBoolean();
            var oldGrid=o.grid();
            try{
                old.stage(()->{entered.countDown();try{release.await(5,TimeUnit.SECONDS);}
                    catch(InterruptedException ex){Thread.currentThread().interrupt();}});
                long start=System.nanoTime();
                assertThrows(IllegalStateException.class,()->old.call(()->{ran.set(true);oldGrid.removeDevice(id(2));return null;}));
                assertTrue(entered.await(1,TimeUnit.SECONDS));
                assertTrue(System.nanoTime()-start<TimeUnit.SECONDS.toNanos(2),"bounded owner recovery");
                assertTrue(o.healthy());assertEquals(before,o.checkpoint());
                assertNotSame(oldGrid,o.grid());
                assertThrows(IllegalStateException.class,()->old.call(()->null));
                double energyBefore=energy(o);assertTrue(advance(o,2));assertTrue(energy(o)>energyBefore);
                release.countDown();
                assertTrue(((ThreadPoolExecutor)field(old,"executor")).awaitTermination(3,TimeUnit.SECONDS));
                assertFalse(ran.get(),"revoked staged command must not execute");
                assertTrue(o.grid().deviceSpec(id(2)).isPresent());
            }finally{release.countDown();}
        }
    }
    @Test void stalledDetachedEditIsRejectedWithoutManualWatchdogInjection()throws Exception{
        try(var o=owner()){
            var entered=new CountDownLatch(1);var release=new CountDownLatch(1);
            var callbacks=new AtomicInteger();var rejected=new AtomicInteger();double before=energy(o);
            var oldGrid=o.grid();
            assertTrue(o.queueEdit(g->{entered.countDown();try{if(release.await(5,TimeUnit.SECONDS))g.removeDevice(id(2));}
                catch(InterruptedException ex){Thread.currentThread().interrupt();}},e->{callbacks.incrementAndGet();if(e!=null)rejected.incrementAndGet();}));
            try{
                o.finishPending(false);assertTrue(entered.await(2,TimeUnit.SECONDS));
                long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(2);
                while(o.editing()&&System.nanoTime()<deadline){Thread.sleep(10);o.finishPending(false);}
                assertFalse(o.editing());assertTrue(o.healthy());assertNotSame(oldGrid,o.grid());
                assertEquals(1,callbacks.get());assertEquals(1,rejected.get());
                assertTrue(advance(o,2));assertTrue(energy(o)>before);assertTrue(o.grid().deviceSpec(id(2)).isPresent());
            }finally{release.countDown();}
        }
    }
}
