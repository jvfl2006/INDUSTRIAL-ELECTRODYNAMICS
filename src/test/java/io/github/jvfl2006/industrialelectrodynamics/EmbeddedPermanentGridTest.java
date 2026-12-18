package io.github.jvfl2006.industrialelectrodynamics;

import java.io.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

class EmbeddedPermanentGridTest {
    private static UUID id(long n){return new UUID(0,n);}
    private static EmbeddedPermanentGrid.Terminal term(long n,int t){return new EmbeddedPermanentGrid.Terminal(id(n),t);}
    private static EmbeddedPermanentGrid.Cable cable(long id,long a,int at,long b,int bt,double r){
        return new EmbeddedPermanentGrid.Cable(id(id),term(a,at),term(b,bt),r);
    }
    private static CompoundTag state(String name,CompoundTag content){var t=new CompoundTag();t.put(name,content);return t;}
    private static EmbeddedPermanentGrid.Device source(long n,int z){
        var c=new CompoundTag();
        c.putBoolean("Enabled",true);c.putBoolean("EarthReference",false);
        c.putDouble("DC",240);c.putDouble("RMS",0);c.putDouble("Hz",0);c.putDouble("Phase",0);
        c.putDouble("Resistance",.25);c.putDouble("TripAmps",1000);
        return new EmbeddedPermanentGrid.Device(id(n),new BlockPos(0,64,z).asLong(),"source",state("IEDSource",c));
    }
    private static EmbeddedPermanentGrid.Device resistor(long n,int z){
        var c=new CompoundTag();c.putDouble("temperature",20);c.putDouble("dissipated",0);
        c.putDouble("damage",0);c.putDouble("resistance",100);
        return new EmbeddedPermanentGrid.Device(id(n),new BlockPos(0,64,z).asLong(),"RESISTOR_BENCH",state("IEDDevice",c));
    }
    private static void pair(EmbeddedPermanentGrid grid){
        grid.importAll(List.of(source(1,0),resistor(2,1750)),
            List.of(cable(11,1,0,2,0,.25),cable(12,1,1,2,1,.25)));
    }
    private static double energy(EmbeddedPermanentGrid g){return g.deviceState(id(1)).getCompound("IEDSource").getDouble("DeliveredJ");}
    private static void near(double a,double b){assertEquals(a,b,Math.max(1e-6,Math.abs(a)*1e-7));}
    @Test void twoKilovoltOpposedTerminalsDoNotEmitCoronaAcrossCheckpoint(){
        for(var kind:List.of(GridKind.IED_TERMINAL,GridKind.CLASS_IED_TERMINAL_LV,GridKind.POST)){
            assertEquals(io.github.jvfl2006.industrialelectrodynamics.physics.GridProtection.OPEN_R,CoronaEnvelope.resistance(kind,2000,false,0));
            assertEquals(io.github.jvfl2006.industrialelectrodynamics.physics.GridProtection.OPEN_R,CoronaEnvelope.resistance(kind,-2000,true,0));
            assertTrue(CoronaEnvelope.resistance(kind,CoronaEnvelope.envelope(kind)*4,false,0)<io.github.jvfl2006.industrialelectrodynamics.physics.GridProtection.OPEN_R);
        }
        var src=source(1,0);var n=src.state();n.getCompound("IEDSource").putDouble("DC",2000);
        var p=new CompoundTag();for(String key:List.of("heat","stress","fuseHeat","loss","insulationWear"))p.putDouble(key,0);p.putDouble("limit",600);p.putBoolean("weatherWet",true);
        try(var grid=new EmbeddedPermanentGrid()){
            grid.importAll(List.of(new EmbeddedPermanentGrid.Device(src.id(),src.position(),src.type(),n),
                new EmbeddedPermanentGrid.Device(id(2),new BlockPos(0,64,1).asLong(),"grid:CLASS_IED_TERMINAL_LV",state("IEDGrid",p.copy())),
                new EmbeddedPermanentGrid.Device(id(3),new BlockPos(0,64,2).asLong(),"grid:CLASS_IED_TERMINAL_LV",state("IEDGrid",p.copy()))),
                List.of(cable(11,1,0,2,0,.25),cable(12,1,1,3,0,.25)));
            for(int tick=0;tick<10;tick++){
                grid.tick(tick,32);
                assertTrue(grid.drainDeviceEffects().stream().noneMatch(e->e.coronaJ()>0));
                assertTrue(grid.allIslandsConvergedLastTick());
            }
            try(var restored=EmbeddedPermanentGrid.restore(grid.save())){
                for(int tick=10;tick<15;tick++){
                    restored.tick(tick,32);
                    assertTrue(restored.drainDeviceEffects().stream().noneMatch(e->e.coronaJ()>0));
                    assertTrue(restored.allIslandsConvergedLastTick());
                }
            }
        }
    }
    @Test void unavailableAuthorityDoesNotDereferenceAbsentGrid(){
        var access=new NativeAuthorityReadAccess(null);
        var loc=new io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess.Location("test",0,64,0);
        assertTrue(access.numericalDiagnostic(loc).isEmpty());
    }
    @Test void invalidMicrostepAutomaticallyRollsBackOnlyItsOwnIsland() throws ReflectiveOperationException {
        auditFailedMicrostep(false);
        auditFailedMicrostep(true);
    }
    private void auditFailedMicrostep(boolean exception) throws ReflectiveOperationException {
        try(var g=new EmbeddedPermanentGrid()){
            g.importAll(List.of(source(1,0),resistor(2,10),source(3,30),resistor(4,40)),List.of(
                cable(11,1,0,2,0,.25),cable(12,1,1,2,1,.25),
                cable(13,3,0,4,0,.25),cable(14,3,1,4,1,.25)));
            for(int t=0;t<5;t++)g.tick(t,32);
            var before=g.deviceState(id(1));double running=g.deviceState(id(3)).getCompound("IEDSource").getDouble("DeliveredJ");
            // Test-only injection; no fault injection command or production API.
            var index=EmbeddedPermanentGrid.class.getDeclaredField("byDevice");index.setAccessible(true);
            var island=((Map<?,?>)index.get(g)).get(id(1));
            var field=island.getClass().getDeclaredField("network");field.setAccessible(true);
            var network=(io.github.jvfl2006.industrialelectrodynamics.solverlab.ElectricalNetwork)field.get(island);
            int stamp=network.getStamp();
            network.innerHooks.add(new io.github.jvfl2006.industrialelectrodynamics.solverlab.ISolverHook(){
                public Collection<io.github.jvfl2006.industrialelectrodynamics.solverlab.IElectricNode> coupledNodes(){return List.of();}
                public void addResidual(io.github.jvfl2006.industrialelectrodynamics.solverlab.IResidualAdder residual){
                    if(network.getStamp()>=stamp+2){
                        if(exception)throw new ArithmeticException("test-only arithmetic failure");
                        residual.add(0,Double.NaN);
                    }
                }
            });
            g.tick(5,32);
            assertTrue(g.suspended(id(1)));assertTrue(g.suspended(id(2)));assertFalse(g.suspended(id(3)));
            var diagnosis=g.numericalDiagnostic(id(1)).orElseThrow();
            assertEquals(exception?"arithmetic_exception: test-only arithmetic failure":"invalid_residual",diagnosis.reason());
            assertTrue(g.diagnosticReport().contains(diagnosis.reason()));
            assertEquals(5,diagnosis.gameTick());assertEquals(32,diagnosis.plannedSubsteps());
            assertTrue(diagnosis.attemptedSubsteps()>=2);assertFalse(diagnosis.equipment().isEmpty());
            assertEquals(diagnosis,g.numericalDiagnostic(id(2)).orElseThrow());
            assertTrue(g.numericalDiagnostic(id(3)).isEmpty());
            var access=new NativeAuthorityReadAccess(g);
            assertEquals(diagnosis,access.numericalDiagnostic(new io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess.Location("test",0,64,0)).orElseThrow());
            assertEquals(before.getCompound("IEDSource").getDouble("DeliveredJ"),energy(g));
            assertTrue(g.deviceState(id(3)).getCompound("IEDSource").getDouble("DeliveredJ")>running);
            assertTrue(g.activeIslandsConvergedLastTick());
            assertTrue(g.voltage(term(2,0),term(2,1)).isEmpty());
            assertTrue(g.voltage(term(4,0),term(4,1)).isPresent());
            try(var restored=EmbeddedPermanentGrid.restore(g.save())){
                assertTrue(restored.suspended(id(1)));
                assertEquals(diagnosis,restored.numericalDiagnostic(id(1)).orElseThrow());
                restored.tick(0,32);assertEquals(energy(g),energy(restored));
                assertEquals(1,restored.resumeSuspended());assertTrue(restored.numericalDiagnostic(id(1)).isEmpty());restored.tick(1,32);
                assertTrue(restored.allIslandsConvergedLastTick());
            }
        }
    }
    @Test void groundedConverterIslandRetriesFromAcceptedCheckpoint() throws ReflectiveOperationException {
        // A finite electrode belongs in the private rebuilt MNA network. It
        // must not exclude an otherwise retryable converter island.
        try(var g=new EmbeddedPermanentGrid()){
            var inv=new EmbeddedPermanentGrid.Device(id(4),new BlockPos(0,64,3).asLong(),"converter:INVERTER_THREE",new CompoundTag());
            g.importAll(List.of(source(1,0),resistor(2,1),ground(3,new BlockPos(0,64,2),.5),inv),List.of(
                cable(11,1,0,2,0,.25),cable(12,1,1,2,1,.25),
                cable(13,1,1,3,0,.25),cable(14,1,0,4,4,.25),cable(15,1,1,4,5,.25)));
            for(int tick=0;tick<5;tick++){g.tick(tick,32);assertFalse(g.suspended(id(1)),g::diagnosticReport);}
            var checkpoint=g.save();double before=energy(g);
            var index=EmbeddedPermanentGrid.class.getDeclaredField("byDevice");index.setAccessible(true);
            var island=((Map<?,?>)index.get(g)).get(id(1));
            var field=island.getClass().getDeclaredField("network");field.setAccessible(true);
            var network=(io.github.jvfl2006.industrialelectrodynamics.solverlab.ElectricalNetwork)field.get(island);
            int stamp=network.getStamp();
            network.innerHooks.add(new io.github.jvfl2006.industrialelectrodynamics.solverlab.ISolverHook(){
                public Collection<io.github.jvfl2006.industrialelectrodynamics.solverlab.IElectricNode> coupledNodes(){return List.of();}
                public void addResidual(io.github.jvfl2006.industrialelectrodynamics.solverlab.IResidualAdder residual){
                    if(network.getStamp()>=stamp+2)throw new ArithmeticException("test-only grounded converter retry");
                }
            });
            g.tick(5,32);
            assertFalse(g.suspended(id(1)),g::diagnosticReport);
            assertNotSame(island,((Map<?,?>)index.get(g)).get(id(1)),"failed island must be replaced by a validated retry");
            assertTrue(g.allIslandsConvergedLastTick());
            assertTrue(energy(g)>before);
            // Compare with a clean interval at the same finer resolution;
            // rejected microsteps must not debit the accepted energy twice.
            try(var control=EmbeddedPermanentGrid.restore(checkpoint)){
                control.tick(5,64);
                assertFalse(control.suspended(id(1)),control::diagnosticReport);
                near(energy(control),energy(g));
            }
            assertEquals(checkpoint.getList("Cables",10),g.save().getList("Cables",10));
        }
    }
    @Test void joinedHealthyIslandDoesNotInheritPermanentSuspension(){
        try(var g=new EmbeddedPermanentGrid()){
            g.importAll(List.of(source(1,0),resistor(2,10),source(3,30),resistor(4,40)),List.of(
                cable(11,1,0,2,0,.25),cable(12,1,1,2,1,.25),
                cable(13,3,0,4,0,.25),cable(14,3,1,4,1,.25)));
            g.tick(0,32);g.suspendIsland(id(1));g.connect(cable(15,2,0,4,0,1));
            g.tick(1,32);assertTrue(g.suspended(id(3)));
            g.disconnect(id(15));assertFalse(g.suspended(id(3)));assertTrue(g.suspended(id(1)));
            g.tick(2,32);assertTrue(g.voltage(term(4,0),term(4,1)).isPresent());
        }
    }
    @Test void suspendedIslandFreezesWhileIndependentCircuitContinuesAndPersists(){
        try(var g=new EmbeddedPermanentGrid()){
            g.importAll(List.of(source(1,0),resistor(2,10),source(3,30),resistor(4,40)),List.of(
                cable(11,1,0,2,0,.25),cable(12,1,1,2,1,.25),
                cable(13,3,0,4,0,.25),cable(14,3,1,4,1,.25)));
            for(int t=0;t<5;t++)g.tick(t,32);
            double stopped=energy(g),running=g.deviceState(id(3)).getCompound("IEDSource").getDouble("DeliveredJ");
            g.suspendIsland(id(1));assertEquals(1,g.suspendedIslandCount());
            for(int t=5;t<10;t++)g.tick(t,32);
            assertEquals(stopped,energy(g));assertTrue(g.deviceState(id(3)).getCompound("IEDSource").getDouble("DeliveredJ")>running);
            assertTrue(g.activeIslandsConvergedLastTick());assertFalse(g.allIslandsConvergedLastTick());
            assertTrue(g.voltage(term(2,0),term(2,1)).isEmpty());
            try(var restored=EmbeddedPermanentGrid.restore(g.save())){
                assertEquals(1,restored.suspendedIslandCount());
                assertEquals(stopped,energy(restored));assertTrue(restored.suspended(id(2)));
                restored.tick(0,32);assertEquals(stopped,energy(restored));
                assertEquals(1,restored.resumeSuspended());
                for(int t=1;t<5;t++)restored.tick(t,32);
                assertTrue(energy(restored)>stopped);assertTrue(restored.allIslandsConvergedLastTick());
            }
        }
    }

