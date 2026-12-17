package io.github.jvfl2006.industrialelectrodynamics;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativeOwnedGridTest {
    private static UUID id(long n) { return new UUID(0,n); }
    private static CompoundTag fixture(boolean ac) {
        var source = new CompoundTag();
        source.putBoolean("Enabled",true);
        source.putBoolean("EarthReference",false);
        source.putDouble("DC",ac ? 0 : 24);
        source.putDouble("RMS",ac ? 24 : 0);
        source.putDouble("Hz",ac ? 60 : 0);
        source.putDouble("Phase",0);
        source.putDouble("Resistance",.01);
        source.putDouble("TripAmps",10000);
        var s = new CompoundTag(); s.put("IEDSource",source);
        var resistor = new CompoundTag();
        resistor.putDouble("temperature",20);
        resistor.putDouble("dissipated",0);
        resistor.putDouble("damage",0);
        resistor.putDouble("resistance",10);
        var r = new CompoundTag(); r.put("IEDDevice",resistor);
        try(var grid = new EmbeddedPermanentGrid()) {
            grid.editTopology(List.of(),List.of(),List.of(
                new EmbeddedPermanentGrid.Device(id(1),new BlockPos(1,64,0).asLong(),"source",s),
                new EmbeddedPermanentGrid.Device(id(2),new BlockPos(2,64,0).asLong(),"RESISTOR_BANK",r)),
                List.of(new EmbeddedPermanentGrid.Cable(id(3),new EmbeddedPermanentGrid.Terminal(id(1),0),new EmbeddedPermanentGrid.Terminal(id(2),0),.025),
                        new EmbeddedPermanentGrid.Cable(id(4),new EmbeddedPermanentGrid.Terminal(id(1),1),new EmbeddedPermanentGrid.Terminal(id(2),1),.025)));
            return grid.save();
        }
    }

    @Test void detachedEvolutionMatchesSynchronousGrid() throws Exception {
        compare(false);
    }

    @Test void detachedAcEvolutionMatchesSynchronousGrid() throws Exception {
        compare(true);
    }

    @Test void topologyChangesMatchSynchronousGrid() throws Exception {
        var initial = fixture(false);
        var worker = new NativeOwnedGrid(initial,8);
        try(var reference = EmbeddedPermanentGrid.restore(initial.copy())) {
            reference.editTopology(List.of(),List.of(id(3)),List.of(),List.of());
            assertEquals(reference.save(),worker.editTopology(List.of(),List.of(id(3)),List.of(),List.of()).get(20,TimeUnit.SECONDS));
            var cable = new EmbeddedPermanentGrid.Cable(id(5),
                new EmbeddedPermanentGrid.Terminal(id(1),0),
                new EmbeddedPermanentGrid.Terminal(id(2),0),.025);
            reference.editTopology(List.of(),List.of(),List.of(),List.of(cable));
            assertEquals(reference.save(),worker.editTopology(List.of(),List.of(),List.of(),List.of(cable)).get(20,TimeUnit.SECONDS));
            reference.tick(1,128,true);
            assertEquals(reference.save(),worker.advance(1,128,true).get(20,TimeUnit.SECONDS));
        } finally { worker.closeAsync().get(20,TimeUnit.SECONDS); }
    }

    @Test void restartContinuesIdenticalElectricalHistory() throws Exception {
        var initial = fixture(true);
        var first = new NativeOwnedGrid(initial,8);
        CompoundTag saved;
        try {
            for(long tick=1;tick<=5;tick++) first.advance(tick,128,true).get(20,TimeUnit.SECONDS);
            saved = first.checkpoint().get(20,TimeUnit.SECONDS);
        } finally { first.closeAsync().get(20,TimeUnit.SECONDS); }
        var resumed = new NativeOwnedGrid(saved,8);
        try(var reference = EmbeddedPermanentGrid.restore(initial)) {
            for(long tick=1;tick<=10;tick++) {
                reference.tick(tick,128,true);
                if(tick>5) assertPhysicalState(reference.save(),resumed.advance(tick,128,true).get(20,TimeUnit.SECONDS));
            }
        } finally { resumed.closeAsync().get(20,TimeUnit.SECONDS); }
    }

    @Test void lightweightPublicationPreservesElectricalHistory() throws Exception {
        var initial = fixture(true);
        var worker = new NativeOwnedGrid(initial,8);
        try(var reference = EmbeddedPermanentGrid.restore(initial)) {
            for(long tick=1;tick<=10;tick++) {
                reference.tick(tick,128,true);
                var frame = worker.advanceSnapshot(tick,128,true).get(20,TimeUnit.SECONDS);
                assertEquals(tick,frame.tick());
                assertEquals(reference.status(),frame.status());
            }
            assertEquals(reference.save(),worker.checkpoint().get(20,TimeUnit.SECONDS));
        } finally { worker.closeAsync().get(20,TimeUnit.SECONDS); }
    }

    private static void assertPhysicalState(CompoundTag expected, CompoundTag actual) {
        var e = expected.copy();
        var a = actual.copy();
        var ed = e.getList("Devices",10);
        var ad = a.getList("Devices",10);
        assertEquals(ed.size(),ad.size());
        for(int i=0;i<ed.size();i++) {
            var es = ed.getCompound(i).getCompound("State").getCompound("IEDSource");
            var as = ad.getCompound(i).getCompound("State").getCompound("IEDSource");
            for(String key : List.of("DeliveredJ","InternalLossJ")) {
                assertEquals(es.contains(key),as.contains(key));
                if(es.contains(key)) {
                    double x=es.getDouble(key), y=as.getDouble(key);
                    assertTrue(Double.isFinite(x) && Double.isFinite(y));
                    assertEquals(x,y,Math.max(1e-12,Math.abs(x)*1e-12),key);
                    es.remove(key); as.remove(key);
                }
            }
        }
        for(int i=0;i<ed.size();i++){
            var es=ed.getCompound(i).getCompound("State").getCompound("IEDDevice");
            var as=ad.getCompound(i).getCompound("State").getCompound("IEDDevice");
            // Accumulated physical quantities can legitimately differ by
            // a few ULPs after rebuilding the matrix on a new owner.
            for(String key:List.of("dissipated","temperature","damage","resistorSolvedSeconds")){
                assertEquals(es.contains(key),as.contains(key));
                if(es.contains(key)){
                    double x=es.getDouble(key),y=as.getDouble(key);
                    assertTrue(Double.isFinite(x)&&Double.isFinite(y));
                    assertEquals(x,y,Math.max(1e-12,Math.abs(x)*1e-12),key);
                    es.remove(key);as.remove(key);
                }
            }
        }
        assertEquals(e,a);
    }

    private static void addIndependentPair(EmbeddedPermanentGrid grid,long offset,boolean ac){
        var devices=fixture(ac).getList("Devices",10);
        var source=devices.getCompound(0).getCompound("State");
        var resistor=devices.getCompound(1).getCompound("State");
        grid.editTopology(List.of(),List.of(),List.of(
                new EmbeddedPermanentGrid.Device(id(offset+1),new BlockPos((int)offset+1,64,0).asLong(),"source",source),
                new EmbeddedPermanentGrid.Device(id(offset+2),new BlockPos((int)offset+2,64,0).asLong(),"RESISTOR_BANK",resistor)),
            List.of(new EmbeddedPermanentGrid.Cable(id(offset+3),new EmbeddedPermanentGrid.Terminal(id(offset+1),0),new EmbeddedPermanentGrid.Terminal(id(offset+2),0),.025),
                new EmbeddedPermanentGrid.Cable(id(offset+4),new EmbeddedPermanentGrid.Terminal(id(offset+1),1),new EmbeddedPermanentGrid.Terminal(id(offset+2),1),.025)));
    }
    @Test void parallelIndependentIslandsPreserveAcceptedHistories(){
        try(var sequential=new EmbeddedPermanentGrid(0);var parallel=new EmbeddedPermanentGrid(2)){
            for(var grid:List.of(sequential,parallel)){
                addIndependentPair(grid,10,true);
                addIndependentPair(grid,20,false);
            }
            for(long tick=1;tick<=4;tick++){
                sequential.tick(tick,128,true);
                parallel.tick(tick,128,true);
                assertTrue(parallel.activeIslandsConvergedLastTick());
                assertEquals(2,parallel.lastWorkload().parallelIslands());
                assertEquals(0,sequential.lastWorkload().parallelIslands());
                assertPhysicalState(sequential.save(),parallel.save());
            }
        }
    }
    @Test void dormantSourceFreeIslandSkipsOnlyNoOpMicrosteps(){
        try(var grid=new EmbeddedPermanentGrid(0)){
            var resistor=fixture(false).getList("Devices",10).getCompound(1).getCompound("State");
            grid.editTopology(List.of(),List.of(),List.of(new EmbeddedPermanentGrid.Device(
                id(30),new BlockPos(30,64,0).asLong(),"RESISTOR_BANK",resistor)),List.of());
            grid.tick(1,128,false);
            assertTrue(grid.activeIslandsConvergedLastTick());
            assertEquals(128,grid.lastWorkload().idleMicrosteps());
            assertEquals(0,grid.lastWorkload().attemptedSubsteps());
        }
    }

    @Test void productionAuthorityAcceptsAsyncIntervalExactlyOnce(){
        var initial=fixture(true);
        try(var authority=new NativeAuthoritySavedData();var sequential=EmbeddedPermanentGrid.restore(initial)){
            authority.commit(initial,id(100),0);
            var coordinator=Thread.currentThread();
            int[] calls={0,0};
            assertTrue(authority.submitAdvance(1,128,true,g->{
                assertSame(coordinator,Thread.currentThread());
                assertTrue(g.activeIslandsConvergedLastTick());
                calls[0]++;
            },()->{assertSame(coordinator,Thread.currentThread());calls[1]++;}));
            assertTrue(authority.hasPending());
            assertEquals(0,authority.totalTicks());
            assertEquals(initial,authority.checkpoint());
            assertFalse(authority.submitAdvance(2,128,true,g->{},()->{}));
            assertTrue(authority.finishPending(true));
            assertArrayEquals(new int[]{1,1},calls);
            assertFalse(authority.finishPending(false));
            assertFalse(authority.submitAdvance(1,128,true,g->{},()->{}));
            assertEquals(1,authority.totalTicks());
            sequential.tick(1,128,true);
            assertPhysicalState(sequential.save(),authority.checkpoint());
            assertEquals(1,authority.asyncTiming().accepted());
        }
    }
    @Test void cachedGridAccessAndSaveDrainTheOutstandingInterval(){
        try(var authority=new NativeAuthoritySavedData()){
            authority.commit(fixture(false),id(101),0);
            var previouslyObtained=authority.grid();
            int[] accepted={0};
            assertTrue(authority.submitAdvance(1,128,true,g->{},()->accepted[0]++));
            // A cached coordinator handle returns the last confirmed projection
            // without waiting for or exposing the in-progress numerical state.
            assertEquals(0,previouslyObtained.status().solvedTicks());
            assertEquals(0,accepted[0]);
            assertTrue(previouslyObtained.permanentlyOwned());
            assertTrue(authority.finishPending(true));
            assertEquals(1,previouslyObtained.status().solvedTicks());
            assertEquals(1,accepted[0]);
            assertTrue(previouslyObtained.permanentlyOwned());
            assertTrue(authority.submitAdvance(2,128,true,g->{},()->accepted[0]++));
            var saved=authority.save(new CompoundTag());
            assertEquals(2,saved.getLong("TotalTicks"));
            assertEquals(2,accepted[0]);
            assertFalse(authority.hasPending());
        }
    }

    @Test void stagedSamplesExecuteInOrderOnAuthorityOwner(){
        try(var worker=new NativeAuthorityTickWorker()){
            var coordinator=Thread.currentThread();
            var seen=new java.util.ArrayList<Integer>();
            worker.stage(()->{assertNotSame(coordinator,Thread.currentThread());seen.add(1);});
            worker.stage(()->seen.add(2));
            assertTrue(seen.isEmpty());
            assertEquals(java.util.List.of(1,2),worker.call(()->java.util.List.copyOf(seen)));
            assertEquals(2,worker.call(()->seen.size()).intValue());
        }
    }

    private void compare(boolean ac) throws Exception {
        var initial = fixture(ac);
        var worker = new NativeOwnedGrid(initial,8);
        try(var reference = EmbeddedPermanentGrid.restore(initial.copy())) {
            initial.putString("callerMutation","not shared");
            for(long tick=1;tick<=5;tick++) {
                reference.tick(tick,128,true);
                assertTrue(reference.activeIslandsConvergedLastTick());
                var actual = worker.advance(tick,128,true).get(20,TimeUnit.SECONDS);
                assertEquals(reference.save(),actual);
                actual.putString("callerMutation","not shared");
                assertEquals(reference.save(),worker.checkpoint().get(20,TimeUnit.SECONDS));
            }
            assertThrows(java.util.concurrent.ExecutionException.class,
                () -> worker.advance(5,128,true).get(20,TimeUnit.SECONDS));
            var checkpoint = worker.checkpoint().get(20,TimeUnit.SECONDS);
            var reopened = new NativeOwnedGrid(checkpoint,8);
            try {
                assertEquals(checkpoint,reopened.checkpoint().get(20,TimeUnit.SECONDS));
            } finally { reopened.closeAsync().get(20,TimeUnit.SECONDS); }
        } finally { worker.closeAsync().get(20,TimeUnit.SECONDS); }
    }
}

