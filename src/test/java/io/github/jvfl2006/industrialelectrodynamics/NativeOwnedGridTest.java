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

    @Test void obsoleteLeaseQuarantineRecoversExactAcceptedGraph(){
        try(var authority=new NativeAuthoritySavedData()){
            authority.commit(fixture(false),id(101),0);
            assertTrue(authority.advance(1,128,true));
            var checkpoint=authority.checkpoint();
            authority.fail("native solve: native device identity or resident lease mismatch");
            var saved=authority.save(new CompoundTag());
            try(var recovered=NativeAuthoritySavedData.load(saved)){
                assertTrue(recovered.healthy());
                assertEquals(id(101),recovered.generation());
                assertEquals(1,recovered.totalTicks());
                assertEquals(checkpoint,recovered.checkpoint());
                assertTrue(recovered.isDirty());
                assertTrue(recovered.advance(2,128,true));
            }
            saved.putString("Failure","native solve: native island did not converge");
            try(var rejected=NativeAuthoritySavedData.load(saved)){
                assertFalse(rejected.healthy());
                assertEquals(checkpoint,rejected.checkpoint());
            }
        }
    }

    @Test void residentLeaseRebindPreservesGraphAndRejectsWrongIdentity(){
        try(var data=EmbeddedGridSavedData.load(fixture(false));
            var owner=new NativeDeviceViewOwner<Object>(data)){
            long position=new BlockPos(1,64,0).asLong();
            var original=new Object();var replacement=new Object();
            owner.attach(position,new NativeDeviceViewOwner.View<>(id(1),original));
            var checkpoint=data.save(new CompoundTag());
            assertThrows(IllegalArgumentException.class,()->owner.rebind(position,new NativeDeviceViewOwner.View<>(id(2),replacement)));
            assertTrue(owner.matches(position,id(1),original));
            owner.rebind(position,new NativeDeviceViewOwner.View<>(id(1),replacement));
            assertTrue(owner.matches(position,id(1),replacement));
            assertFalse(owner.matches(position,id(1),original));
            assertFalse(owner.detach(position,id(1),original));
            assertTrue(owner.matches(position,id(1),replacement));
            assertEquals(checkpoint,data.save(new CompoundTag()));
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
    @Test void cachedGridAccessAndSaveUseAcceptedIntervalWithoutWaiting(){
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
            assertEquals(1,saved.getLong("TotalTicks"));
            assertEquals(1,accepted[0]);
            assertTrue(authority.hasPending());
            assertTrue(authority.finishPending(true));
            assertEquals(2,accepted[0]);
            assertEquals(2,authority.save(new CompoundTag()).getLong("TotalTicks"));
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

    private static CompoundTag bridgeSeed(boolean importing,double stored){
        var ledger=new CompoundTag();ledger.putBoolean("enabled",true);ledger.putBoolean("import",importing);
        ledger.putDouble("stored",stored);var state=new CompoundTag();state.put("IEDUrbanFE",ledger);return state;
    }
    @Test void forgeReservationsAreNonblockingDurableAndReplayedExactlyOnce(){
        try(var authority=new NativeAuthoritySavedData()){
            authority.commit(fixture(false),id(101),0);
            long pos=new BlockPos(5,64,0).asLong();
            authority.createDevice(new EmbeddedPermanentGrid.Device(id(55),pos,UrbanEnergyBridge.TYPE,bridgeSeed(false,25000)));
            assertTrue(authority.submitAdvance(1,128,true,g->{},()->{}));
            assertEquals(1,authority.exchangeForgeEnergy(id(55),1,false,false,1));
            assertTrue(authority.finishPending(true));
            double base=authority.forgeEnergyView(id(55)).stored();
            assertTrue(base>=10000);
            assertEquals(10000,authority.exchangeForgeEnergy(id(55),12000,false,true,2));
            assertEquals(base,authority.forgeEnergyView(id(55)).stored());
            assertEquals(6000,authority.exchangeForgeEnergy(id(55),6000,false,false,2));
            assertEquals(4000,authority.exchangeForgeEnergy(id(55),6000,false,false,2));
            assertEquals(0,authority.exchangeForgeEnergy(id(55),1,false,false,2));
            assertEquals(base-10000,authority.forgeEnergyView(id(55)).stored());
            var saved=authority.save(new CompoundTag());
            var ledger=authority.projectDevice(pos,id(55),UrbanEnergyBridge.TYPE).orElseThrow().getCompound("IEDUrbanFE");
            assertEquals(base-10000,ledger.getDouble("stored"));assertEquals(10000,ledger.getInt("used"));
            try(var restored=NativeAuthoritySavedData.load(saved)){
                assertTrue(restored.healthy());
                assertEquals(base-10000,restored.forgeEnergyView(id(55)).stored());
                assertEquals(0,restored.exchangeForgeEnergy(id(55),1,false,false,2));
            }
            assertTrue(authority.submitAdvance(2,128,true,g->{},()->{}));
            assertEquals(base-10000,authority.forgeEnergyView(id(55)).stored());
            assertTrue(authority.finishPending(true));
            assertEquals(base-10000,authority.forgeEnergyView(id(55)).stored(),1e-6);
            assertEquals(0,authority.exchangeForgeEnergy(id(55),1,false,false,2));
        }
    }
    @Test void forgeImportReservationPreservesEfficiencyAndFailureCheckpoint(){
        try(var authority=new NativeAuthoritySavedData()){
            authority.commit(fixture(false),id(101),0);
            long pos=new BlockPos(5,64,0).asLong();
            authority.createDevice(new EmbeddedPermanentGrid.Device(id(55),pos,UrbanEnergyBridge.TYPE,bridgeSeed(true,99900)));
            assertEquals(105,authority.exchangeForgeEnergy(id(55),1000,true,true,1));
            assertEquals(105,authority.exchangeForgeEnergy(id(55),1000,true,false,1));
            assertEquals(0,authority.exchangeForgeEnergy(id(55),1,true,false,1));
            var ledger=authority.projectDevice(pos,id(55),UrbanEnergyBridge.TYPE).orElseThrow().getCompound("IEDUrbanFE");
            assertEquals(99999.75,ledger.getDouble("stored"),1e-8);
            assertEquals(105,ledger.getDouble("input"),1e-8);
            assertEquals(5.25,ledger.getDouble("loss"),1e-8);
            authority.fail("test fault");
            try(var restored=NativeAuthoritySavedData.load(authority.save(new CompoundTag()))){
                assertFalse(restored.healthy());
                assertEquals(99999.75,restored.projectDevice(pos,id(55),UrbanEnergyBridge.TYPE).orElseThrow().getCompound("IEDUrbanFE").getDouble("stored"),1e-8);
            }
        }
    }

    @Test void acceptedPanelRemainsDetachedWhileSolveIsPending(){
        try(var authority=new NativeAuthoritySavedData()){
            authority.commit(fixture(false),id(101),0);
            var grid=authority.grid();grid.viewPresent(id(1),true);
            assertTrue(authority.submitAdvance(1,128,true,g->{},()->{}));
            var panel=grid.acceptedPanel(id(1));
            panel.putString("callerMutation","not shared");
            assertFalse(grid.acceptedPanel(id(1)).contains("callerMutation"));
            var a=new EmbeddedPermanentGrid.Terminal(id(1),0);
            var b=new EmbeddedPermanentGrid.Terminal(id(2),0);
            assertTrue(grid.effectConnected(a,b));
            assertFalse(grid.effectGrounded(a));
            assertTrue(authority.hasPending());
            assertEquals(0,authority.asyncTiming().waits());
            assertTrue(authority.finishPending(true));
        }
    }
    @Test void failedSettlementDoesNotRestoreReservedExport(){
        try(var authority=new NativeAuthoritySavedData()){
            authority.commit(fixture(false),id(101),0);
            long pos=new BlockPos(5,64,0).asLong();
            authority.createDevice(new EmbeddedPermanentGrid.Device(id(55),pos,UrbanEnergyBridge.TYPE,bridgeSeed(false,25000)));
            assertTrue(authority.submitAdvance(1,128,true,g->{},()->{}));assertTrue(authority.finishPending(true));
            double base=authority.forgeEnergyView(id(55)).stored();
            assertEquals(1000,authority.exchangeForgeEnergy(id(55),1000,false,false,2));
            assertTrue(authority.submitAdvance(2,128,true,g->{throw new IllegalStateException("test settlement failure");},()->{}));
            assertFalse(authority.finishPending(true));assertFalse(authority.healthy());
            assertEquals(1,authority.totalTicks());
            var saved=authority.save(new CompoundTag());
            try(var restored=NativeAuthoritySavedData.load(saved)){
                assertFalse(restored.healthy());
                assertEquals(base-1000,restored.projectDevice(pos,id(55),UrbanEnergyBridge.TYPE).orElseThrow().getCompound("IEDUrbanFE").getDouble("stored"),1e-6);
            }
        }
    }

    @Test void forgeImportDuringSolveIsEscrowedAndRestorable(){
        try(var authority=new NativeAuthoritySavedData()){
            authority.commit(fixture(false),id(101),0);
            long pos=new BlockPos(5,64,0).asLong();
            authority.createDevice(new EmbeddedPermanentGrid.Device(id(55),pos,UrbanEnergyBridge.TYPE,bridgeSeed(true,99900)));
            assertTrue(authority.submitAdvance(1,128,true,g->{},()->{}));
            assertEquals(105,authority.exchangeForgeEnergy(id(55),1000,true,true,1));
            assertEquals(100,authority.exchangeForgeEnergy(id(55),100,true,false,1));
            assertEquals(5,authority.exchangeForgeEnergy(id(55),100,true,false,2));
            assertEquals(0,authority.exchangeForgeEnergy(id(55),1,true,false,2));
            assertTrue(authority.hasPending());assertEquals(0,authority.asyncTiming().waits());
            try(var restored=NativeAuthoritySavedData.load(authority.save(new CompoundTag()))){
                assertEquals(99999.75,restored.forgeEnergyView(id(55)).stored(),1e-8);
            }
            assertTrue(authority.finishPending(true));
            var ledger=authority.projectDevice(pos,id(55),UrbanEnergyBridge.TYPE).orElseThrow().getCompound("IEDUrbanFE");
            assertFalse(ledger.contains("externalWindow"));
            assertEquals(105,ledger.getDouble("input"),1e-6);
            assertEquals(99900,ledger.getDouble("stored")+ledger.getDouble("loss")+ledger.getDouble("output")-ledger.getDouble("input"),1e-5);
        }
    }
    @Test void overloadedWorldClockKeepsContiguousElectricalIntervals(){
        try(var authority=new NativeAuthoritySavedData()){
            authority.commit(fixture(false),id(101),0);
            assertEquals(1,authority.nextRuntimeTick(20));
            assertTrue(authority.submitAdvance(1,128,true,g->{},()->{}));
            assertFalse(authority.maySubmit(authority.nextRuntimeTick(25)));
            assertTrue(authority.finishPending(true));
            assertEquals(2,authority.nextRuntimeTick(25));
            assertEquals(24,authority.numericalLag(25));
            assertFalse(authority.offerCatchUp(2));
            assertTrue(authority.offerCatchUp(25));
            assertFalse(authority.offerCatchUp(25));
            assertTrue(authority.submitAdvance(2,128,true,g->{},()->{}));
            assertTrue(authority.finishPending(true));
            assertEquals(2,authority.totalTicks());
        }
    }

    @Test void detachedWorldFrameIsAvailableOnlyDuringAcceptance(){
        try(var authority=new NativeAuthoritySavedData()){
            authority.commit(fixture(false),id(101),0);
            var frame=new java.util.concurrent.atomic.AtomicReference<EmbeddedPermanentGrid.WorldSolveFrame>();
            assertTrue(authority.submitAdvance(1,128,true,g->frame.set(authority.worldFrame()),()->assertSame(frame.get(),authority.worldFrame())));
            assertThrows(NullPointerException.class,authority::worldFrame);
            assertTrue(authority.finishPending(true));
            assertNotNull(frame.get());assertThrows(NullPointerException.class,authority::worldFrame);
        }
    }
    @Test void runtimeFinalizationDoesNotPublishUnacceptedState(){
        try(var authority=new NativeAuthoritySavedData()){
            authority.commit(fixture(false),id(101),0);
            long pos=new BlockPos(5,64,0).asLong();
            authority.createDevice(new EmbeddedPermanentGrid.Device(id(55),pos,UrbanEnergyBridge.TYPE,bridgeSeed(false,25000)));
            int[] callbacks={0,0};var coordinator=Thread.currentThread();var grid=authority.grid();
            assertTrue(authority.submitRuntimeAdvance(1,128,true,frame->{
                assertSame(coordinator,Thread.currentThread());assertEquals(0,grid.status().solvedTicks());callbacks[0]++;
                return java.util.Map.of();
            },(frame,rf)->{assertSame(coordinator,Thread.currentThread());assertEquals(1,grid.status().solvedTicks());callbacks[1]++;}));
            assertEquals(1000,authority.exchangeForgeEnergy(id(55),1000,false,false,1));
            assertEquals(0,authority.save(new CompoundTag()).getLong("TotalTicks"));
            assertTrue(authority.finishPending(true));
            assertArrayEquals(new int[]{1,1},callbacks);
            assertEquals(24000,authority.forgeEnergyView(id(55)).stored(),1e-6);
            assertFalse(authority.finishPending(false));assertEquals(1,authority.totalTicks());
        }
    }
    @Test void forgeTransfersDuringFinalizationReplayAndPersistExactlyOnce(){
        for(boolean importing:new boolean[]{false,true})try(var authority=new NativeAuthoritySavedData()){
            authority.commit(fixture(false),id(101),0);
            long pos=new BlockPos(5,64,0).asLong();double base=25000;
            authority.createDevice(new EmbeddedPermanentGrid.Device(id(55),pos,UrbanEnergyBridge.TYPE,bridgeSeed(importing,base)));
            assertTrue(authority.submitRuntimeAdvance(1,128,true,frame->java.util.Map.of(),(frame,rf)->{}));
            assertEquals(1000,authority.exchangeForgeEnergy(id(55),1000,importing,false,1));
            long deadline=System.nanoTime()+java.util.concurrent.TimeUnit.SECONDS.toNanos(10);
            while(!authority.finalizationPending()&&System.nanoTime()<deadline){
                authority.finishPending(false);Thread.yield();
            }
            assertTrue(authority.finalizationPending());
            assertEquals(9000,authority.exchangeForgeEnergy(id(55),10000,importing,true,1));
            assertEquals(2000,authority.exchangeForgeEnergy(id(55),2000,importing,false,1));
            assertEquals(0,authority.asyncTiming().waits());
            assertTrue(authority.finishPending(true));
            double expected=base+(importing?3000*UrbanEnergyBridge.EFF:-3000);
            assertEquals(expected,authority.forgeEnergyView(id(55)).stored(),1e-6);
            try(var restored=NativeAuthoritySavedData.load(authority.save(new CompoundTag()))){
                assertEquals(expected,restored.forgeEnergyView(id(55)).stored(),1e-6);
            }
            assertTrue(authority.submitRuntimeAdvance(2,128,true,frame->java.util.Map.of(),(frame,rf)->{}));
            assertTrue(authority.finishPending(true));
            var ledger=authority.projectDevice(pos,id(55),UrbanEnergyBridge.TYPE).orElseThrow().getCompound("IEDUrbanFE");
            assertEquals(expected,ledger.getDouble("stored"),1e-6);
            assertEquals(3000,ledger.getDouble(importing?"input":"output"),1e-6);
            assertEquals(importing?3000*(1-UrbanEnergyBridge.EFF):0,ledger.getDouble("loss"),1e-6);
        }
    }
    @Test void sampledTopologyDoesNotMutateAcceptedProjectionBeforeOwnerInterval(){
        try(var authority=new NativeAuthoritySavedData()){
            authority.commit(fixture(false),id(101),0);
            long pos=new BlockPos(5,64,0).asLong();
            authority.createDevice(new EmbeddedPermanentGrid.Device(id(55),pos,UrbanEnergyBridge.TYPE,bridgeSeed(false,25000)));
            assertTrue(authority.submitRuntimeAdvance(1,128,true,frame->java.util.Map.of(),(frame,rf)->{}));
            assertTrue(authority.finishPending(true));
            var grid=authority.grid();var a=new EmbeddedPermanentGrid.Terminal(id(1),0);
            var b=new EmbeddedPermanentGrid.Terminal(id(55),0);
            assertFalse(grid.effectConnected(a,b));
            assertTrue(grid.stageWorldConnections(java.util.List.of(new NativeEarthTopology.Contact(a,b)),java.util.Map.of()));
            assertFalse(grid.effectConnected(a,b));
            assertTrue(authority.submitRuntimeAdvance(2,128,true,frame->java.util.Map.of(),(frame,rf)->{}));
            assertFalse(grid.effectConnected(a,b));
            assertTrue(authority.finishPending(true));
            assertTrue(grid.effectConnected(a,b));
            assertFalse(grid.stageWorldConnections(java.util.List.of(new NativeEarthTopology.Contact(b,a)),java.util.Map.of()));
        }
    }
    @Test void detachedEditKeepsAcceptedProjectionAndAcknowledgesOnCoordinator() throws Exception {
        try(var authority=new NativeAuthoritySavedData()){
            authority.commit(fixture(false),id(101),0);
            assertTrue(authority.submitRuntimeAdvance(1,128,true,frame->java.util.Map.of(),(frame,rf)->{}));
            assertTrue(authority.finishPending(true));
            var grid=authority.grid();var coordinator=Thread.currentThread();
            var started=new java.util.concurrent.CountDownLatch(1);var release=new java.util.concurrent.CountDownLatch(1);
            var completed=new java.util.concurrent.atomic.AtomicInteger();
            var previous=grid.status();long waits=authority.asyncTiming().waits();
            long pos=new BlockPos(9,64,0).asLong();
            var device=new EmbeddedPermanentGrid.Device(id(55),pos,UrbanEnergyBridge.TYPE,bridgeSeed(false,25000));
            assertTrue(authority.queueEdit(g->{
                assertNotSame(coordinator,Thread.currentThread());started.countDown();
                try{if(!release.await(10,java.util.concurrent.TimeUnit.SECONDS))throw new IllegalStateException("test timeout");}
                catch(InterruptedException ex){throw new IllegalStateException(ex);}
                g.putDevice(device);
            },error->{assertNull(error);assertSame(coordinator,Thread.currentThread());completed.incrementAndGet();}));
            try{
                assertFalse(authority.finishPending(false));
                assertTrue(started.await(10,java.util.concurrent.TimeUnit.SECONDS));
                assertTrue(authority.hasPending());assertFalse(authority.maySubmit(2));
                assertEquals(previous,grid.status());assertTrue(grid.deviceAt(pos).isEmpty());
                assertEquals(0,completed.get());assertEquals(waits,authority.asyncTiming().waits());
            }finally{release.countDown();}
            assertTrue(authority.finishPending(true));
            assertEquals(1,completed.get());assertEquals(java.util.Optional.of(id(55)),grid.deviceAt(pos));
            assertEquals(1,authority.totalTicks());assertNotNull(authority.projectDevice(pos,id(55),UrbanEnergyBridge.TYPE).orElseThrow());
        }
    }
    @Test void rejectedDetachedEditDoesNotQuarantineOrAdvanceClock(){
        try(var authority=new NativeAuthoritySavedData()){
            authority.commit(fixture(false),id(101),0);
            assertTrue(authority.submitRuntimeAdvance(1,128,true,frame->java.util.Map.of(),(frame,rf)->{}));
            assertTrue(authority.finishPending(true));
            var error=new java.util.concurrent.atomic.AtomicReference<RuntimeException>();
            assertTrue(authority.queueEdit(g->{throw new IllegalArgumentException("invalid edit");},error::set));
            assertTrue(authority.finishPending(true));
            assertNotNull(error.get());assertTrue(authority.healthy());assertEquals(1,authority.totalTicks());
        }
    }
    @Test void queuedCableInstallSplitMergePreservesPaidStockAndRetiresIdentities(){
        try(var authority=new NativeAuthoritySavedData()){
            authority.commit(fixture(false),id(101),0);
            assertTrue(authority.submitRuntimeAdvance(1,128,true,frame->java.util.Map.of(),(frame,rf)->{}));
            assertTrue(authority.finishPending(true));
            var owner=authority.cableOwner();var grid=authority.grid();
            var a=new BlockPos(1,64,0);var end=new BlockPos(9,64,0).getCenter();
            var open=NativeCableJunction.device(id(70),end);
            var material=NativeCableMaterial.of(io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile.IED_COPPER_16_INSULATED);
            var view=NativeCableInstallation.routed(id(71),new CableSavedState.Endpoint(a,0),NativeCableJunction.endpoint(open),List.of(a.getCenter(),end),material,0x123456);
            assertTrue(owner.queueInstall(authority,view,open,error->assertNull(error)));
            assertTrue(grid.cableSpec(view.id()).isEmpty());assertTrue(authority.finishPending(true));
            var lease=owner.attach(view);var actual=owner.snapshot(lease).orElseThrow();
            var split=NativeCableSplit.prepare(actual,0,.5);
            assertTrue(owner.queueReplace(authority,List.of(lease),g->g.splitPhysical(NativeCableSplit.rebase(split,g.cableView(view.id()).orElseThrow())),error->assertNull(error)));
            assertTrue(owner.busy(lease));assertTrue(authority.finishPending(true));assertTrue(authority.retiredCable(view.id()));
            var left=owner.attach(split.left);var right=owner.attach(split.right);
            var merge=NativeCableSplit.merge(owner.snapshot(left).orElseThrow(),owner.snapshot(right).orElseThrow(),NativeCableJunction.endpoint(split.junction));
            assertTrue(owner.queueReplace(authority,List.of(left,right),g->g.mergePhysical(NativeCableSplit.rebase(merge,g.cableView(split.left.id()).orElseThrow(),g.cableView(split.right.id()).orElseThrow())),error->assertNull(error)));
            assertTrue(authority.finishPending(true));
            var merged=grid.cableView(merge.merged().id()).orElseThrow();assertEquals(view.installation().count(),merged.installation().count());
            assertEquals(view.physical().resistance(),merged.physical().resistance(),1e-9);
            assertTrue(authority.retiredCable(split.left.id()));assertTrue(authority.retiredCable(split.right.id()));
            try(var restored=NativeAuthoritySavedData.load(authority.save(new CompoundTag()))){
                assertTrue(restored.healthy());assertTrue(restored.retiredCable(view.id()));
                assertEquals(merged,restored.grid().cableView(merged.id()).orElseThrow());
            }
        }
    }
    @Test void pendingRuntimeRestoresLastAcceptedVoltageProjectionAfterPreparation(){
        try(var authority=new NativeAuthoritySavedData()){
            authority.commit(fixture(false),id(101),0);
            var grid=authority.grid();
            assertTrue(authority.submitAdvance(1,128,true,g->{},()->{}));assertTrue(authority.finishPending(true));
            var a=new EmbeddedPermanentGrid.Terminal(id(1),0);var b=new EmbeddedPermanentGrid.Terminal(id(1),1);
            var expected=grid.voltage(a,b);grid.invalidateAcceptedProjection();
            assertTrue(authority.submitRuntimeAdvance(2,128,true,frame->java.util.Map.of(),(frame,rf)->{}));
            assertEquals(expected,grid.voltage(a,b));assertEquals(1,grid.status().solvedTicks());assertTrue(authority.hasPending());
            assertTrue(authority.finishPending(true));assertEquals(2,grid.status().solvedTicks());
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
    @Test void inventoryReceiptsBecomeDurableWithAcceptedCheckpoint() throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        try(var authority=new NativeAuthoritySavedData()){
            authority.commit(fixture(false),id(101),0);
            var debit=java.util.List.of(new NativeInventoryJournal.Material("minecraft:iron_ingot",4));
            var ticket=new NativeInventoryJournal.Ticket(id(801),id(802),authority.generation(),"minecraft:overworld",debit,java.util.List.of());
            authority.trackInventory(ticket);
            assertTrue(authority.inventoryPending(ticket.id()));
            assertFalse(authority.inventoryAccepted(ticket.id()));
            authority.finishInventory(ticket,true);
            assertTrue(authority.inventoryAccepted(ticket.id()));
            assertFalse(authority.inventoryDurable(ticket.id()));
            var rejected=new NativeInventoryJournal.Ticket(id(803),ticket.player(),authority.generation(),ticket.dimension(),debit,java.util.List.of());
            authority.trackInventory(rejected);authority.finishInventory(rejected,false);
            assertFalse(authority.inventoryAccepted(rejected.id()));
            var directory=java.nio.file.Files.createTempDirectory("ied-receipts");
            var file=directory.resolve("authority.dat").toFile();
            try{
                authority.save(file);
                assertTrue(authority.inventoryDurable(ticket.id()));
                var root=net.minecraft.nbt.NbtIo.readCompressed(file);
                try(var restored=NativeAuthoritySavedData.load(root.getCompound("data"))){
                    assertTrue(restored.healthy());
                    assertTrue(restored.inventoryDurable(ticket.id()));
                    assertEquals(java.util.List.of(ticket),restored.inventoryReceipts(ticket.player()));
                    assertFalse(restored.inventoryAccepted(rejected.id()));
                }
            }finally{java.nio.file.Files.deleteIfExists(file.toPath());java.nio.file.Files.deleteIfExists(directory);}
        }
    }
    @Test void extraCatchUpOnlyWhenBacklogAndMeasuredHeadroomExist(){
        assertFalse(NativeAuthoritySavedData.lateCatchUpEligible(2,5_000_000));
        assertFalse(NativeAuthoritySavedData.lateCatchUpEligible(3,0));
        assertTrue(NativeAuthoritySavedData.lateCatchUpEligible(3,5_000_000));
        assertFalse(NativeAuthoritySavedData.lateCatchUpEligible(10,20_000_000));
    }
}