    /** Five physical winding sections per side, bound endpoint contacts and an
     * independent load. This is a game regression, not an equipment rating. */
    private static void seedBoundStandard(EmbeddedPermanentGrid g){
        var n=new CompoundTag();n.putString("assemblyClass","STANDARD");n.putBoolean("formed",true);
        n.putBoolean("bound",true);n.putInt("p",10);n.putInt("s",2000);n.putInt("segments",20);
        var ds=new ArrayList<EmbeddedPermanentGrid.Device>();var coils=new ListTag();
        var src=source(1,0);var cfg=src.state();var supply=cfg.getCompound("IEDSource");
        supply.putDouble("DC",0);supply.putDouble("RMS",24);supply.putDouble("Hz",60);supply.putBoolean("Enabled",false);
        ds.add(new EmbeddedPermanentGrid.Device(src.id(),src.position(),src.type(),cfg));
        for(int j=0;j<2;j++){
            var c=new CompoundTag();c.putInt("sign",j==0?1:-1);c.putBoolean("secondary",j==1);c.putInt("sections",5);
            var members=new ListTag();
            for(int k=0;k<5;k++){
                var pos=new BlockPos(4+j*4,64+k,5).asLong();var member=new CompoundTag();
                long token=10+j*5+k;member.putUUID("id",id(token));member.putLong("pos",pos);members.add(member);
                ds.add(new EmbeddedPermanentGrid.Device(id(token),pos,j==0?"coil:primary":"coil:secondary",new CompoundTag()));
                if(k==0)c.putLong("pos",pos);
            }
            c.put("members",members);coils.add(c);
        }
        n.put("coils",coils);
        ds.add(new EmbeddedPermanentGrid.Device(id(2),new BlockPos(3,64,5).asLong(),"supervisor",state("IEDSupervisor",n)));
        ds.add(source(3,30));ds.add(resistor(4,40));
        g.importAll(ds,List.of(cable(101,1,0,10,0,.01),cable(102,1,1,14,1,.01),
            cable(103,3,0,4,0,.25),cable(104,3,1,4,1,.25)));
    }
    @Test void boundInsulationTripSplitsGraphWithoutQuarantiningAuthority() throws ReflectiveOperationException {
        try(var seed=new EmbeddedGridSavedData();var owner=new NativeAuthoritySavedData()){
            seedBoundStandard(seed.grid());owner.commit(seed.save(new CompoundTag()),id(500),0);
            var g=owner.grid();
            assertTrue(owner.advance(1,128,true),owner.failure());
            int before=g.status().islands();
            assertTrue(g.allIslandsConvergedLastTick());
            double independent=g.deviceState(id(3)).getCompound("IEDSource").getDouble("DeliveredJ");
            // Force only the protection latch to isolate the topology regression
            // from any nonlinear convergence or voltage calibration dependency.
            var index=EmbeddedPermanentGrid.class.getDeclaredField("byDevice");index.setAccessible(true);
            var island=((Map<?,?>)index.get(g)).get(id(2));var models=island.getClass().getDeclaredField("models");models.setAccessible(true);
            var supervisor=((Map<?,?>)models.get(island)).get(id(2));
            var trip=EmbeddedSupervisorDevice.class.getDeclaredField("insulationTripPending");trip.setAccessible(true);trip.setBoolean(supervisor,true);
            assertTrue(owner.advance(2,128,true),owner.failure());
            assertTrue(owner.healthy(),owner.failure());assertTrue(g.livePanel(id(2)).getBoolean("insulationTripped"));
            assertTrue(g.status().islands()>before,"bound insulation trip did not split the graph");
            assertTrue(g.allIslandsConvergedLastTick(),"protection split must not invalidate the evaluated population");
            assertTrue(g.deviceState(id(3)).getCompound("IEDSource").getDouble("DeliveredJ")>independent);
            try(var restored=NativeAuthoritySavedData.load(owner.save(new CompoundTag()))){
                assertTrue(restored.healthy(),restored.failure());
                assertTrue(restored.grid().livePanel(id(2)).getBoolean("insulationTripped"));
                assertTrue(restored.advance(3,128,true),restored.failure());
                assertTrue(restored.grid().voltage(term(4,0),term(4,1)).isPresent());
            }
        }
    }
    @Test void durableAuthorityContainsSimultaneousNumericalFaultAndWindingProtectionAcrossRestart() throws ReflectiveOperationException {
        try(var seed=new EmbeddedGridSavedData();var owner=new NativeAuthoritySavedData()){
            seedBoundStandard(seed.grid());
            seed.grid().editTopology(List.of(),List.of(),List.of(source(30,60),resistor(31,70)),
                List.of(cable(105,30,0,31,0,.25),cable(106,30,1,31,1,.25)));
            owner.commit(seed.save(new CompoundTag()),id(500),0);
            var g=owner.grid();
            assertTrue(owner.advance(1,128,true),owner.failure());
            double independent=g.deviceState(id(3)).getCompound("IEDSource").getDouble("DeliveredJ");
            double failedBefore=g.deviceState(id(30)).getCompound("IEDSource").getDouble("DeliveredJ");
            var index=EmbeddedPermanentGrid.class.getDeclaredField("byDevice");index.setAccessible(true);
            var map=(Map<?,?>)index.get(g);
            var failing=map.get(id(30));var networkField=failing.getClass().getDeclaredField("network");networkField.setAccessible(true);
            var network=(io.github.jvfl2006.industrialelectrodynamics.solverlab.ElectricalNetwork)networkField.get(failing);
            int stamp=network.getStamp();
            network.innerHooks.add(new io.github.jvfl2006.industrialelectrodynamics.solverlab.ISolverHook(){
                public Collection<io.github.jvfl2006.industrialelectrodynamics.solverlab.IElectricNode> coupledNodes(){return List.of();}
                public void addResidual(io.github.jvfl2006.industrialelectrodynamics.solverlab.IResidualAdder residual){
                    if(network.getStamp()>=stamp+2)residual.add(0,Double.NaN);
                }
            });
            var windingIsland=map.get(id(2));var models=windingIsland.getClass().getDeclaredField("models");models.setAccessible(true);
            var supervisor=((Map<?,?>)models.get(windingIsland)).get(id(2));
            var trip=EmbeddedSupervisorDevice.class.getDeclaredField("insulationTripPending");trip.setAccessible(true);trip.setBoolean(supervisor,true);
            assertTrue(owner.advance(2,128,true),owner.failure());
            assertTrue(owner.healthy(),owner.failure());
            assertTrue(g.activeIslandsConvergedLastTick());assertFalse(g.allIslandsConvergedLastTick());
            assertTrue(g.livePanel(id(2)).getBoolean("insulationTripped"));
            assertTrue(g.suspended(id(30)));assertTrue(g.suspended(id(31)));assertFalse(g.suspended(id(3)));
            assertEquals(failedBefore,g.deviceState(id(30)).getCompound("IEDSource").getDouble("DeliveredJ"));
            assertTrue(g.deviceState(id(3)).getCompound("IEDSource").getDouble("DeliveredJ")>independent);
            assertTrue(g.voltage(term(4,0),term(4,1)).isPresent());
            try(var restored=NativeAuthoritySavedData.load(owner.save(new CompoundTag()))){
                assertTrue(restored.healthy(),restored.failure());
                var rg=restored.grid();assertTrue(rg.suspended(id(30)));
                assertTrue(rg.livePanel(id(2)).getBoolean("insulationTripped"));
                assertTrue(restored.advance(3,128,true),restored.failure());
                assertTrue(rg.voltage(term(4,0),term(4,1)).isPresent());
                assertTrue(rg.voltage(term(31,0),term(31,1)).isEmpty());
                assertEquals(failedBefore,rg.deviceState(id(30)).getCompound("IEDSource").getDouble("DeliveredJ"));
                assertEquals(1,restored.resumeSuspended());
                assertTrue(restored.advance(4,128,true),restored.failure());
                assertTrue(rg.voltage(term(31,0),term(31,1)).isPresent());
                assertTrue(rg.livePanel(id(2)).getBoolean("insulationTripped"));
            }
        }
    }
    @Test void reported690VTenToTwoThousandTurnsCannotQuarantineIndependentCircuit(){
        try(var seed=new EmbeddedGridSavedData();var owner=new NativeAuthoritySavedData()){
            seedBoundStandard(seed.grid());owner.commit(seed.save(new CompoundTag()),id(500),0);
            assertTrue(owner.advance(1,128,true),owner.failure());
            var g=owner.grid();double independent=g.deviceState(id(3)).getCompound("IEDSource").getDouble("DeliveredJ");
            owner.configureSource(id(1),new io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings(true,0,690,60,0,.01,10000));
            for(int t=2;t<=21;t++)assertTrue(owner.advance(t,128,true),owner.failure());
            assertTrue(owner.healthy(),owner.failure());
            assertTrue(g.deviceState(id(3)).getCompound("IEDSource").getDouble("DeliveredJ")>independent);
            assertTrue(g.voltage(term(4,0),term(4,1)).isPresent());
            try(var restored=NativeAuthoritySavedData.load(owner.save(new CompoundTag()))){
                assertTrue(restored.healthy(),restored.failure());
                assertTrue(restored.advance(22,128,true),restored.failure());
                assertTrue(restored.grid().voltage(term(4,0),term(4,1)).isPresent());
            }
        }
    }
    @Test void coldSolverResetKeepsDurableIdentityEnergyAndBackup(@org.junit.jupiter.api.io.TempDir java.nio.file.Path directory) throws IOException {
        // Production has already detected the Minecraft version before commands run.
        net.minecraft.SharedConstants.tryDetectVersion();
        try(var seed=new EmbeddedGridSavedData();var owner=new NativeAuthoritySavedData()){
            pair(seed.grid());owner.commit(seed.save(new CompoundTag()),id(500),0);
            assertTrue(owner.advance(1,32,true),owner.failure());
            var before=owner.save(new CompoundTag());
            var graph=before.getCompound("Grid");
            var suspended=new ListTag();suspended.add(NbtUtils.createUUID(id(1)));suspended.add(NbtUtils.createUUID(id(2)));
            graph.put("NumericallySuspended",suspended);
            before.putString("Failure","native solve: test quarantine");
            try(var restored=NativeAuthoritySavedData.load(before)){
                assertFalse(restored.healthy());
                assertThrows(IOException.class,()->restored.resetSolver(java.nio.file.Files.createTempFile(directory,"not-directory",".tmp"),2));
                assertFalse(restored.healthy());
                var backup=restored.resetSolver(directory,2);
                assertEquals(before,NbtIo.readCompressed(backup.toFile()).getCompound("data"));
                assertTrue(restored.healthy(),restored.failure());assertEquals(id(500),restored.generation());
                assertEquals(0,restored.grid().suspendedIslandCount());
                assertEquals(graph.getList("Devices",10),restored.checkpoint().getList("Devices",10));
                assertEquals(graph.getList("Cables",10),restored.checkpoint().getList("Cables",10));
                double preserved=energy(restored.grid());
                assertTrue(restored.advance(3,32,true),restored.failure());
                assertTrue(energy(restored.grid())>preserved);
                try(var reloaded=NativeAuthoritySavedData.load(restored.save(new CompoundTag()))){
                    assertTrue(reloaded.healthy(),reloaded.failure());assertEquals(0,reloaded.grid().suspendedIslandCount());
                    assertEquals(id(500),reloaded.generation());
                }
            }
        }
    }
    @Test void liveAsyncSolverResetRetiresOldWorkerAndResumesRepeatedly(@org.junit.jupiter.api.io.TempDir java.nio.file.Path directory) throws IOException {
        net.minecraft.SharedConstants.tryDetectVersion();
        try(var seed=new EmbeddedGridSavedData();var owner=new NativeAuthoritySavedData()){
            pair(seed.grid());owner.commit(seed.save(new CompoundTag()),id(500),0);
            assertTrue(owner.submitRuntimeAdvance(1,32,true,frame->Map.of(),(frame,rf)->{}));
            assertTrue(owner.finishPending(true),owner.failure());
            assertTrue(owner.grid().permanentlyOwned());
            // Reset a real running authority, not just a synchronous fixture.
            for(long tick=2;tick<=6;tick+=2){
                var before=owner.save(new CompoundTag());double delivered=energy(owner.grid());
                long accepted=owner.totalTicks();var originalGrid=owner.grid();
                var backup=owner.resetSolver(directory,tick);
                assertEquals(before,NbtIo.readCompressed(backup.toFile()).getCompound("data"));
                assertTrue(owner.healthy(),owner.failure());
                assertNotSame(originalGrid,owner.grid());
                assertEquals(id(500),owner.generation());
                assertEquals(before.getCompound("Grid").getList("Devices",10),owner.checkpoint().getList("Devices",10));
                assertEquals(before.getCompound("Grid").getList("Cables",10),owner.checkpoint().getList("Cables",10));
                assertEquals(delivered,energy(owner.grid()));
                assertEquals(tick+1,owner.nextRuntimeTick(tick+1));
                assertTrue(owner.maySubmit(tick+1));
                assertTrue(owner.submitRuntimeAdvance(tick+1,32,true,frame->Map.of(),(frame,rf)->{}));
                assertTrue(owner.finishPending(true),owner.failure());
                assertTrue(owner.grid().permanentlyOwned());
                assertEquals(accepted+1,owner.totalTicks());
                assertTrue(energy(owner.grid())>delivered);
                assertEquals(0,owner.grid().suspendedIslandCount());
            }
        }
    }
    @Test void numericalRecoveryDisablesProgrammableSourceAndPreservesSettingsAndTopology(){
        try(var seed=new EmbeddedGridSavedData();var owner=new NativeAuthoritySavedData()){
            seedBoundStandard(seed.grid());owner.commit(seed.save(new CompoundTag()),id(500),0);
            owner.configureSource(id(1),new io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings(true,0,690,60,0,.01,10000));
            var before=owner.checkpoint();owner.fail("native solve: native island did not converge: reported game failure");
            try(var restored=NativeAuthoritySavedData.load(owner.save(new CompoundTag()))){
                assertFalse(restored.healthy());assertEquals(2,restored.recoverNonConvergence());
                assertTrue(restored.healthy(),restored.failure());
                var supply=restored.grid().deviceState(id(1)).getCompound("IEDSource");
                assertFalse(supply.getBoolean("Enabled"));assertEquals(690,supply.getDouble("RMS"));assertEquals(10000,supply.getDouble("TripAmps"));
                assertEquals(before.getList("Cables",10),restored.checkpoint().getList("Cables",10));
                assertEquals(before.getList("Devices",10).size(),restored.grid().status().devices());
                assertEquals(id(500),restored.generation());
                assertTrue(restored.advance(1,128,true),restored.failure());
                restored.configureSource(id(3),new io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings(true,240,0,0,0,.25,1000));
                assertTrue(restored.advance(2,128,true),restored.failure());
                assertTrue(restored.grid().voltage(term(4,0),term(4,1)).isPresent());
            }
        }
    }
    @Test void adjacentBusbarsUseFiniteContactAndRetainTopologyWhenDetached(){
        var n=new CompoundTag();for(String key:List.of("heat","stress","fuseHeat","loss","insulationWear"))n.putDouble(key,0);n.putDouble("limit",1800);
        var a=state("IEDGrid",n);var b=state("IEDGrid",n.copy());long pa=new BlockPos(0,64,0).asLong(),pb=new BlockPos(1,64,0).asLong();
        for(var entry:List.of(Map.entry(a,pa),Map.entry(b,pb))){var c=new CompoundTag();c.putLong("Pos",entry.getValue());c.putString("Facing","north");c.putInt("Large",0);var cells=new ListTag();cells.add(c);entry.getKey().put("IEDFootprint",cells);}
        try(var g=new EmbeddedPermanentGrid()){
            g.importAll(List.of(new EmbeddedPermanentGrid.Device(id(1),pa,"grid:BUS",a),new EmbeddedPermanentGrid.Device(id(2),pb,"grid:BUS",b)),List.of());
            assertEquals(1,g.status().islands());assertEquals(1,g.meshContactCount());
            try(var restored=EmbeddedPermanentGrid.restore(g.save())){assertEquals(1,restored.status().islands());assertEquals(1,restored.meshContactCount());restored.removeDevice(id(2));assertEquals(0,restored.meshContactCount());}
        }
    }
    @Test void loadedMetalLinksAreFiniteAndNeverPersistAsCables(){
        try(var g=new EmbeddedPermanentGrid()){
            g.importAll(List.of(source(1,0),resistor(2,10)),List.of());
            assertEquals(2,g.status().islands());
            var links=List.of(new NativeEarthTopology.Contact(term(1,0),term(2,0)),new NativeEarthTopology.Contact(term(1,1),term(2,1)));
            g.setWorldConnections(links,Map.of());
            assertEquals(1,g.status().islands());assertEquals(2,g.worldMetalContactCount());assertEquals(0,g.status().cables());
            for(int t=0;t<10;t++)g.tick(t,16);
            assertTrue(g.voltage(term(2,0),term(2,1)).orElseThrow()>230);
            double before=energy(g);assertTrue(before>0);
            try(var restored=EmbeddedPermanentGrid.restore(g.save())){
                assertEquals(2,restored.status().islands());assertEquals(0,restored.worldMetalContactCount());assertEquals(0,restored.status().cables());near(before,energy(restored));
            }
            g.setWorldConnections(List.of(),Map.of());
            assertEquals(2,g.status().islands());near(before,energy(g));
            g.tick(11,16);assertEquals(0,g.worldMetalContactCount());
        }
    }
    @Test void physicalProbeCanTemporarilyScheduleTwoIslandsWithoutPersistentBond(){
        try(var g=new EmbeddedPermanentGrid()){
            g.importAll(List.of(source(1,0),resistor(2,10)),List.of());
            var probe=id(99);
            assertEquals(2,g.status().islands());
            g.setWorldInstrument(probe,List.of(term(1,0),term(2,0)));
            assertEquals(1,g.status().islands());assertEquals(0,g.status().cables());
            g.connectInstrument(probe,new EmbeddedDM300Session.Spec(DM300Mode.DCV,term(1,0),term(2,0),null,false,1,1));
            for(int t=0;t<10;t++)g.tick(t,16);
            assertTrue(g.allIslandsConvergedLastTick());
            try(var restored=EmbeddedPermanentGrid.restore(g.save())){assertEquals(2,restored.status().islands());assertTrue(restored.readInstrument(probe).isEmpty());}
            g.disconnectInstrument(probe);g.setWorldInstrument(probe,List.of());assertEquals(2,g.status().islands());
        }
    }
    @Test void sourceEarthControlRegroupsIslandsAndPreservesSourceEnergy(){
        try(var g=new EmbeddedPermanentGrid()){
            g.importAll(List.of(source(1,0),resistor(2,1),ground(3,new BlockPos(0,64,2),.5)),List.of(cable(11,1,0,2,0,.25),cable(12,1,1,2,1,.25)));
            for(int t=0;t<5;t++)g.tick(t,8);
            double before=energy(g);assertEquals(2,g.status().islands());
            g.configureSourceEarth(id(1),true,.6);assertEquals(1,g.status().islands());near(before,energy(g));
            g.configureSourceEarth(id(1),true,.8);near(before,energy(g));assertEquals(.8,g.livePanel(id(1)).getDouble("earthQuality"));
            try(var restored=EmbeddedPermanentGrid.restore(g.save())){assertTrue(restored.livePanel(id(1)).getBoolean("earthReference"));assertEquals(1,restored.status().islands());near(before,energy(restored));}
            g.configureSourceEarth(id(1),false,.8);assertEquals(2,g.status().islands());near(before,energy(g));
        }
    }
    @Test void pilotLinkRejectsReplacementAndPersistsIdentity(){
        var n=new CompoundTag();n.putDouble("heat",0);n.putDouble("stress",0);n.putDouble("fuseHeat",0);n.putDouble("loss",0);n.putDouble("insulationWear",0);n.putDouble("limit",20);
        var b=n.copy();b.putDouble("limit",800);
        long p=new BlockPos(0,64,0).asLong(),z=new BlockPos(1,64,0).asLong();
        try(var g=new EmbeddedPermanentGrid()){
            g.importAll(List.of(new EmbeddedPermanentGrid.Device(id(1),p,"grid:PILOT",state("IEDGrid",n)),new EmbeddedPermanentGrid.Device(id(2),z,"grid:BREAKER",state("IEDGrid",b))),List.of());
            g.linkPilot(id(1),id(2));assertTrue(g.livePanel(id(1)).getBoolean("pilotAvailable"));
            try(var restored=EmbeddedPermanentGrid.restore(g.save())){assertTrue(restored.livePanel(id(1)).getBoolean("pilotAvailable"));restored.removeDevice(id(2));restored.putDevice(new EmbeddedPermanentGrid.Device(id(3),z,"grid:BREAKER",state("IEDGrid",b)));assertFalse(restored.livePanel(id(1)).getBoolean("pilotAvailable"));}
        }
    }
    @Test void remoteViewsNeverChangeTheElectricalGraph(){
        try(var g=new EmbeddedPermanentGrid();var control=new EmbeddedPermanentGrid()){
            pair(g);pair(control);
            g.viewPresent(id(1),true);
            for(int t=0;t<80;t++){
                if(t==10){g.viewPresent(id(1),false);g.viewPresent(id(2),true);}
                if(t==30)g.viewPresent(id(2),false);
                if(t==60)g.viewPresent(id(1),true);
                g.tick(t,8);control.tick(t,8);
                assertEquals(1,g.status().islands());
                assertEquals(control.voltage(term(2,0),term(2,1)).isPresent(),g.voltage(term(2,0),term(2,1)).isPresent());
                if(g.voltage(term(2,0),term(2,1)).isPresent())near(control.voltage(term(2,0),term(2,1)).orElseThrow(),g.voltage(term(2,0),term(2,1)).orElseThrow());
            }
            assertTrue(g.voltage(term(2,0),term(2,1)).orElseThrow()>230);
            near(energy(control),energy(g));
            assertTrue(energy(g)>0);
            assertEquals(80,g.status().solvedTicks());
            assertThrows(IllegalArgumentException.class,()->g.tick(79,8));
        }
    }
    @Test void checkpointRoundTripWithoutAnyLoadedView()throws IOException{
        byte[] bytes;double before,oldEnergy;
        try(var data=new EmbeddedGridSavedData()){
            var g=data.grid();pair(g);data.topologyChanged();
            for(int t=0;t<20;t++)data.tick(t,8);
            before=g.voltage(term(2,0),term(2,1)).orElseThrow();oldEnergy=energy(g);
            var out=new ByteArrayOutputStream();NbtIo.writeCompressed(data.save(new CompoundTag()),out);bytes=out.toByteArray();
            assertTrue(data.isDirty());
        }
        try(var restored=EmbeddedGridSavedData.load(NbtIo.readCompressed(new ByteArrayInputStream(bytes)))){
            assertFalse(restored.quarantined());
            var g=restored.grid();assertEquals(0,g.status().residentViews());
            assertEquals(2,g.status().devices());assertEquals(2,g.status().cables());
            near(oldEnergy,energy(g));
            assertTrue(g.voltage(term(2,0),term(2,1)).isEmpty());
            for(int t=20;t<30;t++)restored.tick(t,8);
            assertTrue(g.voltage(term(2,0),term(2,1)).orElseThrow()>230);
            assertEquals(before,g.voltage(term(2,0),term(2,1)).orElseThrow(),.1);
            assertTrue(energy(g)>oldEnergy);
        }
    }
    @Test void extendedLabDistributionUsesNativeGameGraphAndSurvivesReload(){
        var src=source(1,0);var ss=src.state();ss.getCompound("IEDSource").putDouble("DC",24);
        var cfg=new CompoundTag();for(String k:new String[]{"heat","stress","fuseHeat","loss","insulationWear"})cfg.putDouble(k,0);cfg.putDouble("limit",600);
        try(var g=new EmbeddedPermanentGrid()){
            g.importAll(List.of(new EmbeddedPermanentGrid.Device(src.id(),src.position(),src.type(),ss),
                new EmbeddedPermanentGrid.Device(id(2),new BlockPos(0,64,1).asLong(),"grid:LAB_EXTENDED_TERMINAL",state("IEDGrid",cfg.copy())),
                new EmbeddedPermanentGrid.Device(id(3),new BlockPos(0,64,2).asLong(),"grid:LAB_EXTENDED_JUNCTION",state("IEDGrid",cfg.copy())),
                resistor(4,3)),
                List.of(cable(11,1,0,2,0,.25),cable(12,2,1,3,0,.25),cable(13,3,3,4,0,.25),cable(14,4,1,1,1,.25)));
            for(int tick=0;tick<25;tick++)g.tick(tick,32);
            assertTrue(g.allIslandsConvergedLastTick());
            assertTrue(g.voltage(term(4,0),term(4,1)).orElseThrow()>20);
            assertFalse(g.livePanel(id(2)).getBoolean("failed"));
            assertFalse(g.livePanel(id(3)).getBoolean("failed"));
            try(var restored=EmbeddedPermanentGrid.restore(g.save())){
                assertEquals(4,restored.status().devices());assertEquals(4,restored.status().cables());
                for(int tick=0;tick<5;tick++)restored.tick(tick,32);
                assertTrue(restored.voltage(term(4,0),term(4,1)).orElseThrow()>20);
            }
        }
    }
    @Test void extendedLabInverterTransfersOrdinaryGameEnergyAndStopsAcrossReload(){
        // Exercise the actual native graph, control and persistence paths with
        // a benign low-voltage game circuit, not an equipment sizing test.
        var src=source(1,0);var ss=src.state();ss.getCompound("IEDSource").putDouble("DC",24);
        try(var g=new EmbeddedPermanentGrid()){
            g.importAll(List.of(new EmbeddedPermanentGrid.Device(src.id(),src.position(),src.type(),ss),
                new EmbeddedPermanentGrid.Device(id(2),new BlockPos(0,64,1).asLong(),
                    "converter:LAB_EXTENDED_INVERTER_SINGLE",new CompoundTag()),resistor(3,2)),
                List.of(cable(11,1,0,2,0,.25),cable(12,1,1,2,1,.25),
                    cable(13,2,2,3,0,.25),cable(14,2,3,3,1,.25)));
            var cfg=new CompoundTag();cfg.putDouble("volts",12);cfg.putDouble("hz",50);cfg.putBoolean("enabled",true);
            g.configureFamily(id(2),cfg);
            for(int t=0;t<60;t++){g.tick(t,128);assertTrue(g.allIslandsConvergedLastTick(),"tick "+t);}
            var panel=g.livePanel(id(2));
            assertTrue(panel.getBoolean("enabled"),panel.toString());
            assertTrue(panel.getDouble("inputJ")>0,panel.toString());
            assertTrue(panel.getDouble("outputJ")>0,panel.toString());
            assertTrue(panel.getDouble("outputJ")<=panel.getDouble("inputJ")+1e-6);
            assertTrue(panel.getDouble("storedJ")>=0);
            assertTrue(panel.getDouble("lossJ")>=0);
            assertEquals(panel.getDouble("inputJ"),panel.getDouble("outputJ")+panel.getDouble("storedJ")+panel.getDouble("lossJ"),1e-5);
            var saved=g.save();
            try(var restored=EmbeddedPermanentGrid.restore(saved)){
                var after=restored.livePanel(id(2));
                for(String key:List.of("inputJ","outputJ","storedJ","lossJ"))near(panel.getDouble(key),after.getDouble(key));
                var stop=new CompoundTag();stop.putBoolean("stop",true);restored.configureFamily(id(2),stop);
                assertFalse(restored.livePanel(id(2)).getBoolean("enabled"));
                for(int t=60;t<65;t++)restored.tick(t,128);
                var stopped=restored.livePanel(id(2));
                assertTrue(restored.allIslandsConvergedLastTick());
                assertFalse(stopped.getBoolean("enabled"));
                assertTrue(stopped.getDouble("storedJ")<=after.getDouble("storedJ"));
                assertTrue(stopped.getDouble("outputJ")<=after.getDouble("outputJ")+1e-5);
            }
        }
    }
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void converterIslandRetriesWholeIntervalWithoutDoubleCounting(boolean arithmetic) throws ReflectiveOperationException {
        var src=source(1,0);var ss=src.state();ss.getCompound("IEDSource").putDouble("DC",24);
        try(var g=new EmbeddedPermanentGrid()){
            g.importAll(List.of(new EmbeddedPermanentGrid.Device(src.id(),src.position(),src.type(),ss),
                new EmbeddedPermanentGrid.Device(id(2),new BlockPos(0,64,1).asLong(),
                    "converter:LAB_EXTENDED_INVERTER_SINGLE",new CompoundTag()),resistor(3,2)),
                List.of(cable(11,1,0,2,0,.25),cable(12,1,1,2,1,.25),
                    cable(13,2,2,3,0,.25),cable(14,2,3,3,1,.25)));
            var cfg=new CompoundTag();cfg.putDouble("volts",12);cfg.putDouble("hz",50);cfg.putBoolean("enabled",true);
            g.configureFamily(id(2),cfg);
            for(int tick=0;tick<60;tick++){g.tick(tick,128);assertTrue(g.allIslandsConvergedLastTick());}
            g.monitorCable(id(11));
            var saved=g.save();
            var index=EmbeddedPermanentGrid.class.getDeclaredField("byDevice");index.setAccessible(true);
            var island=((Map<?,?>)index.get(g)).get(id(1));
            var f=island.getClass().getDeclaredField("network");f.setAccessible(true);
            var network=(io.github.jvfl2006.industrialelectrodynamics.solverlab.ElectricalNetwork)f.get(island);
            int stamp=network.getStamp();
            network.innerHooks.add(new io.github.jvfl2006.industrialelectrodynamics.solverlab.ISolverHook(){
                public Collection<io.github.jvfl2006.industrialelectrodynamics.solverlab.IElectricNode> coupledNodes(){return List.of();}
                public void addResidual(io.github.jvfl2006.industrialelectrodynamics.solverlab.IResidualAdder residual){
                    if(network.getStamp()>=stamp+2){
                        if(arithmetic)throw new ArithmeticException("test-only converter transient");
                        residual.add(0,Double.NaN);
                    }
                }
            });
            try(var reference=EmbeddedPermanentGrid.restore(saved)){
                reference.tick(60,256);
                g.tick(60,128);
                assertFalse(g.suspended(id(2)),g.diagnosticReport());
                assertTrue(g.allIslandsConvergedLastTick());
                assertNotSame(island,((Map<?,?>)index.get(g)).get(id(1)));
                assertTrue(g.numericalDiagnostic(id(2)).isEmpty());
                assertTrue(g.meterReading(id(11)).isEmpty(),"reject partial meter windows");
                near(energy(reference),energy(g));
                var expected=reference.deviceState(id(2)).getCompound("IEDConverter");
                var actual=g.deviceState(id(2)).getCompound("IEDConverter");
                for(String key:List.of("inputJ","outputJ","storedJ","lossJ","lastBus","busEnvelope","lastOutputW"))near(expected.getDouble(key),actual.getDouble(key));
                assertFalse(actual.getBoolean("fault"));
                g.tick(61,128);assertFalse(g.suspended(id(2)));
            }
        }
    }
    @Test void everyAdvancedInverterFamilyDeliversOrdinaryGameEnergyAndRetainsStop(){
        // Same benign virtual bench supply for every registered inverter family.
        // This exercises native wiring and control, not equipment rating acceptance.
        for(var kind:ConverterKind.values()){
            if(kind.mode!=ConverterKind.Mode.INVERT)continue;
            var src=source(1,0);var ss=src.state();
            ss.getCompound("IEDSource").putDouble("DC",24);
            var devices=new ArrayList<EmbeddedPermanentGrid.Device>();
            devices.add(new EmbeddedPermanentGrid.Device(src.id(),src.position(),src.type(),ss));
            devices.add(new EmbeddedPermanentGrid.Device(id(2),new BlockPos(0,64,1).asLong(),"converter:"+kind.name(),new CompoundTag()));
            var cables=new ArrayList<EmbeddedPermanentGrid.Cable>();
            cables.add(cable(11,1,0,2,0,.25));cables.add(cable(12,1,1,2,1,.25));
            for(int phase=0;phase<kind.phases;phase++){
                long load=3+phase;
                devices.add(resistor(load,2+phase));
                cables.add(cable(13+2L*phase,2,kind.inputCount()+phase,load,0,.25));
                cables.add(cable(14+2L*phase,load,1,2,kind.terminals()-1,.25));
            }
            try(var g=new EmbeddedPermanentGrid()){
                g.importAll(devices,cables);
                var cfg=new CompoundTag();cfg.putDouble("volts",12);cfg.putDouble("hz",50);cfg.putBoolean("enabled",true);
                g.configureFamily(id(2),cfg);
                for(int tick=0;tick<60;tick++){
                    g.tick(tick,128);
                    assertTrue(g.allIslandsConvergedLastTick(),kind.id+" tick "+tick);
                }
                var panel=g.livePanel(id(2));
                assertTrue(panel.getBoolean("enabled"),kind.id+" "+panel);
                assertEquals("",panel.getString("faultCode"),kind.id);
                assertTrue(panel.getDouble("inputJ")>0,kind.id);
                assertTrue(panel.getDouble("outputJ")>0,kind.id);
                assertTrue(panel.getDouble("storedJ")>=0,kind.id);
                assertTrue(panel.getDouble("lossJ")>=0,kind.id);
                double input=panel.getDouble("inputJ");
                assertEquals(input,panel.getDouble("outputJ")+panel.getDouble("storedJ")+panel.getDouble("lossJ"),
                    Math.max(1e-5,input*1e-7),kind.id);
                double loadJ=0;
                for(int phase=0;phase<kind.phases;phase++){
                    double delivered=g.deviceState(id(3+phase)).getCompound("IEDDevice").getDouble("dissipated");
                    assertTrue(Double.isFinite(delivered)&&delivered>0,kind.id+" phase "+phase);
                    loadJ+=delivered;
                }
                assertTrue(loadJ<=panel.getDouble("outputJ")+1e-5,kind.id);
                try(var restored=EmbeddedPermanentGrid.restore(g.save())){
                    var before=restored.livePanel(id(2));
                    for(String key:List.of("inputJ","outputJ","storedJ","lossJ"))near(panel.getDouble(key),before.getDouble(key));
                    var stop=new CompoundTag();stop.putBoolean("stop",true);restored.configureFamily(id(2),stop);
                    for(int tick=60;tick<65;tick++)restored.tick(tick,128);
                    var after=restored.livePanel(id(2));
                    assertTrue(restored.allIslandsConvergedLastTick(),kind.id);
                    assertFalse(after.getBoolean("enabled"),kind.id);
                    assertFalse(after.getBoolean("live"),kind.id);
                    assertEquals("OFF",after.getString("status"),kind.id);
                    assertTrue(after.getDouble("outputJ")<=before.getDouble("outputJ")+1e-5,kind.id);
                }
            }
        }
    }
    @Test void manyIndependentGameCircuitsRetainCheckpointsAndIsolation(){
        auditIndependentGameCircuits(64);
        auditIndependentGameCircuits(256);
    }

