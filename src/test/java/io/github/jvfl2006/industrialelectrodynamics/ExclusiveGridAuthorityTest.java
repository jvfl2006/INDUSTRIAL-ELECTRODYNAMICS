package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ExclusiveGridAuthorityTest {
    private static UUID id(long n){return new UUID(0,n);}
    private static CompoundTag fixture(){
        try(var g=new EmbeddedPermanentGrid()){
            var c=new CompoundTag();c.putBoolean("Enabled",true);c.putBoolean("EarthReference",false);
            c.putDouble("DC",24);c.putDouble("RMS",0);c.putDouble("Hz",0);c.putDouble("Phase",0);c.putDouble("Resistance",.25);c.putDouble("TripAmps",1000);
            var source=new CompoundTag();source.put("IEDSource",c);
            var r=new CompoundTag();r.putDouble("resistance",10);r.putDouble("temperature",20);r.putDouble("dissipated",0);r.putDouble("damage",0);
            var load=new CompoundTag();load.put("IEDDevice",r);
            g.importAll(List.of(new EmbeddedPermanentGrid.Device(id(1),0,"source",source),new EmbeddedPermanentGrid.Device(id(2),1,"RESISTOR_BENCH",load)),
                List.of(new EmbeddedPermanentGrid.Cable(id(11),new EmbeddedPermanentGrid.Terminal(id(1),0),new EmbeddedPermanentGrid.Terminal(id(2),0),.01),
                new EmbeddedPermanentGrid.Cable(id(12),new EmbeddedPermanentGrid.Terminal(id(1),1),new EmbeddedPermanentGrid.Terminal(id(2),1),.01)));
            return g.save();
        }
    }
    @Test void exclusiveTicksAdvanceOneSolverAndLeaveLegacyCheckpointUnmodified(){
        var source=fixture();var frozen=source.copy();var calls=new AtomicInteger();var legacy=new AtomicInteger();
        try(var trial=new ExclusiveGridAuthority()){
            trial.request(4,64);
            for(long t=10;t<14;t++){
                if(!trial.intercept(t,()->{calls.incrementAndGet();return source;},()->{},true))legacy.incrementAndGet();
                assertTrue(trial.suppressed(t));assertNotNull(trial.activeGrid(t));
                assertTrue(trial.intercept(t,()->{throw new AssertionError("duplicate capture");},()->{throw new AssertionError("duplicate verification");},true));
                assertEquals(t-9,trial.activeGrid(t).status().solvedTicks());
                assertEquals(24/10.27,trial.activeGrid(t).cableCurrent(id(11)).orElseThrow(),.01);
            }
            assertEquals(1,calls.get());assertEquals(0,legacy.get());assertEquals(4,trial.solved());
            assertEquals(ExclusiveGridAuthority.Phase.COMPLETE,trial.phase());assertEquals(frozen,source);assertEquals(frozen,trial.initial());
            assertNotEquals(trial.initial(),trial.result());
            try(var direct=EmbeddedPermanentGrid.restore(frozen)){
                for(long t=10;t<14;t++)direct.tick(t,64);
                assertEquals(direct.save(),trial.result());
            }
            assertFalse(trial.intercept(14,()->{throw new AssertionError();},()->{},true));legacy.incrementAndGet();
            trial.retire(14);assertFalse(trial.suppressed(14));assertNull(trial.activeGrid(14));assertEquals(1,legacy.get());
        }
    }
    @Test void rejectedPreflightDoesNotSuppressLegacyOrChangeCheckpoint(){
        try(var trial=new ExclusiveGridAuthority()){
            trial.request(2,32);
            assertFalse(trial.intercept(1,()->{throw new AssertionError("must not build");},()->{throw new IllegalStateException("foreign endpoint");},true));
            assertEquals(ExclusiveGridAuthority.Phase.ABORTED,trial.phase());assertFalse(trial.suppressed(1));assertNull(trial.result());assertEquals(0,trial.solved());
        }
    }
    @Test void cancellationAfterNativeStepKeepsSameTickFenceAndReleasesOnNextTick(){
        try(var trial=new ExclusiveGridAuthority()){
            trial.request(3,64);assertTrue(trial.intercept(20,ExclusiveGridAuthorityTest::fixture,()->{},true));
            trial.cancel("world changed");
            assertTrue(trial.suppressed(20));assertNull(trial.activeGrid(20));assertTrue(trial.intercept(20,ExclusiveGridAuthorityTest::fixture,()->{},true));
            assertEquals(1,trial.solved());assertNotNull(trial.result());
            assertFalse(trial.intercept(21,ExclusiveGridAuthorityTest::fixture,()->{},true));assertFalse(trial.suppressed(21));
        }
    }
    @Test void changedTopologyAbortsBeforeAnotherNativeStepAndPreservesLastEvidence(){
        try(var trial=new ExclusiveGridAuthority()){
            trial.request(3,64);assertTrue(trial.intercept(1,ExclusiveGridAuthorityTest::fixture,()->{},true));
            var last=trial.result();
            assertFalse(trial.intercept(2,ExclusiveGridAuthorityTest::fixture,()->{throw new IllegalStateException("different graph");},true));
            assertEquals(ExclusiveGridAuthority.Phase.ABORTED,trial.phase());assertEquals(1,trial.solved());assertEquals(last,trial.result());
        }
    }
    @Test void journalRoundTripCannotAuthorizeStartupAndReadAccessFailsClosed(){
        try(var trial=new ExclusiveGridAuthority()){
            trial.request(2,64);assertTrue(trial.intercept(5,ExclusiveGridAuthorityTest::fixture,()->{},true));
            var j=new NativeAuthorityJournal();j.update(trial,100);
            var tag=j.save(new CompoundTag());var read=NativeAuthorityJournal.load(tag);
            assertEquals(tag,read.record());assertEquals("NATIVE",tag.getString("Phase"));
            try(var restarted=new ExclusiveGridAuthority()){assertEquals(ExclusiveGridAuthority.Phase.LEGACY,restarted.phase());assertNull(restarted.activeGrid(5));}
            var location=new io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess.Location("minecraft:overworld",0,0,0);
            assertTrue(new NativeAuthorityReadAccess(trial.activeGrid(5)).source(location).snapshot().isPresent());
            var unavailable=new NativeAuthorityReadAccess(null);assertTrue(unavailable.source(location).snapshot().isEmpty());assertFalse(unavailable.graph().available());
            assertEquals(io.github.jvfl2006.industrialelectrodynamics.api.DeviceReadAccess.Origin.NONE,unavailable.device(location).origin());
        }
    }
    @Test void durableAuthorityCommitsAndRestoresWithoutReopeningLegacy(){
        var initial=fixture();var generation=id(500);
        try(var saved=new NativeAuthoritySavedData()){
            assertFalse(saved.owns());saved.commit(initial,generation,10);
            assertTrue(saved.owns());assertTrue(saved.healthy());
            assertFalse(saved.advance(10,64,true)); // cutover happens after the old tick
            for(long t=11;t<=15;t++){assertTrue(saved.advance(t,64,true));assertFalse(saved.advance(t,64,true));}
            assertEquals(5,saved.totalTicks());assertEquals(initial,saved.initial());assertNotEquals(initial,saved.checkpoint());
            var snapshot=saved.save(new CompoundTag());
            try(var restored=NativeAuthoritySavedData.load(snapshot)){
                assertTrue(restored.owns());assertTrue(restored.healthy());assertEquals(generation,restored.generation());
                assertEquals(5,restored.restoredTicks());assertEquals(saved.checkpoint(),restored.checkpoint());
                assertTrue(restored.advance(1,64,true));assertEquals(6,restored.totalTicks());
                assertThrows(IllegalStateException.class,()->restored.commit(initial,id(501),2));
            }
        }
    }
    @Test void committedFrameIsDetachedAndProjectsTheExactSavedDevice(){
        try(var saved=new NativeAuthoritySavedData()){
            saved.commit(fixture(),id(500),0);
            assertTrue(saved.advance(1,64,true));
            var first=saved.checkpoint();
            var source=first.getList("Devices",10).getCompound(0).getCompound("State");
            assertEquals(source,saved.projectDevice(0,id(1),"source").orElseThrow());
            saved.projectDevice(0,id(1),"source").orElseThrow().remove("IEDSource");
            assertEquals(source,saved.projectDevice(0,id(1),"source").orElseThrow());
            var detached=saved.grid().captureCheckpoint();
            assertEquals(first,detached.materialize());
            assertTrue(saved.advance(2,64,true));
            assertEquals(first,detached.materialize());
            assertNotEquals(first,saved.checkpoint());
            var accepted=saved.checkpoint();
            // A failure after model advance must retain the prior frame.
            assertFalse(saved.advance(3,64,true,g->{throw new IllegalStateException("test settlement failure");}));
            assertEquals(accepted,saved.checkpoint());
            assertEquals(accepted,saved.save(new CompoundTag()).getCompound("Grid"));
        }
    }
    @Test void committedFailureAndCorruptionStayExclusiveAndPreserveLastGoodState(){
        try(var saved=new NativeAuthoritySavedData()){
            saved.commit(fixture(),id(500),0);assertTrue(saved.advance(1,64,true));
            var last=saved.checkpoint();saved.fail("device removed");
            assertTrue(saved.owns());assertFalse(saved.healthy());assertNull(saved.grid());assertFalse(saved.advance(2,64,true));
            try(var restored=NativeAuthoritySavedData.load(saved.save(new CompoundTag()))){
                assertTrue(restored.owns());assertFalse(restored.healthy());assertEquals(last,restored.checkpoint());
            }
            var corrupted=saved.save(new CompoundTag());corrupted.getCompound("Grid").remove("Cables");
            try(var rejected=NativeAuthoritySavedData.load(corrupted)){
                assertTrue(rejected.owns());assertFalse(rejected.healthy());assertEquals(corrupted,rejected.save(new CompoundTag()));assertFalse(rejected.advance(2,64,true));
            }
        }
    }
    @Test void numericalRecoveryPreservesTopologyAndDisablesAcUntilExplicitEnable(){
        CompoundTag initial;
        try(var g=new EmbeddedPermanentGrid()){
            var r=new CompoundTag();r.putDouble("resistance",100);r.putDouble("temperature",20);r.putDouble("dissipated",0);r.putDouble("damage",0);
            var load=new CompoundTag();load.put("IEDDevice",r);
            g.importAll(List.of(new EmbeddedPermanentGrid.Device(id(1),0,EmbeddedGeneratorDevices.AC_SINGLE,new CompoundTag()),
                new EmbeddedPermanentGrid.Device(id(2),1,"RESISTOR_BENCH",load)),List.of(
                new EmbeddedPermanentGrid.Cable(id(11),new EmbeddedPermanentGrid.Terminal(id(1),0),new EmbeddedPermanentGrid.Terminal(id(2),0),.01),
                new EmbeddedPermanentGrid.Cable(id(12),new EmbeddedPermanentGrid.Terminal(id(1),1),new EmbeddedPermanentGrid.Terminal(id(2),1),.01)));
            initial=g.save();
        }
        try(var saved=new NativeAuthoritySavedData()){
            saved.commit(initial,id(500),0);
            saved.fail("native solve: native island did not converge");
            try(var restored=NativeAuthoritySavedData.load(saved.save(new CompoundTag()))){
                assertFalse(restored.healthy());assertEquals(1,restored.recoverNonConvergence());
                assertTrue(restored.healthy());assertEquals(id(500),restored.generation());
                assertEquals(2,restored.grid().status().devices());assertEquals(2,restored.grid().status().cables());
                assertFalse(restored.grid().livePanel(id(1)).getBoolean("enabled"));
                assertEquals(initial,restored.initial());
                assertThrows(IllegalStateException.class,restored::recoverNonConvergence);
            }
        }
        try(var saved=new NativeAuthoritySavedData()){
            saved.commit(fixture(),id(500),0);saved.fail("device removed");
            assertThrows(IllegalStateException.class,saved::recoverNonConvergence);
            assertFalse(saved.healthy());
        }
    }
    @Test void invalidCandidateCannotGrantAuthority(){
        try(var data=new NativeAuthoritySavedData()){
            assertThrows(IllegalArgumentException.class,()->data.commit(new CompoundTag(),id(500),1));
            assertFalse(data.owns());assertFalse(data.advance(2,64,true));
        }
    }
    @Test void unreadableAuthorityFileNeverFallsBackOrOverwrites(){
        try(var store=new NativeAuthoritySavedData()){
            store.unreadableCheckpoint();assertTrue(store.owns());assertFalse(store.healthy());assertFalse(store.isDirty());
            assertThrows(IllegalStateException.class,()->store.save(new CompoundTag()));assertFalse(store.advance(1,64,true));
        }
    }
}