    private void auditIndependentGameCircuits(int count){
        // Ordinary 24 V virtual circuits stress scheduling and persistence,
        // not high-voltage equipment design. No wall-clock TPS claim.
        var ds=new ArrayList<EmbeddedPermanentGrid.Device>();
        var cs=new ArrayList<EmbeddedPermanentGrid.Cable>();
        for(int j=0;j<count;j++){
            long a=2L*j+1,b=a+1;var original=source(a,2*j);
            var n=original.state();n.getCompound("IEDSource").putDouble("DC",24);
            ds.add(new EmbeddedPermanentGrid.Device(original.id(),original.position(),original.type(),n));
            ds.add(resistor(b,2*j+1));cs.add(cable(1000+a,a,0,b,0,.25));cs.add(cable(1000+b,a,1,b,1,.25));
        }
        try(var g=new EmbeddedPermanentGrid()){
            g.importAll(ds,cs);
            assertEquals(count,g.status().islands());
            for(int t=0;t<12;t++){g.tick(t,8);assertTrue(g.activeIslandsConvergedLastTick());}
            double[] energy=new double[count];
            for(int j=0;j<count;j++)energy[j]=g.deviceState(id(2L*j+1)).getCompound("IEDSource").getDouble("DeliveredJ");
            for(int j=0;j<count;j+=8)g.suspendIsland(id(2L*j+1));
            assertEquals(count/8,g.suspendedIslandCount());
            for(int t=12;t<20;t++){g.tick(t,8);assertTrue(g.activeIslandsConvergedLastTick());}
            try(var restored=EmbeddedPermanentGrid.restore(g.save())){
                assertEquals(count,restored.status().islands());assertEquals(count/8,restored.suspendedIslandCount());
                restored.tick(0,8);assertTrue(restored.activeIslandsConvergedLastTick());
                for(int j=0;j<count;j++){
                    long a=2L*j+1,b=a+1;
                    double now=restored.deviceState(id(a)).getCompound("IEDSource").getDouble("DeliveredJ");
                    if(j%8==0){assertEquals(energy[j],now);assertTrue(restored.voltage(term(b,0),term(b,1)).isEmpty());}
                    else{assertTrue(now>energy[j]);}
                }
                assertEquals(count/8,restored.resumeSuspended());
                for(int t=1;t<5;t++)restored.tick(t,8);
                assertTrue(restored.allIslandsConvergedLastTick());
                for(int j=0;j<count;j++)assertTrue(restored.deviceState(id(2L*j+1)).getCompound("IEDSource").getDouble("DeliveredJ")>energy[j]);
            }
        }
    }
    @Test void passiveMetersAndWatchedTerminalsRemainLocalAcrossIndependentIslands(){
        try(var g=new EmbeddedPermanentGrid()){
            g.importAll(List.of(source(1,0),resistor(2,10),source(3,30),resistor(4,40)),List.of(
                cable(11,1,0,2,0,.25),cable(12,1,1,2,1,.25),cable(13,3,0,4,0,.25),cable(14,3,1,4,1,.25)));
            g.monitorCable(id(11));g.monitorCable(id(13));
            g.monitorEffectTerminals(List.of(term(1,0),term(2,0),term(3,0),term(4,0)));
            for(int t=0;t<25;t++)g.tick(t,32);
            assertTrue(g.meterReading(id(11)).isPresent());assertTrue(g.meterReading(id(13)).isPresent());
            assertEquals(2,g.lastWorkload().attemptedIslands());assertEquals(64,g.lastWorkload().attemptedSubsteps());
            assertEquals(2,g.lastWorkload().meters());assertEquals(4,g.lastWorkload().watched());
            g.suspendIsland(id(1));g.tick(25,32);
            assertTrue(g.meterReading(id(11)).isEmpty());assertTrue(g.meterReading(id(13)).isPresent());
            assertEquals(1,g.lastWorkload().attemptedIslands());assertEquals(32,g.lastWorkload().attemptedSubsteps());
            try(var restored=EmbeddedPermanentGrid.restore(g.save())){assertNull(restored.lastWorkload());}
        }
    }
    @Test void ordinaryGameEnergyLedgerBalancesAcrossStepSizesAndReload(){
        // Game-only audit: equal fixed series branches allow their losses
        // to be independently cross-checked against the source loss ledger.
        for(boolean ac:new boolean[]{false,true})for(int steps:new int[]{128,256}){
            var src=source(1,0);var settings=src.state();var n=settings.getCompound("IEDSource");
            n.putDouble("DC",ac?0:24);n.putDouble("RMS",ac?24:0);n.putDouble("Hz",ac?60:0);
            try(var g=new EmbeddedPermanentGrid()){
                g.importAll(List.of(new EmbeddedPermanentGrid.Device(src.id(),src.position(),src.type(),settings),resistor(2,10)),
                    List.of(cable(11,1,0,2,0,.25),cable(12,1,1,2,1,.25)));
                for(int tick=0;tick<10;tick++){g.tick(tick,steps);assertTrue(g.allIslandsConvergedLastTick());}
                var before=g.deviceState(id(1)).getCompound("IEDSource");
                double loadBefore=g.deviceState(id(2)).getCompound("IEDDevice").getDouble("dissipated");
                for(int tick=10;tick<30;tick++){g.tick(tick,steps);assertTrue(g.allIslandsConvergedLastTick());}
                var after=g.deviceState(id(1)).getCompound("IEDSource");
                double loadAfter=g.deviceState(id(2)).getCompound("IEDDevice").getDouble("dissipated");
                double delivered=after.getDouble("DeliveredJ")-before.getDouble("DeliveredJ");
                double internal=after.getDouble("InternalLossJ")-before.getDouble("InternalLossJ");
                double load=loadAfter-loadBefore;
                assertTrue(delivered>0&&internal>0&&load>0);
                assertEquals(delivered,load+2*internal,Math.max(1e-6,delivered*1e-3),"AC="+ac+" substeps="+steps);
                try(var restored=EmbeddedPermanentGrid.restore(g.save())){
                    assertEquals(after.getDouble("DeliveredJ"),energy(restored));
                    assertEquals(loadAfter,restored.deviceState(id(2)).getCompound("IEDDevice").getDouble("dissipated"));
                    for(int tick=0;tick<10;tick++){restored.tick(tick,steps);assertTrue(restored.allIslandsConvergedLastTick());}
                    assertTrue(energy(restored)>after.getDouble("DeliveredJ"));
                }
            }
        }
    }

    @Test void reportDefinedNativeSolverWorkload(){
        // Reproducible game-only workload. Timing is diagnostic, not a
        // wall-clock assertion or a claim about an entire Minecraft server.
        int count=64,substeps=128,warmup=10,samples=20;
        var ds=new ArrayList<EmbeddedPermanentGrid.Device>();
        var cs=new ArrayList<EmbeddedPermanentGrid.Cable>();
        for(int j=0;j<count;j++){
            long a=2L*j+1,b=a+1;
            var src=source(a,2*j);var state=src.state();
            state.getCompound("IEDSource").putDouble("DC",24);
            ds.add(new EmbeddedPermanentGrid.Device(src.id(),src.position(),src.type(),state));
            ds.add(resistor(b,2*j+1));
            cs.add(cable(1000+a,a,0,b,0,.25));cs.add(cable(1000+b,a,1,b,1,.25));
        }
        try(var g=new EmbeddedPermanentGrid()){
            g.importAll(ds,cs);
            for(int t=0;t<warmup;t++){g.tick(t,substeps);assertTrue(g.allIslandsConvergedLastTick());}
            long[] timings=new long[samples];
            for(int t=0;t<samples;t++){
                long start=System.nanoTime();g.tick(warmup+t,substeps);timings[t]=System.nanoTime()-start;
                assertTrue(g.allIslandsConvergedLastTick());
            }
            Arrays.sort(timings);
            System.out.printf(Locale.ROOT,"IED_SOLVER_WORKLOAD islands=%d devices=%d cables=%d substeps=%d samples=%d median_ms=%.3f p95_ms=%.3f max_ms=%.3f%n",
                count,ds.size(),cs.size(),substeps,samples,timings[samples/2]/1e6,
                timings[(int)Math.ceil(samples*.95)-1]/1e6,timings[samples-1]/1e6);
            assertEquals(count,g.status().islands());assertEquals(0,g.suspendedIslandCount());
            for(int j=0;j<count;j++){
                long a=2L*j+1,b=a+1;
                assertTrue(g.voltage(term(b,0),term(b,1)).orElseThrow()>20);
                assertTrue(g.deviceState(id(a)).getCompound("IEDSource").getDouble("DeliveredJ")>0);
            }
        }
    }
    @Test void splittingAndMergingDoNotDiscardUnaffectedIslands(){
        try(var g=new EmbeddedPermanentGrid()){
            g.importAll(List.of(source(1,0),resistor(2,1750),source(3,20),resistor(4,30)),
                List.of(cable(11,1,0,2,0,.25),cable(12,1,1,2,1,.25),cable(13,3,0,4,0,.25),cable(14,3,1,4,1,.25)));
            for(int t=0;t<20;t++)g.tick(t,8);
            var other=g.voltage(term(4,0),term(4,1)).orElseThrow();var initial=energy(g);
            assertEquals(2,g.status().islands());
            g.disconnect(id(11));g.disconnect(id(12));
            assertEquals(3,g.status().islands());assertTrue(g.voltage(term(2,0),term(1,0)).isEmpty());
            // The unaffected island has not been rebuilt or invalidated.
            near(other,g.voltage(term(4,0),term(4,1)).orElseThrow());
            near(initial,energy(g));
            g.connect(cable(11,1,0,2,0,.25));g.connect(cable(12,1,1,2,1,.25));
            assertEquals(2,g.status().islands());
            for(int t=20;t<30;t++)g.tick(t,8);
            assertTrue(g.voltage(term(2,0),term(2,1)).orElseThrow()>230);
            g.removeDevice(id(2));assertEquals(2,g.status().cables());
        }
    }
    @Test void invalidTransactionsAndInvalidSavesAreNotSilentlyAccepted(){
        try(var g=new EmbeddedPermanentGrid()){
            pair(g);for(int t=0;t<10;t++)g.tick(t,8);
            var before=g.save();
            assertThrows(IllegalArgumentException.class,()->g.connect(cable(13,1,0,9,0,1)));
            assertThrows(IllegalArgumentException.class,()->g.putDevice(source(9,0)));
            assertEquals(before,g.save());
            var invalid=before.copy();invalid.putInt("Schema",999);
            try(var saved=EmbeddedGridSavedData.load(invalid)){
                assertTrue(saved.quarantined());assertEquals(invalid,saved.save(new CompoundTag()));
                assertThrows(IllegalStateException.class,saved::grid);
            }
        }
    }
    @Test void batchTopologyEditsAreAtomic(){
        try(var g=new EmbeddedPermanentGrid()){
            pair(g);
            g.tick(0,8);
            var before=g.save();
            assertThrows(IllegalArgumentException.class,()->g.editTopology(
                List.of(),List.of(id(11)),List.of(resistor(3,30)),
                List.of(cable(13,3,0,99,0,1))));
            assertEquals(before,g.save());
            g.editTopology(List.of(),List.of(),List.of(resistor(3,30)),
                List.of(cable(13,1,0,3,0,1),cable(14,1,1,3,1,1)));
            assertEquals(3,g.status().devices());
            assertEquals(4,g.status().cables());
            assertEquals(1,g.status().islands());
            assertEquals(id(3),g.deviceAt(new BlockPos(0,64,30).asLong()).orElseThrow());
            assertEquals(2,g.incidentCables(id(3)).size());
            g.editTopology(List.of(id(3)),List.of(),List.of(),List.of());
            assertEquals(2,g.status().devices());
            assertEquals(2,g.status().cables());
            assertTrue(g.deviceAt(new BlockPos(0,64,30).asLong()).isEmpty());
        }
    }
    @Test void persistentViewsRejectStaleEventsAndKeepRemoteTopology(){
        try(var data=new EmbeddedGridSavedData()){
            var pos=new BlockPos(0,64,0).asLong();
            data.editTopology(List.of(),List.of(),List.of(source(1,0),resistor(2,1750)),
                List.of(cable(11,1,0,2,0,.25),cable(12,1,1,2,1,.25)));
            assertTrue(data.isDirty());
            data.setDirty(false);
            var old=data.attachView(pos,id(1));
            assertThrows(IllegalStateException.class,()->data.attachView(pos,id(1)));
            assertFalse(data.isDirty());
            assertTrue(data.detachView(old));
            assertFalse(data.isDirty());
            assertEquals(2,data.grid().status().cables());
            var current=data.attachView(pos,id(1));
            assertFalse(data.detachView(old));
            assertFalse(data.destroyView(old));
            assertEquals(1,data.grid().status().residentViews());
            assertTrue(data.destroyView(current));
            assertTrue(data.isDirty());
            assertEquals(0,data.grid().status().cables());
            data.editTopology(List.of(),List.of(),List.of(source(3,0)),List.of());
            var replacement=data.attachView(pos,id(3));
            assertFalse(data.destroyView(current));
            assertThrows(IllegalArgumentException.class,()->data.attachView(pos,id(1)));
            assertEquals(id(3),data.grid().deviceAt(pos).orElseThrow());
            assertTrue(data.detachView(replacement));
            assertEquals(2,data.grid().status().devices());
        }
    }
    @Test void nativeResidentViewOwnerNeverDeletesTopologyOrAcceptsStaleIdentity(){
        try(var data=new EmbeddedGridSavedData();var views=new NativeDeviceViewOwner<Object>(data)){
            var g=data.grid();pair(g);var a=new BlockPos(0,64,0).asLong();var b=new BlockPos(0,64,1750).asLong();
            var first=new Object();var second=new Object();var replacement=new Object();
            var baseline=data.save(new CompoundTag());data.setDirty(false);
            views.reconcile(Map.of(a,new NativeDeviceViewOwner.View<>(id(1),first),b,new NativeDeviceViewOwner.View<>(id(2),second)));
            assertEquals(2,g.status().residentViews());assertTrue(views.matches(a,id(1),first));
            assertThrows(IllegalArgumentException.class,()->views.reconcile(Map.of(a,new NativeDeviceViewOwner.View<>(id(2),replacement))));
            assertTrue(views.matches(a,id(1),first));assertEquals(2,g.status().residentViews());
            views.reconcile(Map.of(b,new NativeDeviceViewOwner.View<>(id(2),second)));
            assertFalse(views.matches(a,id(1),first));assertEquals(1,g.status().residentViews());
            views.reconcile(Map.of(a,new NativeDeviceViewOwner.View<>(id(1),replacement),b,new NativeDeviceViewOwner.View<>(id(2),second)));
            assertFalse(views.matches(a,id(1),first));assertTrue(views.matches(a,id(1),replacement));
            assertEquals(2,g.status().residentViews());assertEquals(baseline,data.save(new CompoundTag()));assertFalse(data.isDirty());
            assertEquals(2,g.status().devices());assertEquals(2,g.status().cables());
            views.close();assertEquals(0,g.status().residentViews());assertEquals(2,g.status().cables());
        }
    }
    @Test void nativePanelIdentityRejectsReplacementDimensionAndGeneration(){
        var stamp=new NativePanelStamp(new net.minecraft.resources.ResourceLocation("minecraft","overworld"),id(100),id(1),123);
        assertEquals(stamp,NativePanelStamp.read(stamp.write()));assertDoesNotThrow(()->stamp.require(stamp.write()));
        var replaced=stamp.write();replaced.putUUID("Device",id(2));assertThrows(IllegalArgumentException.class,()->stamp.require(replaced));
        var generation=stamp.write();generation.putUUID("Generation",id(101));assertThrows(IllegalArgumentException.class,()->stamp.require(generation));
        var dimension=stamp.write();dimension.putString("Dimension","minecraft:the_nether");assertThrows(IllegalArgumentException.class,()->stamp.require(dimension));
        var position=stamp.write();position.putLong("Position",124);assertThrows(IllegalArgumentException.class,()->stamp.require(position));
        assertThrows(IllegalArgumentException.class,()->stamp.require(new CompoundTag()));
    }
    @Test void sharedSourceCodecPreservesExistingSettingsEnergyAndLegacySchema(){
        var settings=new io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings(true,0,120,60,30,.25,100);
        var snapshot=new io.github.jvfl2006.industrialelectrodynamics.physics.PersistentSourceModel.Snapshot(settings,true,.4,125,8);
        var n=SourceStateCodec.write(snapshot,true,.75);
        assertEquals(snapshot,SourceStateCodec.read(n));assertTrue(n.getBoolean("EarthReference"));assertEquals(.75,SourceEarthReference.quality(n));
        var legacy=n.copy();legacy.remove("ModelSchema");legacy.remove("Angle");legacy.remove("DeliveredJ");legacy.remove("InternalLossJ");
        var old=SourceStateCodec.read(legacy);assertEquals(settings,old.settings());assertTrue(old.tripped());assertEquals(Math.toRadians(30),old.angle(),1e-12);assertEquals(0,old.deliveredJ());
        var invalid=n.copy();invalid.remove("InternalLossJ");assertThrows(IllegalArgumentException.class,()->SourceStateCodec.read(invalid));
    }
    @Test void remoteMasterRetirementPreservesIdentityAndCannotDestroyReplacement(){
        try(var owner=new NativeAuthoritySavedData()){
            owner.initializeEmpty(id(100),0);var src=source(1,0);var state=src.state();
            var fp=new PersistentGridFootprint(List.of(
                new PersistentGridFootprint.Cell(src.position(),"industrialelectrodynamics:resistor_industrial","north",-1,1),
                new PersistentGridFootprint.Cell(new BlockPos(1,64,0).asLong(),"industrialelectrodynamics:resistor_industrial_large_section","north",1,-1)));
            state.put("IEDFootprint",fp.write());
            var spec=new EmbeddedPermanentGrid.Device(src.id(),src.position(),src.type(),state);owner.createDevice(spec);
            var retired=NativeRetiredMaster.of(spec);assertEquals(retired,NativeRetiredMaster.read(retired.write()));
            owner.removeDevice(NativeDeviceRemoval.prepare(owner.grid(),spec.id()),retired);
            assertTrue(owner.retiredMaster(id(1),src.position(),"source"));assertFalse(owner.retiredMaster(id(2),src.position(),"source"));
            assertThrows(IllegalArgumentException.class,()->owner.createDevice(spec));
            var replacement=source(2,0);owner.createDevice(replacement);
            try(var restored=NativeAuthoritySavedData.load(owner.save(new CompoundTag()))){
                assertTrue(restored.healthy(),restored.failure());assertEquals(List.of(retired),restored.retiredMasters());
                assertEquals(id(2),restored.grid().deviceAt(src.position()).orElseThrow());
                assertFalse(restored.retiredMaster(id(2),src.position(),"source"));
            }
        }
    }
    @Test void verifiedNativeProjectionIsDefensiveAndRejectsStaleViews(){
        try(var authority=new NativeAuthoritySavedData()){
            authority.initializeEmpty(id(100),0);var device=source(1,0);authority.createDevice(device);
            var projected=authority.projectDevice(device.position(),id(1),"source").orElseThrow();
            projected.getCompound("IEDSource").putDouble("DC",999);
            assertEquals(240,authority.projectDevice(device.position(),id(1),"source").orElseThrow().getCompound("IEDSource").getDouble("DC"));
            assertThrows(IllegalStateException.class,()->authority.projectDevice(device.position(),id(2),"source"));
            authority.configureSource(id(1),new io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings(true,36,0,0,0,.25,100));
            assertEquals(36,authority.projectDevice(device.position(),id(1),"source").orElseThrow().getCompound("IEDSource").getDouble("DC"));
            try(var restored=NativeAuthoritySavedData.load(authority.save(new CompoundTag()))){
                assertEquals(36,restored.projectDevice(device.position(),id(1),"source").orElseThrow().getCompound("IEDSource").getDouble("DC"));
            }
        }
    }
    @Test void freshAuthorityOwnsEmptyGraphAndCanAdmitFirstDevice(){
        try(var authority=new NativeAuthoritySavedData()){
            authority.initializeEmpty(id(100),0);
            assertTrue(authority.healthy());assertEquals(0,authority.grid().status().devices());
            assertTrue(authority.advance(1,8,true));
            authority.createDevice(source(1,0));
            assertThrows(IllegalStateException.class,()->authority.initializeEmpty(id(101),1));
            assertEquals(1,authority.grid().status().devices());
            try(var restored=NativeAuthoritySavedData.load(authority.save(new CompoundTag()))){
                assertTrue(restored.healthy(),restored.failure());assertEquals(id(100),restored.generation());
                assertEquals(1,restored.grid().status().devices());assertTrue(restored.initial().getList("Devices",10).isEmpty());
            }
        }
    }
    @Test void connectedRemovalPersistsRetiredCableIdentityAcrossRestart(){
        try(var seed=new EmbeddedGridSavedData();var authority=new NativeAuthoritySavedData()){
            seed.editTopology(List.of(),List.of(),List.of(source(1,0),resistor(2,10)),List.of());
            var material=NativeCableMaterial.of(io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile.IED_COPPER_16_INSULATED);
            var from=new CableSavedState.Endpoint(new BlockPos(0,64,0),0);var to=new CableSavedState.Endpoint(new BlockPos(0,64,10),0);
            var installation=NativeCableInstallation.create(id(11),from,to,new net.minecraft.world.phys.Vec3(0,64,0),new net.minecraft.world.phys.Vec3(0,64,10),material,-1);
            new NativeCableViewOwner(seed).install(installation);
            authority.commit(seed.save(new CompoundTag()),id(100),0);
            var plan=NativeDeviceRemoval.prepare(authority.grid(),id(2));
            assertEquals(List.of(id(11)),plan.ids());
            assertEquals(installation.installation().count(),plan.recoverable(plan.cables().get(0)));
            authority.removeDevice(plan);
            assertTrue(authority.retiredCable(id(11)));assertEquals(1,authority.grid().status().devices());assertEquals(0,authority.grid().status().cables());
            var saved=authority.save(new CompoundTag());
            try(var restored=NativeAuthoritySavedData.load(saved)){
                assertTrue(restored.healthy(),restored.failure());assertTrue(restored.retiredCable(id(11)));
                assertEquals(1,restored.grid().status().devices());assertEquals(0,restored.grid().status().cables());
                assertEquals(saved,restored.save(new CompoundTag()));
            }
        }
    }
    @Test void nativeRemovalRejectsUnverifiedInstallationsBeforeGraphMutation(){
        try(var data=new EmbeddedGridSavedData()){
            pair(data.grid());var before=data.save(new CompoundTag());data.setDirty(false);
            assertThrows(IllegalStateException.class,()->NativeDeviceRemoval.prepare(data.grid(),id(1)));
            assertEquals(before,data.save(new CompoundTag()));assertFalse(data.isDirty());
        }
    }
    @Test void failedPersistentEditLeavesViewAndCheckpointIntact(){
        try(var data=new EmbeddedGridSavedData()){
            data.editTopology(List.of(),List.of(),List.of(source(1,0),resistor(2,1750)),
                List.of(cable(11,1,0,2,0,.25),cable(12,1,1,2,1,.25)));
            var g=data.grid();
            var pos=new BlockPos(0,64,0).asLong();
            var lease=data.attachView(pos,id(1));
            data.setDirty(false);
            var before=data.save(new CompoundTag());
            assertThrows(IllegalArgumentException.class,()->data.editTopology(List.of(id(1)),List.of(),List.of(),
                List.of(cable(13,2,0,99,0,1))));
            assertFalse(data.isDirty());
            assertEquals(before,data.save(new CompoundTag()));
            assertEquals(2,g.incidentCables(id(1)).size());
            assertTrue(data.detachView(lease));
            try(var restored=EmbeddedGridSavedData.load(before)){
                assertFalse(restored.quarantined());
                assertEquals(2,restored.grid().incidentCables(id(1)).size());
                assertEquals(id(1),restored.grid().deviceAt(pos).orElseThrow());
                assertFalse(restored.detachView(lease));
            }
        }
    }
    private static PhysicalCableSnapshot physical(long n){
        var profile=io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile.IED_COPPER_16_INSULATED;
        var heat=new io.github.jvfl2006.industrialelectrodynamics.physics.RemoteCableThermal.State(
            profile,10,20,profile.thermalCapacity(10),1,20,150,0,20,false,false);
        var visual=new io.github.jvfl2006.industrialelectrodynamics.visual.CableVisual(id(n),
            new net.minecraft.world.phys.Vec3(0,64,0),new net.minecraft.world.phys.Vec3(0,64,10),
            1.04,1.04,.035f,new net.minecraft.resources.ResourceLocation("powergrid","textures/special/copper_wire.png"),-1);
        return new PhysicalCableSnapshot(id(n),heat.resistance(),heat,visual);
    }
    @Test void physicalCableOwnerPersistsGeometryAndRemovesItWithTopology(){
        try(var data=new EmbeddedGridSavedData()){
            data.editTopology(List.of(),List.of(),List.of(source(1,0),resistor(2,10)),List.of());
            var p=physical(11);var q=physical(12);
            data.connectPhysical(cable(11,1,0,2,0,p.resistance()),p);
            data.connectPhysical(cable(12,1,1,2,1,q.resistance()),q);
            assertEquals(p,data.grid().physicalCable(id(11)).orElseThrow());
            var before=data.save(new CompoundTag());data.setDirty(false);
            assertThrows(IllegalArgumentException.class,()->data.connectPhysical(cable(13,1,0,2,1,p.resistance()),p));
            assertEquals(before,data.save(new CompoundTag()));assertFalse(data.isDirty());
            try(var restored=EmbeddedGridSavedData.load(before)){
                assertFalse(restored.quarantined());
                assertEquals(p,restored.grid().physicalCable(id(11)).orElseThrow());
                assertEquals(0,restored.grid().status().residentViews());
                for(int t=0;t<20;t++)restored.tick(t,8);
                assertTrue(restored.grid().voltage(term(2,0),term(2,1)).orElseThrow()>230);
                assertEquals(p.visual(),restored.grid().physicalCable(id(11)).orElseThrow().visual());
                restored.disconnectPhysical(id(11));
                assertThrows(IllegalArgumentException.class,()->restored.grid().physicalCable(id(11)));
                restored.editTopology(List.of(id(2)),List.of(),List.of(),List.of());
                assertEquals(0,restored.grid().status().cables());
                assertTrue(restored.save(new CompoundTag()).getList("Cables",10).isEmpty());
            }
        }
    }
    @Test void nativeControlsRetainEnergyAndSurviveCheckpoint(){
        try(var data=new EmbeddedGridSavedData()){
            var g=data.grid();pair(g);
            for(int t=0;t<25;t++)data.tick(t,8);
            double delivered=energy(g);
            assertTrue(delivered>0);
            assertTrue(g.observeSource(id(1)).snapshot().orElseThrow().measurement().isPresent());
            var next=new io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings(true,120,0,0,0,.25,1000);
            data.setDirty(false);
            data.configureSource(id(1),next);
            assertTrue(data.isDirty());near(delivered,energy(g));
            assertTrue(g.voltage(term(2,0),term(2,1)).isEmpty());
            assertTrue(g.observeSource(id(1)).snapshot().orElseThrow().measurement().isEmpty());
            data.configureResistor(id(2),200);
            assertEquals(200,g.deviceState(id(2)).getCompound("IEDDevice").getDouble("resistance"));
            data.setDirty(false);
            assertThrows(IllegalArgumentException.class,()->data.configureResistor(id(1),100));
            assertFalse(data.isDirty());
            for(int t=25;t<50;t++)data.tick(t,8);
            assertTrue(g.voltage(term(2,0),term(2,1)).orElseThrow()>115);
            assertTrue(g.voltage(term(2,0),term(2,1)).orElseThrow()<121);
            assertTrue(energy(g)>delivered);
            try(var restored=EmbeddedGridSavedData.load(data.save(new CompoundTag()))){
                assertFalse(restored.quarantined());
                assertEquals(120,restored.grid().observeSource(id(1)).snapshot().orElseThrow().dcVolts());
                assertEquals(200,restored.grid().deviceState(id(2)).getCompound("IEDDevice").getDouble("resistance"));
                near(energy(g),energy(restored.grid()));
            }
        }
    }
    @Test void reactiveControlsPreserveStoredVariableAndCheckpointSettings(){
        for(var kind:List.of(LabKind.CAPACITOR,LabKind.REACTOR)){
            var c=new CompoundTag();c.putDouble("value",.1);c.putDouble("resistance",.05);c.putDouble("reactiveVoltage",5);c.putDouble("reactiveCurrent",2);
            try(var data=new EmbeddedGridSavedData()){
                var g=data.grid();
                g.importAll(List.of(new EmbeddedPermanentGrid.Device(id(1),new BlockPos(0,64,0).asLong(),kind.name(),state("IEDDevice",c))),List.of());
                double stored=g.livePanel(id(1)).getDouble("stored");
                data.setDirty(false);var before=data.save(new CompoundTag());
                assertThrows(IllegalArgumentException.class,()->data.configureReactive(id(1),Double.NaN,.1));assertFalse(data.isDirty());assertEquals(before,data.save(new CompoundTag()));
                data.configureReactive(id(1),.2,.1);
                assertTrue(data.isDirty());var panel=g.livePanel(id(1));
                assertEquals(kind.id,panel.getString("kind"));assertEquals(stored,panel.getDouble("stored"));assertEquals(.2,panel.getDouble("value"));assertEquals(.1,panel.getDouble("resistance"));assertEquals(.5*.2*stored*stored,panel.getDouble("energy"),1e-9);
                try(var restored=EmbeddedGridSavedData.load(data.save(new CompoundTag()))){
                    assertFalse(restored.quarantined(),restored.error());assertEquals(panel,restored.grid().livePanel(id(1)));
                }
            }
        }
    }
    @Test void nativeChargerBindsFourTerminalsAndDrawsEnergyFromSource(){
        try(var grid=new EmbeddedPermanentGrid()){
            var src=source(1,0);var input=src.state();input.getCompound("IEDSource").putDouble("DC",24);
            var charger=new LeadChargerModel();charger.configure(LeadChargerModelTest.settings());
            var tag=new CompoundTag();charger.writeState(tag);
            grid.importAll(List.of(new EmbeddedPermanentGrid.Device(id(1),src.position(),src.type(),input),
                new EmbeddedPermanentGrid.Device(id(3),new BlockPos(0,64,1).asLong(),"lead_charger",tag),resistor(2,2)),
                List.of(cable(11,1,0,3,0,.01),cable(12,1,1,3,1,.01),
                    cable(13,3,2,2,0,.01),cable(14,3,3,2,1,.01)));
            for(int tick=0;tick<100;tick++)grid.tick(tick,128);
            assertTrue(energy(grid)>0);
            var observation=grid.observeDevice(id(3));
            assertEquals("lead_charger",observation.kind());assertEquals(4,observation.terminalCount());
            assertTrue(observation.numbers().get("stored_J")>0);
            assertTrue(grid.voltage(term(2,0),term(2,1)).orElseThrow()>10);
            var saved=grid.save();
            try(var restored=EmbeddedPermanentGrid.restore(saved)){
                assertEquals(grid.deviceState(id(3)),restored.deviceState(id(3)));
            }
        }
    }
    private static EmbeddedPermanentGrid.Device ground(long n,BlockPos pos,double quality){
        var c=new CompoundTag();c.putDouble("heat",0);c.putDouble("stress",0);c.putDouble("fuseHeat",0);c.putDouble("loss",0);
        c.putDouble("insulationWear",0);c.putDouble("limit",500);
        new GroundElectrodeState(quality,true).write(c);
        return new EmbeddedPermanentGrid.Device(id(n),pos.asLong(),"grid:GROUND",state("IEDGrid",c));
    }
    private static EmbeddedPermanentGrid.Device mesh(long n,BlockPos pos,String facing){
        var c=new CompoundTag();c.putDouble("heat",0);c.putDouble("stress",0);c.putDouble("fuseHeat",0);c.putDouble("loss",0);
        c.putDouble("insulationWear",0);c.putDouble("limit",1800);
        var root=state("IEDGrid",c);var footprint=new ListTag();var cell=new CompoundTag();
        cell.putLong("Pos",pos.asLong());cell.putString("Facing",facing);cell.putInt("Large",0);footprint.add(cell);root.put("IEDFootprint",footprint);
        return new EmbeddedPermanentGrid.Device(id(n),pos.asLong(),"grid:MESH",root);
    }
    @Test void remoteElectrodesCompleteFiniteEarthReturnAndRestore(){
        try(var g=new EmbeddedPermanentGrid()){
            var src=source(1,0);var st=src.state();st.getCompound("IEDSource").putDouble("DC",24);
            g.importAll(List.of(new EmbeddedPermanentGrid.Device(src.id(),src.position(),src.type(),st),
                resistor(2,1750),ground(3,new BlockPos(1,64,0),1),ground(4,new BlockPos(1,64,1750),.5)),
                List.of(cable(11,1,0,2,0,.01),cable(12,1,1,3,0,.01),cable(13,2,1,4,0,.01)));
            for(int t=0;t<20;t++)g.tick(t,8);
            double current=Math.abs(g.cableCurrent(id(11)).orElseThrow());
            assertEquals(24/(100+2+4+.25+.03),current,.003);
            assertEquals(4,g.observeDevice(id(4)).numbers().get("earth_ohm"),1e-8);
            g.updateGround(id(4),new GroundElectrodeState(0,true));
            assertTrue(g.cableCurrent(id(11)).isEmpty());
            for(int t=20;t<25;t++)g.tick(t,8);
            assertTrue(Math.abs(g.cableCurrent(id(11)).orElseThrow())<.0001);
            g.updateGround(id(4),new GroundElectrodeState(.8,true));
            try(var restored=EmbeddedPermanentGrid.restore(g.save())){
                assertEquals(0,restored.status().residentViews());
                for(int t=25;t<30;t++)restored.tick(t,8);
                assertEquals(2.5,restored.observeDevice(id(4)).numbers().get("earth_ohm"),1e-8);
                assertTrue(Math.abs(restored.cableCurrent(id(11)).orElseThrow())>.22);
            }
        }
    }
    @Test void earthReferenceJoinsOtherwiseSeparateCableComponents(){
        try(var g=new EmbeddedPermanentGrid()){
            g.importAll(List.of(ground(1,new BlockPos(0,64,0),1),ground(2,new BlockPos(500,64,0),.5)),List.of());
            assertEquals(1,g.status().islands());assertEquals(0,g.status().cables());
            assertEquals(0,g.meshContactCount());
        }
    }
    @Test void meshContactsAreFiniteMetalConnectionsNotAutomaticEarth(){
        try(var g=new EmbeddedPermanentGrid()){
            var a=mesh(1,new BlockPos(0,64,0),"north");var b=mesh(2,new BlockPos(1,64,0),"east");
            g.importAll(List.of(a,b),List.of());
            assertEquals(1,g.status().islands());assertEquals(1,g.meshContactCount());assertEquals(0,g.status().cables());
            assertFalse(g.observeDevice(id(1)).flags().containsKey("earth"));
            try(var restored=EmbeddedPermanentGrid.restore(g.save())){
                assertEquals(1,restored.meshContactCount());assertEquals(0,restored.status().residentViews());
                restored.removeDevice(id(2));assertEquals(0,restored.meshContactCount());
            }
            var link=NativeEarthTopology.contacts(List.of(NativeEarthTopology.mesh(a.id(),a.position(),a.state()),
                NativeEarthTopology.mesh(b.id(),b.position(),b.state()))).get(0);
            assertEquals(term(1,1),link.a());assertEquals(term(2,3),link.b());
        }
    }
    @Test void missingSoilNeverCreatesEarth(){
        var s=GroundElectrodeState.read(new CompoundTag());
        assertFalse(s.valid());assertEquals(io.github.jvfl2006.industrialelectrodynamics.physics.GridProtection.OPEN_R,s.resistance());
        assertThrows(IllegalArgumentException.class,()->new GroundElectrodeState(Double.NaN,true));
        assertThrows(IllegalArgumentException.class,()->new GroundElectrodeState(.5,false));
    }
    @Test void nativeBatteryCommissioningAndTeslaControlsCheckpoint(){
        var n=new CompoundTag();n.putString("chemistry","LEAD_AGM");n.putDouble("soc",.5);n.putDouble("soh",1);n.putDouble("temperature",25);
        for(var key:List.of("polarization","cycles","damage","heatJ","terminalJ"))n.putDouble(key,0);
        try(var owner=new NativeAuthoritySavedData()){
            owner.initializeEmpty(id(100),0);
            owner.createDevice(new EmbeddedPermanentGrid.Device(id(1),new BlockPos(0,64,0).asLong(),"BATTERY_TEST",state("IEDBattery",n)));
            owner.createDevice(new EmbeddedPermanentGrid.Device(id(2),new BlockPos(1,64,0).asLong(),"tesla",TeslaNativeModelTest.formed(true,2,3,1)));
            var cmd=new CompoundTag();cmd.putBoolean("commission",true);cmd.putString("chemistry","LEAD_AGM");cmd.putDouble("soc",.7);
            var before=owner.checkpoint();assertThrows(IllegalArgumentException.class,()->owner.configureBattery(id(1),cmd,false,false));assertEquals(before,owner.checkpoint());
            owner.configureBattery(id(1),cmd,true,true);assertEquals(.7,owner.grid().livePanel(id(1)).getDouble("soc"),1e-12);
            var tesla=owner.grid().livePanel(id(2));tesla.putBoolean("enabled",false);owner.configureFamily(id(2),tesla);
            tesla.putDouble("trim",1.1);owner.configureFamily(id(2),tesla);
            assertEquals(1.1,owner.grid().livePanel(id(2)).getDouble("trim"),1e-12);
            try(var restored=NativeAuthoritySavedData.load(owner.save(new CompoundTag()))){
                assertTrue(restored.healthy(),restored.failure());
                assertEquals(.7,restored.grid().livePanel(id(1)).getDouble("soc"),1e-12);
                assertEquals(1.1,restored.grid().livePanel(id(2)).getDouble("trim"),1e-12);
            }
        }
    }
    @Test void nativeFamilySettingsPersistAndDisconnectedLineCanRebuild(){
        var phase=new CompoundTag();new EmbeddedPhaseModel(PhaseKind.SOURCE).writeState(phase);
        var line=new CompoundTag();new EmbeddedPhaseModel(PhaseKind.LINE).writeState(line);
        var conv=new CompoundTag();new EmbeddedConverterModel(ConverterKind.INVERTER_SINGLE).writeState(conv);
        var prot=new CompoundTag();new EmbeddedProtectionModel(ProtectionKind.BREAKER).writeState(prot);
        var charger=new CompoundTag();new LeadChargerModel().writeState(charger);
        try(var owner=new NativeAuthoritySavedData()){
            owner.initializeEmpty(id(100),0);
            String[] types={"phase:SOURCE","phase:LINE","converter:INVERTER_SINGLE","protection:BREAKER","lead_charger"};
            CompoundTag[] states={phase,line,conv,prot,charger};
            for(int i=0;i<types.length;i++)owner.createDevice(new EmbeddedPermanentGrid.Device(id(10+i),new BlockPos(i,64,0).asLong(),types[i],states[i]));
            var g=owner.grid();
            var s=g.livePanel(id(10));s.putDouble("volts",36);s.putBoolean("enabled",true);
            owner.configureFamily(id(10),s);assertEquals(36,g.livePanel(id(10)).getDouble("volts"));
            var l=g.livePanel(id(11));l.putDouble("length",50);owner.configureFamily(id(11),l);
            assertEquals(50,g.livePanel(id(11)).getDouble("length"));assertFalse(g.livePanel(id(11)).getBoolean("wired"));
            var c=g.livePanel(id(12));c.putDouble("volts",48);c.putDouble("hz",50);c.putBoolean("enabled",true);
            owner.configureFamily(id(12),c);assertEquals(48,g.livePanel(id(12)).getDouble("volts"));
            var p=g.livePanel(id(13));p.putDouble("amps",20);p.putBoolean("closed",true);
            owner.configureFamily(id(13),p);assertEquals(20,g.livePanel(id(13)).getDouble("amps"));
            var ch=g.livePanel(id(14));ch.putDouble("amps",15);ch.putBoolean("enabled",true);owner.configureFamily(id(14),ch);
            assertEquals(15,g.livePanel(id(14)).getDouble("amps"));
            var before=owner.checkpoint();c.putDouble("hz",Double.NaN);
            assertThrows(IllegalArgumentException.class,()->owner.configureFamily(id(12),c));assertEquals(before,owner.checkpoint());
            try(var restored=NativeAuthoritySavedData.load(owner.save(new CompoundTag()))){
                assertTrue(restored.healthy(),restored.failure());
                assertEquals(36,restored.grid().livePanel(id(10)).getDouble("volts"));
                assertEquals(50,restored.grid().livePanel(id(11)).getDouble("length"));
                assertEquals(48,restored.grid().livePanel(id(12)).getDouble("volts"));
                assertEquals(20,restored.grid().livePanel(id(13)).getDouble("amps"));
                assertEquals(15,restored.grid().livePanel(id(14)).getDouble("amps"));
            }
        }
    }
    @Test void nativeSwitchControlPersistsAndRejectsInvalidCommandsWithoutChangingCheckpoint(){
        var cfg=new CompoundTag();cfg.putDouble("heat",0);cfg.putDouble("stress",0);cfg.putDouble("fuseHeat",0);
        cfg.putDouble("loss",0);cfg.putDouble("insulationWear",0);cfg.putDouble("limit",800);
        var pos=new BlockPos(1,64,0).asLong();
        var sw=new EmbeddedPermanentGrid.Device(id(3),pos,"grid:BREAKER",state("IEDGrid",cfg));
        try(var owner=new NativeAuthoritySavedData()){
            owner.initializeEmpty(id(100),0);owner.createDevice(sw);
            owner.commandSwitch(id(3),true,false,400);
            var panel=owner.grid().livePanel(id(3));
            assertEquals("hv_breaker",panel.getString("device"));assertTrue(panel.getBoolean("switching"));
            assertTrue(panel.getBoolean("protection"));assertTrue(panel.getBoolean("requested"));
            assertEquals(400,panel.getDouble("limit"));
            var checkpoint=owner.checkpoint();
            assertThrows(IllegalArgumentException.class,()->owner.commandSwitch(id(3),false,false,801));
            assertThrows(IllegalArgumentException.class,()->owner.commandSwitch(id(3),false,false,Double.NaN));
            assertEquals(checkpoint,owner.checkpoint());assertTrue(owner.healthy());
            try(var restored=NativeAuthoritySavedData.load(owner.save(new CompoundTag()))){
                assertTrue(restored.healthy(),restored.failure());
                assertTrue(restored.grid().livePanel(id(3)).getBoolean("requested"));
                assertEquals(400,restored.grid().livePanel(id(3)).getDouble("limit"));
                restored.commandSwitch(id(3),false,true,400);
                assertFalse(restored.grid().livePanel(id(3)).getBoolean("requested"));
                assertFalse(restored.grid().livePanel(id(3)).getBoolean("tripped"));
            }
        }
    }
    @Test void airSwitchContinuesMidStrokeAfterRestoreAndRejectsDamagedCommands(){
        var cfg=new CompoundTag();cfg.putDouble("heat",0);cfg.putDouble("stress",0);cfg.putDouble("fuseHeat",0);
        cfg.putDouble("loss",0);cfg.putDouble("insulationWear",0);cfg.putDouble("limit",1000);
        AirSwitchGeometry.of(LargeEquipmentLayout.DISCONNECT).write(cfg);
        try(var g=new EmbeddedPermanentGrid()){
            var sw=new EmbeddedPermanentGrid.Device(id(3),new BlockPos(1,64,0).asLong(),"grid:DISCONNECT",state("IEDGrid",cfg));
            g.importAll(List.of(source(1,0),resistor(2,1750),sw),
                List.of(cable(11,1,0,3,0,.01),cable(12,3,1,2,0,.01),cable(13,1,1,2,1,.01)));
            g.commandSwitch(id(3),true,false,1000);
            for(int t=0;t<10;t++)g.tick(t,16);
            var before=g.deviceState(id(3)).getCompound("IEDGrid");
            assertEquals(10,before.getInt("motion"));
            assertEquals(AirSwitchGeometry.of(LargeEquipmentLayout.DISCONNECT).gap(10),before.getDouble("gap"),1e-12);
            try(var restored=EmbeddedPermanentGrid.restore(g.save())){
                restored.updateSwitchWeather(id(3),true);
                assertTrue(restored.observeDevice(id(3)).flags().get("weather_wet"));
                assertEquals(0,restored.status().residentViews());
                for(int t=10;t<25;t++)restored.tick(t,16);
                assertTrue(restored.observeDevice(id(3)).flags().get("closed"));
                assertTrue(restored.voltage(term(2,0),term(2,1)).orElseThrow()>200);
                restored.commandSwitch(id(3),false,false,1000);
                for(int t=25;t<50;t++)restored.tick(t,16);
                assertFalse(restored.observeDevice(id(3)).flags().get("closed"));
                assertEquals(0,restored.deviceState(id(3)).getCompound("IEDGrid").getInt("motion"));
                assertThrows(IllegalArgumentException.class,()->restored.commandSwitch(id(3),true,false,1001));
            }
        }
        cfg.putBoolean("failed",true);
        var damaged=new EmbeddedPersistentGridSeriesDevice(GridKind.DISCONNECT,state("IEDGrid",cfg));
        assertThrows(IllegalArgumentException.class,()->damaged.command(true,false,1000));
        assertThrows(IllegalArgumentException.class,()->damaged.command(false,true,1000));
    }
    @Test void fortySixKvCollectorDrivingTenToEightHundredTurnsPreservesIndependentIsland(){
        var supervisor = new CompoundTag();
        supervisor.putBoolean("formed", true);
        supervisor.putInt("p", 10);
        supervisor.putInt("s", 800);
        supervisor.putInt("segments", 12);
        var coils = new ListTag();
        for (int slot = 0; slot < 2; slot++) {
            var coil = new CompoundTag();
            coil.putInt("sign", 1);
            coil.putBoolean("secondary", slot == 1);
            coil.putInt("sections", slot + 1);
            coil.putLong("pos", new BlockPos(slot, 64, 5).asLong());
            coils.add(coil);
        }
        supervisor.put("coils", coils);
        var collector = new CompoundTag();
        collector.putDouble("voltageLimit", 50_000);
        try (var grid = new EmbeddedPermanentGrid()) {
            grid.importAll(List.of(source(1, 20), resistor(2, 21),
                new EmbeddedPermanentGrid.Device(id(3), 30, EmbeddedGeneratorDevices.AC_SINGLE, state("IEDGenerator", collector)),
                new EmbeddedPermanentGrid.Device(id(4), 40, "supervisor", state("IEDSupervisor", supervisor))),
                List.of(cable(11, 1, 0, 2, 0, .25), cable(12, 1, 1, 2, 1, .25),
                    cable(13, 3, 0, 4, 0, .01), cable(14, 3, 1, 4, 1, .01)));
            double previous = 0;
            for (int tick = 0; tick < 20; tick++) {
                grid.generatorDrive(id(3), 1800, 1000, 244, .5);
                grid.tick(tick, 128);
                assertFalse(grid.suspended(id(1)));
                if (tick > 1) assertTrue(energy(grid) > previous);
                previous = energy(grid);
                assertTrue(Double.isFinite(grid.deviceState(id(3)).getCompound("IEDGenerator").getDouble("temperature")));
            }
            try (var restored = EmbeddedPermanentGrid.restore(grid.save())) {
                near(previous, energy(restored));
                restored.tick(0, 128);
                assertTrue(energy(restored) > previous);
            }
        }
    }

    @Test void supervisorIndividualWindingEditsPersistAndRejectInvalidRequests(){
        var n=new CompoundTag();n.putInt("p",100);n.putInt("s",200);n.putInt("segments",20);n.putBoolean("formed",true);
        var coils=new ListTag();
        for(int j=0;j<3;j++){var c=new CompoundTag();c.putInt("sign",1);c.putBoolean("secondary",j>0);c.putInt("sections",1);c.putLong("pos",new BlockPos(j,64,5).asLong());coils.add(c);}n.put("coils",coils);
        try(var g=new EmbeddedPermanentGrid()){
            g.importAll(List.of(new EmbeddedPermanentGrid.Device(id(2),new BlockPos(0,64,6).asLong(),"supervisor",state("IEDSupervisor",n))),List.of());
            var cfg=new CompoundTag();cfg.putInt("windingIndex",2);cfg.putLong("windingPos",new BlockPos(2,64,5).asLong());cfg.putInt("windingSections",1);cfg.putInt("windingTurns",300);
            g.configureFamily(id(2),cfg);
            var panel=g.livePanel(id(2)).getList("coils",10);
            assertEquals(200,panel.getCompound(1).getInt("turns"));
            assertEquals(300,panel.getCompound(2).getInt("turns"));
            assertTrue(panel.getCompound(2).getBoolean("customTurns"));
            cfg.putInt("windingTurns",401);assertThrows(IllegalArgumentException.class,()->g.configureFamily(id(2),cfg));
            cfg.putInt("windingTurns",250);cfg.putLong("windingPos",0);assertThrows(IllegalArgumentException.class,()->g.configureFamily(id(2),cfg));
            assertEquals(300,g.livePanel(id(2)).getList("coils",10).getCompound(2).getInt("turns"));
            try(var restored=EmbeddedPermanentGrid.restore(g.save())){
                assertEquals(300,restored.livePanel(id(2)).getList("coils",10).getCompound(2).getInt("turns"));
                var defaults=new CompoundTag();defaults.putDouble("p",100);defaults.putDouble("s",150);restored.configureFamily(id(2),defaults);
                var reset=restored.livePanel(id(2)).getList("coils",10);
                assertEquals(150,reset.getCompound(2).getInt("turns"));assertFalse(reset.getCompound(2).getBoolean("customTurns"));
            }
        }
    }
    @Test void uhvDividerLoadsPassivelyAndRetainsOvervoltageIsolation(){
        var spec=source(1,0);var sourceState=spec.state();sourceState.getCompound("IEDSource").putDouble("DC",1_200_000);
        var divider=new CompoundTag();
        for(var key:List.of("heat","stress","fuseHeat","loss","insulationWear"))divider.putDouble(key,0);
        divider.putDouble("limit",1);
        try(var grid=new EmbeddedPermanentGrid()){
            grid.importAll(List.of(new EmbeddedPermanentGrid.Device(spec.id(),spec.position(),spec.type(),sourceState),
                new EmbeddedPermanentGrid.Device(id(2),new BlockPos(0,64,5).asLong(),"grid:UHV_DIVIDER",state("IEDGrid",divider))),
                List.of(cable(11,1,0,2,0,.01),cable(12,1,1,2,1,.01)));
            for(int tick=0;tick<25;tick++)grid.tick(tick,128);
            var panel=grid.livePanel(id(2));
            assertTrue(panel.getBoolean("primaryMeasured"),panel.toString());
            assertEquals(1200,grid.voltage(term(2,2),term(2,1)).orElseThrow(),.02);
            double sourceEnergy=energy(grid);
            assertTrue(sourceEnergy>0);
            assertEquals(sourceEnergy,panel.getDouble("loss"),sourceEnergy*.005);
            grid.configureSource(id(1),new io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings(true,2_000_000,0,0,0,.25,100));
            // 2 MV is above nominal but below the 5 MV absolute withstand.
            // A brief exposure must survive; save/reload must preserve the partial window.
            for(int tick=25;tick<30;tick++){
                grid.tick(tick,128);
                assertFalse(grid.livePanel(id(2)).getBoolean("failed"),"premature transient failure");
                assertFalse(grid.suspended(id(2)));
            }
            var exposure=grid.deviceState(id(2)).getCompound("IEDGrid").getCompound("dividerExposure");
            assertTrue(exposure.getDouble("elapsed")>0);
            assertTrue(exposure.getDouble("squareSeconds")>0);
            try(var restored=EmbeddedPermanentGrid.restore(grid.save())){
                assertEquals(exposure,restored.deviceState(id(2)).getCompound("IEDGrid").getCompound("dividerExposure"));
                int tick=30;
                while(tick<95&&!restored.livePanel(id(2)).getBoolean("failed")){
                    restored.tick(tick++,128);
                    assertFalse(restored.suspended(id(2)));
                }
                assertTrue(restored.livePanel(id(2)).getBoolean("failed"),"sustained overload must fail");
                assertEquals(1,restored.livePanel(id(2)).getDouble("insulationStress"),1e-9);
                restored.tick(tick,128);
                assertEquals(0,restored.voltage(term(2,2),term(2,1)).orElseThrow(),.01);
                try(var failedReload=EmbeddedPermanentGrid.restore(restored.save())){
                    failedReload.tick(tick+1,128);
                    assertTrue(failedReload.livePanel(id(2)).getBoolean("failed"));
                    assertFalse(failedReload.suspended(id(2)));
                    assertEquals(0,failedReload.voltage(term(2,2),term(2,1)).orElseThrow(),.01);
                }
            }
        }
    }
    @ParameterizedTest
    @ValueSource(doubles = {
        24, 220, 380, 1_000, 13_800, 34_500, 46_000, 100_000, 138_000,
        500_000, 1_000_000, 1_200_000, 3_680_000, 5_000_000, 10_000_000,
        13_800_000, 15_000_000, 50_000_000, 100_000_000
    })
    void experimentalRecorderMeasuresLoadedDcAndAcInNativeAuthority(double nominalVolts){
        var recorder = new EmbeddedPermanentGrid.Device(id(2), new BlockPos(0, 64, 5).asLong(),
                "EXPERIMENTAL_RECORDER", new CompoundTag());
        double branchResistance = LabKind.EXPERIMENTAL_RECORDER.defaultResistance;
        // A direct graph laboratory circuit, with explicit series resistors
        // representing the specified analytical reference rather than physical cable.
        double seriesResistance = branchResistance * .0001;
        try(var grid = new EmbeddedPermanentGrid()){
            grid.importAll(List.of(source(1, 0), recorder),
                    List.of(cable(11, 1, 0, 2, 0, seriesResistance),
                            cable(12, 1, 1, 2, 1, seriesResistance)));
            double expectedAmps = nominalVolts / (branchResistance + 2 * seriesResistance + .25);
            double expectedVolts = expectedAmps * branchResistance;
            for (int mode = 0; mode < 2; mode++){
                boolean ac = mode == 1;
                double before = energy(grid);
                grid.configureSource(id(1), new io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings(
                        true, ac ? 0 : nominalVolts, ac ? nominalVolts : 0, ac ? 60 : 0, 0, .25, 100));
                for(int tick = 0; tick < 30; tick++) grid.tick(mode * 30 + tick, 128);
                var panel = grid.livePanel(id(2));
                assertFalse(grid.suspended(id(2)), panel.toString());
                assertTrue(panel.getBoolean("measured"), panel.toString());
                assertEquals(expectedVolts, panel.getDouble("vrms"), expectedVolts * .001);
                assertEquals(expectedAmps, panel.getDouble("irms"), expectedAmps * .001);
                if (ac) assertEquals(60, panel.getDouble("frequency"), .5);
                double delivered = energy(grid) - before;
                double absorbed = expectedAmps * expectedAmps * (branchResistance + 2 * seriesResistance) * 1.5;
                assertEquals(absorbed, delivered, absorbed * .005, panel.toString());
            }
        }
    }
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void supervisorNativeWindingCircuitPreservesMagneticHistory(boolean constructedWinding) throws ReflectiveOperationException {
        var n=new CompoundTag();n.putInt("p",100);n.putInt("s",200);n.putInt("segments",12);n.putBoolean("formed",true);
        var coils=new ListTag();for(int j=0;j<2;j++){var c=new CompoundTag();c.putInt("sign",1);c.putBoolean("secondary",j==1);c.putInt("sections",1);c.putLong("pos",new BlockPos(j,64,5).asLong());if(constructedWinding)c.putIntArray("windingLanes",new int[]{1});coils.add(c);}n.put("coils",coils);
        var src=source(1,0);var sourceState=src.state();var cfg=sourceState.getCompound("IEDSource");cfg.putDouble("DC",0);cfg.putDouble("RMS",24);cfg.putDouble("Hz",60);
        try(var g=new EmbeddedPermanentGrid()){
            g.importAll(List.of(new EmbeddedPermanentGrid.Device(src.id(),src.position(),src.type(),sourceState),new EmbeddedPermanentGrid.Device(id(2),new BlockPos(0,64,5).asLong(),"supervisor",state("IEDSupervisor",n)),resistor(3,6)),
            List.of(cable(11,1,0,2,0,.01),cable(12,1,1,2,1,.01),cable(13,2,2,3,0,.01),cable(14,2,3,3,1,.01)));
            for(int t=0;t<60;t++){g.tick(t,128);assertTrue(g.allIslandsConvergedLastTick(),"supervisor network failed at tick "+t);}
            var panel=g.livePanel(id(2));assertTrue(panel.getBoolean("formed"));assertEquals(2,panel.getList("coils",10).size());
            var primary=panel.getList("coils",10).getCompound(0);var secondary=panel.getList("coils",10).getCompound(1);
            assertTrue(primary.getBoolean("measured"),"primary measurement missing: "+primary);assertTrue(secondary.getBoolean("measured"),"secondary measurement missing: "+secondary);
            assertTrue(primary.getDouble("vrms")>0,"primary "+primary);assertTrue(secondary.getDouble("vrms")>primary.getDouble("vrms")*1.4,"winding ratio: "+primary+" / "+secondary);
            assertTrue(panel.getDouble("copperLossJ")>0);
            assertTrue(panel.getDouble("magnetizingLossJ")>0);
            assertTrue(panel.getDouble("retainedHeatJ")>0);
            assertTrue(panel.getDouble("releasedHeatJ")>0);
            assertEquals(panel.getDouble("copperLossJ")+panel.getDouble("magnetizingLossJ"),panel.getDouble("trackedHeatJ"),1e-8);
            assertEquals(panel.getDouble("trackedHeatJ"),panel.getDouble("retainedHeatJ")+panel.getDouble("releasedHeatJ"),1e-8);
            assertEquals(20+panel.getDouble("retainedHeatJ")/panel.getDouble("heatCapacity"),panel.getDouble("temperature"));
            double cold = primary.getDouble("coldCopperResistance"), hot = primary.getDouble("copperResistance");
            assertTrue(cold > 0);
            if (constructedWinding) assertTrue(hot > cold);
            else assertEquals(cold, hot);
            var saved=g.deviceState(id(2)).getCompound("IEDSupervisor").getCompound("history");
            var corrupt=g.deviceState(id(2));corrupt.getCompound("IEDSupervisor").getCompound("history").putDouble("i0",Double.NaN);
            assertThrows(IllegalArgumentException.class,()->new EmbeddedSupervisorDevice(corrupt));
            var invalidTransformerHistory=new CompoundTag();invalidTransformerHistory.putDouble("mI",Double.NaN);
            assertThrows(IllegalArgumentException.class,()->new EmbeddedTransformerCircuitModel().read(invalidTransformerHistory));
            try(var restored=EmbeddedPermanentGrid.restore(g.save())){
                assertEquals(saved,restored.deviceState(id(2)).getCompound("IEDSupervisor").getCompound("history"));
                assertEquals(panel.getDouble("energy"),restored.livePanel(id(2)).getDouble("energy"),1e-8);
                assertEquals(panel.getDouble("copperLossJ"),restored.livePanel(id(2)).getDouble("copperLossJ"));
                assertEquals(panel.getDouble("magnetizingLossJ"),restored.livePanel(id(2)).getDouble("magnetizingLossJ"));
                assertEquals(panel.getDouble("temperature"),restored.livePanel(id(2)).getDouble("temperature"));
                assertEquals(panel.getDouble("retainedHeatJ"),restored.livePanel(id(2)).getDouble("retainedHeatJ"));
                assertEquals(panel.getDouble("releasedHeatJ"),restored.livePanel(id(2)).getDouble("releasedHeatJ"));
                assertEquals(hot, restored.livePanel(id(2)).getList("coils",10).getCompound(0).getDouble("copperResistance"));
                for(int t=60;t<65;t++)restored.tick(t,128);
                assertTrue(restored.allIslandsConvergedLastTick());
            }
            // A test-only numerical failure after a valid microstep must
            // restore the magnetic history and loss ledgers, not just voltage.
            var checkpoint=g.deviceState(id(2)).getCompound("IEDSupervisor");
            var sourceCheckpoint=g.deviceState(id(1)).getCompound("IEDSource");
            var index=EmbeddedPermanentGrid.class.getDeclaredField("byDevice");index.setAccessible(true);
            var island=((Map<?,?>)index.get(g)).get(id(2));
            var field=island.getClass().getDeclaredField("network");field.setAccessible(true);
            var network=(io.github.jvfl2006.industrialelectrodynamics.solverlab.ElectricalNetwork)field.get(island);
            int stamp=network.getStamp();
            network.innerHooks.add(new io.github.jvfl2006.industrialelectrodynamics.solverlab.ISolverHook(){
                public Collection<io.github.jvfl2006.industrialelectrodynamics.solverlab.IElectricNode> coupledNodes(){return List.of();}
                public void addResidual(io.github.jvfl2006.industrialelectrodynamics.solverlab.IResidualAdder residual){
                    if(network.getStamp()>=stamp+2)throw new ArithmeticException("test-only magnetic history rollback");
                }
            });
            g.tick(60,128);assertTrue(g.suspended(id(2)));
            var after=g.deviceState(id(2)).getCompound("IEDSupervisor");
            assertEquals(checkpoint.getCompound("history"),after.getCompound("history"));
            assertEquals(checkpoint.getDouble("copperLossJ"),after.getDouble("copperLossJ"),0);
            assertEquals(checkpoint.getDouble("magnetizingLossJ"),after.getDouble("magnetizingLossJ"),0);
            assertEquals(sourceCheckpoint.getDouble("DeliveredJ"),energy(g),0);
        }
    }
    @Test void independentVirtualSupervisorPathsPreserveSeparateHistoryAndDoNotEnergizeIdleGroup(){
        var n=new CompoundTag();n.putInt("p",100);n.putInt("s",100);n.putInt("segments",32);n.putBoolean("formed",true);
        var coils=new ListTag();
        for(int j=0;j<4;j++){
            var c=new CompoundTag();c.putInt("sign",1);c.putBoolean("secondary",j%2==1);c.putInt("sections",1);
            c.putLong("pos",new BlockPos(j,64,5).asLong());coils.add(c);
        }
        n.put("coils",coils);var groups=new ListTag();
        for(int j=0;j<2;j++){var path=new CompoundTag();path.putIntArray("slots",new int[]{2*j,2*j+1});path.putDouble("reluctance",12);path.putDouble("area",1);groups.add(path);}
        n.put("independentPaths",groups);
        var src=source(1,0);var ss=src.state();var cfg=ss.getCompound("IEDSource");cfg.putDouble("DC",0);cfg.putDouble("RMS",24);cfg.putDouble("Hz",60);
        var idle=source(4,8);var idleState=idle.state();idleState.getCompound("IEDSource").putBoolean("Enabled",false);
        try(var g=new EmbeddedPermanentGrid()){
            g.importAll(List.of(new EmbeddedPermanentGrid.Device(src.id(),src.position(),src.type(),ss),
                new EmbeddedPermanentGrid.Device(id(2),new BlockPos(0,64,5).asLong(),"supervisor",state("IEDSupervisor",n)),
                resistor(3,6),new EmbeddedPermanentGrid.Device(idle.id(),idle.position(),idle.type(),idleState),resistor(5,9)),
                List.of(cable(11,1,0,2,0,.01),cable(12,1,1,2,1,.01),cable(13,2,2,3,0,.01),cable(14,2,3,3,1,.01),
                    cable(15,4,0,2,4,.01),cable(16,4,1,2,5,.01),cable(17,2,6,5,0,.01),cable(18,2,7,5,1,.01)));
            for(int tick=0;tick<40;tick++){g.tick(tick,128);assertTrue(g.allIslandsConvergedLastTick(),"tick "+tick);}
            var panel=g.livePanel(id(2));
            assertEquals(2,panel.getInt("magneticPathCount"));assertFalse(panel.contains("flux"));
            assertTrue(g.deviceState(id(3)).getCompound("IEDDevice").getDouble("dissipated")>0);
            assertEquals(0,g.deviceState(id(5)).getCompound("IEDDevice").getDouble("dissipated"),1e-8);
            assertEquals(0,panel.getList("magneticPaths",10).getCompound(1).getDouble("energy"),1e-8);
            var saved=g.deviceState(id(2)).getCompound("IEDSupervisor").getCompound("history");
            assertTrue(saved.contains("flux1",6));assertEquals(0,saved.getDouble("flux1"),1e-8);
            try(var restored=EmbeddedPermanentGrid.restore(g.save())){
                assertEquals(saved,restored.deviceState(id(2)).getCompound("IEDSupervisor").getCompound("history"));
                restored.configureSource(id(4),new io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings(true,0,12,60,0,.25,100));
                for(int tick=40;tick<80;tick++){restored.tick(tick,128);assertTrue(restored.allIslandsConvergedLastTick(),"tick "+tick);}
                assertTrue(restored.deviceState(id(5)).getCompound("IEDDevice").getDouble("dissipated")>0);
                var corrupt=restored.deviceState(id(2));
                corrupt.getCompound("IEDSupervisor").getList("independentPaths",10).getCompound(1).putIntArray("slots",new int[]{0,3});
                assertThrows(IllegalArgumentException.class,()->new EmbeddedSupervisorDevice(corrupt));
            }
        }
    }
    @Test void gameWindingClassLimitsDifferentiateTheHighRangeFixtureAndLatchAcrossSave(){
        // Synthetic game circuit, not a real transformer design or insulation rating.
        for(double inputRms:new double[]{46_000,150_000})
        for(var family:List.of(SupervisorAssemblyClass.STANDARD,SupervisorAssemblyClass.INDUSTRIAL)){
            var n=new CompoundTag();n.putString("assemblyClass",family.name());n.putBoolean("formed",true);
            n.putInt("p",40000);n.putInt("s",40000);n.putInt("segments",240);
            var coils=new ListTag();
            for(int j=0;j<2;j++){
                var c=new CompoundTag();c.putInt("sign",1);c.putBoolean("secondary",j==1);
                c.putInt("sections",100);c.putLong("pos",new BlockPos(j,64,5).asLong());coils.add(c);
            }
            n.put("coils",coils);
            var src=source(1,0);var cfg=src.state();
            var sourceSettings=cfg.getCompound("IEDSource");
            sourceSettings.putDouble("DC",0);sourceSettings.putDouble("RMS",inputRms);sourceSettings.putDouble("Hz",60);
            var meter=new EmbeddedPermanentGrid.Device(id(3),new BlockPos(0,64,8).asLong(),"EXPERIMENTAL_RECORDER",new CompoundTag());
            try(var grid=new EmbeddedPermanentGrid()){
                grid.importAll(List.of(new EmbeddedPermanentGrid.Device(src.id(),src.position(),src.type(),cfg),
                    new EmbeddedPermanentGrid.Device(id(2),new BlockPos(0,64,5).asLong(),"supervisor",state("IEDSupervisor",n)),meter,
                    source(4,12),resistor(5,16)),
                    List.of(cable(11,1,0,2,0,.01),cable(12,1,1,2,1,.01),
                        cable(13,2,2,3,0,.01),cable(14,2,3,3,1,.01),
                        cable(15,4,0,5,0,.25),cable(16,4,1,5,1,.25)));
                for(int tick=0;tick<30;tick++){grid.tick(tick,128);assertFalse(grid.suspended(id(2)),"game fixture suspended: "+family+" tick "+tick);}
                var panel=grid.livePanel(id(2));boolean expectTrip=family==SupervisorAssemblyClass.STANDARD&&inputRms==150_000;
                assertEquals(family.gameInsulationPeak(),panel.getDouble("insulationLimit"),0);
                if(expectTrip)assertTrue(panel.getDouble("insulationPeak")>family.gameInsulationPeak(),panel.toString());
                assertEquals(expectTrip,panel.getBoolean("insulationTripped"),family+" "+panel);
                assertTrue(panel.getDouble("insulationPeak")>0);
                if(expectTrip){
                    assertEquals(0,panel.getDouble("energy"),0);
                    var cmd=new CompoundTag();cmd.putBoolean("resetInsulation",true);
                    assertThrows(IllegalArgumentException.class,()->grid.configureFamily(id(2),cmd));
                }else{
                    assertTrue(grid.livePanel(id(3)).getDouble("vrms")>1000,"game recorder "+grid.livePanel(id(3)));
                    assertTrue(energy(grid)>0);
                }
                double independent=grid.deviceState(id(4)).getCompound("IEDSource").getDouble("DeliveredJ");
                try(var restored=EmbeddedPermanentGrid.restore(grid.save())){
                    assertEquals(expectTrip,restored.livePanel(id(2)).getBoolean("insulationTripped"));
                    restored.tick(30,128);
                    assertFalse(restored.suspended(id(5)));
                    assertTrue(restored.deviceState(id(4)).getCompound("IEDSource").getDouble("DeliveredJ")>independent);
                }
            }
        }
    }
    @Test void teslaNativeGridRetainsReservoirAndControlsAcrossSave(){
        try(var g=new EmbeddedPermanentGrid()){
            var src=source(1,0);var n=src.state();n.getCompound("IEDSource").putDouble("DC",100);
            var tesla=new EmbeddedPermanentGrid.Device(id(2),new BlockPos(0,64,1750).asLong(),"tesla",TeslaNativeModelTest.formed(false,2,3,1));
            g.importAll(List.of(new EmbeddedPermanentGrid.Device(src.id(),src.position(),src.type(),n),tesla),
                List.of(cable(11,1,0,2,0,.01),cable(12,1,1,2,1,.01)));
            g.commandTesla(id(2),true);
            for(int t=0;t<30;t++)g.tick(t,64);
            double stored=g.observeDevice(id(2)).numbers().get("stored_J");assertTrue(stored>0);
            try(var restored=EmbeddedPermanentGrid.restore(g.save())){
                assertEquals(0,restored.status().residentViews());
                assertEquals(stored,restored.observeDevice(id(2)).numbers().get("stored_J"),1e-8);
                restored.commandTesla(id(2),false);
                for(int t=30;t<60;t++)restored.tick(t,64);
                assertTrue(restored.observeDevice(id(2)).numbers().get("stored_J")<stored);
                assertFalse(restored.observeDevice(id(2)).flags().get("enabled"));
                assertThrows(IllegalArgumentException.class,()->restored.commandTesla(id(1),true));
            }
        }
    }
}
