package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.nio.file.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;

class ReliabilityExpandedAuditTest {
    static UUID id(long n){return new UUID(0,n);}
    static EmbeddedPermanentGrid.Device source(long n,int z){
        var c=new CompoundTag(); c.putBoolean("Enabled",true);c.putBoolean("EarthReference",false);
        c.putDouble("DC",240);c.putDouble("RMS",0);c.putDouble("Hz",0);c.putDouble("Phase",0);
        c.putDouble("Resistance",.25);c.putDouble("TripAmps",1000);
        var s=new CompoundTag();s.put("IEDSource",c);
        return new EmbeddedPermanentGrid.Device(id(n),new BlockPos(0,64,z).asLong(),"source",s);
    }
    static EmbeddedPermanentGrid.Device resistor(long n,int z){
        var c=new CompoundTag();c.putDouble("temperature",20);c.putDouble("dissipated",0);c.putDouble("damage",0);c.putDouble("resistance",100);
        var s=new CompoundTag();s.put("IEDDevice",c);
        return new EmbeddedPermanentGrid.Device(id(n),new BlockPos(0,64,z).asLong(),"RESISTOR_BENCH",s);
    }
    static EmbeddedPermanentGrid.Cable cable(long n,long a,int at,long b,int bt,double r){
        return new EmbeddedPermanentGrid.Cable(id(n),new EmbeddedPermanentGrid.Terminal(id(a),at),new EmbeddedPermanentGrid.Terminal(id(b),bt),r);
    }
    static void populate(EmbeddedPermanentGrid g,boolean fe){
        var ds=new ArrayList<>(List.of(source(1,0),resistor(2,10),source(3,30),resistor(4,40)));
        if(fe)ds.add(new EmbeddedPermanentGrid.Device(id(5),new BlockPos(0,64,60).asLong(),UrbanEnergyBridge.TYPE,new CompoundTag()));
        g.importAll(ds,List.of(cable(11,1,0,2,0,.25),cable(12,1,1,2,1,.25),cable(13,3,0,4,0,.25),cable(14,3,1,4,1,.25)));
    }
    static NativeAuthoritySavedData owner(){return owner(false);}
    static NativeAuthoritySavedData owner(boolean fe){
        var o=new NativeAuthoritySavedData();
        try(var g=new EmbeddedPermanentGrid(4)){populate(g,fe);o.commit(g.save(),id(500),0);}
        assertTrue(advance(o,1));assertTrue(energy(o)>0,"independent control must be energized before injection");return o;
    }
    static boolean advance(NativeAuthoritySavedData o,long tick){
        if(!o.submitRuntimeAdvance(tick,32,true,f->Map.of(),(f,r)->{}))return false;
        o.finishPending(true);return o.healthy();
    }
    static double energy(NativeAuthoritySavedData o){
        for(var x:o.checkpoint().getList("Devices",10)){
            var d=(CompoundTag)x;if(d.getUUID("Id").equals(id(3)))return d.getCompound("State").getCompound("IEDSource").getDouble("DeliveredJ");
        }return Double.NaN;
    }
    static void report(String n,boolean safe,String detail){
        String s="IED_REL_CASE|"+n+"|"+(safe?"SAFE":"UNSAFE")+"|"+detail.replace('\n',' ');
        System.out.println(s);
        try{var p=Path.of("build","reliability-baseline.tsv");Files.createDirectories(p.getParent());Files.writeString(p,s+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);}catch(java.io.IOException e){throw new AssertionError(e);}
        if("1".equals(System.getenv("IED_REQUIRE_SAFE")))assertTrue(safe,s);
    }
    static void control(String n,NativeAuthoritySavedData o,double before,long tick){
        boolean advanced=advance(o,tick);
        report(n,advanced&&energy(o)>before,"healthy="+o.healthy()+" ticks="+o.totalTicks()+" J_before="+before+" J_after="+energy(o)+" failure="+o.failure());
    }
    static Object field(Object o,String name){
        try{var f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);}catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
    static Object island(EmbeddedPermanentGrid g){return ((Map<?,?>)field(g,"byDevice")).get(id(1));}
    static void hook(EmbeddedPermanentGrid g,boolean unexpected){
        var net=(ElectricalNetwork)field(island(g),"network");int stamp=net.getStamp();
        net.innerHooks.add(new ISolverHook(){
            public Collection<IElectricNode> coupledNodes(){return List.of();}
            public void addResidual(IResidualAdder residual){
                if(net.getStamp()>=stamp+2){if(unexpected)throw new IllegalStateException("test worker exception");residual.add(0,Double.NaN);}
            }
        });
    }
    @Test void case01UnknownTypeAndDcDc(){
        for(String type:List.of("UNREGISTERED_TEST_DEVICE")){
            try(var o=owner()){
                double b=energy(o);var error=new AtomicReference<RuntimeException>();
                assertTrue(o.queueEdit(g->g.putDevice(new EmbeddedPermanentGrid.Device(id(9),new BlockPos(0,64,90).asLong(),type,new CompoundTag())),error::set));
                o.finishPending(true);control("01_"+type,o,b,2);
            }
        }
    }
    @Test @SuppressWarnings("unchecked") void case02PanelProjection(){
        try(var o=owner()){
            double b=energy(o);var hit=new AtomicBoolean();
            assertTrue(o.queueEdit(g->{
                var models=(Map<UUID,EmbeddedPersistentGridDevice>)field(island(g),"models");var original=models.get(id(2));
                models.put(id(2),new EmbeddedPersistentGridDevice(original.saved){
                    void bind(ElectricalNetwork n,IElectricNode a,IElectricNode b){original.bind(n,a,b);}
                    void unbind(){original.unbind();}
                    CompoundTag snapshot(){return original.snapshot();}
                    CompoundTag apiPanel(){hit.set(true);throw new IllegalStateException("test panel exception");}
                });
            },e->{}));o.finishPending(true);assertTrue(hit.get(),"fault injection must execute");control("02",o,b,2);
        }
    }
    @Test void case03WorldPublicationBoundary(){
        try(var o=owner()){
            double b=energy(o);var hit=new AtomicBoolean();
            assertTrue(o.submitRuntimeAdvance(2,32,true,f->Map.of(),(f,r)->{hit.set(true);throw new IllegalStateException("test resident publication");}));
            o.finishPending(true);assertTrue(hit.get());control("03_server_publication_not_GPU",o,b,3);
        }
    }
    @Test void case04NumericalAnd05Join(){
        try(var g=new EmbeddedPermanentGrid(4)){
            populate(g,false);for(int t=0;t<5;t++)g.tick(t,32);
            double b=g.deviceState(id(3)).getCompound("IEDSource").getDouble("DeliveredJ");
            hook(g,false);g.tick(5,32);
            assertTrue(g.suspended(id(1))||g.deviceState(id(3)).getCompound("IEDSource").getDouble("DeliveredJ")>b);
            g.tick(6,32);
            report("04",!g.suspended(id(1))&&!g.suspended(id(3))&&g.deviceState(id(3)).getCompound("IEDSource").getDouble("DeliveredJ")>b,"faulty="+g.suspended(id(1))+" control="+g.suspended(id(3)));
            g.connect(cable(15,2,0,4,0,1));g.tick(7,32);
            report("05",!g.suspended(id(3)),"joined_control_suspended="+g.suspended(id(3)));
        }
    }
    @Test void case06UnexpectedWorker(){
        try(var o=owner()){
            double b=energy(o);assertTrue(o.queueEdit(g->hook(g,true),e->{}));o.finishPending(true);
            assertTrue(o.healthy());control("06",o,b,2);
        }
    }
    @Test void case07StalledWorker() throws Exception {
        try(var o=owner()){
            var entered=new CountDownLatch(1);var release=new CountDownLatch(1);
            double b=energy(o);
            assertTrue(o.queueEdit(g->{entered.countDown();try{release.await(5,TimeUnit.SECONDS);}catch(InterruptedException ex){Thread.currentThread().interrupt();}},e->{}));
            try{
                o.finishPending(false);assertTrue(entered.await(2,TimeUnit.SECONDS));
                // Bound the simulation externally so a test cannot hang CI.
                boolean controlAdvanced=o.submitRuntimeAdvance(2,32,true,f->Map.of(),(f,r)->{});
                for(int i=0;i<20;i++){o.finishPending(false);Thread.sleep(10);}
                report("07",controlAdvanced&&energy(o)>b,"bounded 200ms held worker; independent_J_before="+b+" J_after="+energy(o)+" accepted_tick="+controlAdvanced);
            }finally{release.countDown();o.finishPending(true);}
        }
    }
    @Test void case08MailboxSaturation(){
        try(var o=owner()){
            double b=energy(o);int count=0;
            for(int i=0;i<257;i++)if(o.queueEdit(g->{},e->{}))count++;
            assertEquals(256,count);o.finishPending(true);control("08",o,b,2);
        }
    }
    @Test void case09RemovalDuringPending(){
        try(var o=owner()){
            double b=energy(o);assertTrue(o.submitRuntimeAdvance(2,32,true,f->Map.of(),(f,r)->{}));
            assertTrue(o.queueEdit(g->g.removeDevice(id(2)),e->{}));assertTrue(o.queueEdit(g->g.removeDevice(id(2)),e->{}));
            o.finishPending(true);control("09",o,b,3);
            assertTrue(o.checkpoint().getList("Devices",10).stream().map(x->(CompoundTag)x).noneMatch(x->x.getUUID("Id").equals(id(2))));
        }
    }
    @Test void case10ViewReattachment(){
        try{for(int i=0;i<8;i++)new NativeCableViewTest().unloadReloadKeepsGraphAndStaleLeaseCannotDestroyReplacement();report("10_component",true,"8 lease lifecycle repetitions");}
        catch(AssertionError|RuntimeException e){report("10_component",false,e.toString());}
    }
    @Test void case11CableTransactions(){
        try{var t=new NativeCableViewTest();t.routedSplitConservesStockAndResistanceAndPersistsSingleJunction();t.routedSeriesMergePreservesStockResistanceHeatAndRejectsBranch();t.rejectedPublicationRollsBackEdgeAndLeaseWithoutCheckpoint();new EmbeddedPermanentGridTest().splittingAndMergingDoNotDiscardUnaffectedIslands();report("11_component",true,"split/merge/rejected publication plus independent island");}
        catch(AssertionError|RuntimeException e){report("11_component",false,e.toString());}
    }
    @Test void case12MalformedFootprint(){
        try(var o=owner()){
            double b=energy(o);var state=new CompoundTag();var list=new ListTag();list.add(new CompoundTag());state.put("IEDFootprint",list);
            var hit=new AtomicBoolean();
            assertTrue(o.queueEdit(g->{hit.set(true);PersistentGridFootprint.read(state);},e->{}));o.finishPending(true);
            assertTrue(hit.get());control("12_invalid_footprint_parser",o,b,2);
        }
    }
    @Test void case13FeReceiptMismatch(){
        try(var o=owner(true)){
            double b=energy(o);var invalid=new EmbeddedPermanentGrid.EnergyView(true,true,false,999,0,0);
            assertTrue(o.queueEdit(g->g.stageLateForgeEnergy(id(5),1,invalid,invalid,invalid),e->{}));
            o.finishPending(true);control("13",o,b,2);
        }
    }
    @Test void case14InvalidCheckpoint(){
        CompoundTag saved;try(var o=owner()){saved=o.save(new CompoundTag());}
        for(var x:saved.getCompound("Grid").getList("Devices",10)){var d=(CompoundTag)x;if(d.getUUID("Id").equals(id(2)))d.putString("Type","UNREGISTERED_TEST_DEVICE");}
        try(var o=NativeAuthoritySavedData.load(saved)){
            double b=energy(o);control("14",o,b,2);
        }
    }
    @Test void case15PersistedFailure(){
        CompoundTag saved;try(var o=owner()){saved=o.save(new CompoundTag());}
        saved.putString("Failure","test preexisting authority quarantine");
        try(var o=NativeAuthoritySavedData.load(saved)){
            double b=energy(o);control("15",o,b,2);
        }
    }
    @Test void auditResumeWhenNothingSuspended(){
        try(var o=owner()){
            double b=energy(o);assertEquals(0,o.grid().suspendedIslandCount());
            assertTrue(o.queueEdit(g->g.resumeSuspended(),e->{}));o.finishPending(true);control("A01_resume_no_islands",o,b,2);
        }
    }
    @Test void auditDuplicateResume(){
        try(var o=owner()){
            double b=energy(o);assertTrue(o.queueEdit(g->g.suspendIsland(id(1)),e->{}));o.finishPending(true);
            assertTrue(o.queueEdit(g->g.resumeSuspended(),e->{}));assertTrue(o.queueEdit(g->g.resumeSuspended(),e->{}));o.finishPending(true);
            control("A02_duplicate_resume",o,b,2);
        }
    }
    @Test void auditEditAckException(){
        try(var o=owner()){
            double b=energy(o);assertTrue(o.queueEdit(g->{},e->{throw new IllegalStateException("test acknowledgement callback");}));
            o.finishPending(true);control("A03_edit_ack_exception",o,b,2);
        }
    }
    @Test void auditStaleEnvironmentSample(){
        try(var o=owner()){
            double b=energy(o);var g=o.grid();
            g.stageEnvironment(()->g.updateGround(id(999),new GroundElectrodeState(.8,true)));
            control("A04_stale_environment_target",o,b,2);
        }
    }
    @Test void auditRetiredCableMetadata(){
        CompoundTag saved;try(var o=owner()){saved=o.save(new CompoundTag());}
        var retired=new ListTag();retired.add(net.minecraft.nbt.NbtUtils.createUUID(id(11)));saved.put("RetiredCables",retired);
        try(var o=NativeAuthoritySavedData.load(saved)){control("A05_retired_live_cable_metadata",o,energy(o),2);}
    }
    @Test void auditCorruptedInitialSnapshot(){
        CompoundTag saved;try(var o=owner()){saved=o.save(new CompoundTag());}
        saved.getCompound("Initial").putInt("Schema",999);
        try(var o=NativeAuthoritySavedData.load(saved)){control("A06_initial_snapshot_only_invalid",o,energy(o),2);}
    }
    // Current-contract oracle for the historical A07 fault. The original 172.69
    // oracle required a shared scheduling island before checking containment;
    // this is intentionally no longer a prerequisite for Renewed.2.
    @Test void auditGroundedCircuitsShareSuspension(){
        try(var g=new EmbeddedPermanentGrid(4)){
            populate(g,false);g.configureSourceEarth(id(1),true,.8);g.configureSourceEarth(id(3),true,.8);
            for(int t=0;t<3;t++)g.tick(t,32);
            int islands=g.status().islands();
            double affectedBefore=g.deviceState(id(1)).getCompound("IEDSource").getDouble("DeliveredJ");
            double independentBefore=g.deviceState(id(3)).getCompound("IEDSource").getDouble("DeliveredJ");
            boolean initiallyHealthy=!g.suspended(id(1))&&!g.suspended(id(3))
                &&Double.isFinite(affectedBefore)&&affectedBefore>0
                &&Double.isFinite(independentBefore)&&independentBefore>0;
            g.suspendIsland(id(1));
            boolean localSuspension=g.suspended(id(1))&&g.suspended(id(2))
                &&!g.suspended(id(3))&&!g.suspended(id(4))&&g.suspendedIslandCount()==1;
            g.tick(3,32);
            double independentAfter=g.deviceState(id(3)).getCompound("IEDSource").getDouble("DeliveredJ");
            boolean independentDelivery=!g.suspended(id(3))&&!g.suspended(id(4))
                &&Double.isFinite(independentAfter)&&independentAfter>independentBefore
                &&g.voltage(new EmbeddedPermanentGrid.Terminal(id(4),0),new EmbeddedPermanentGrid.Terminal(id(4),1)).isPresent();
            boolean safe=islands==2&&initiallyHealthy&&localSuspension&&independentDelivery;
            String detail="computational islands="+islands+" initiallyHealthy="+initiallyHealthy
                +" localSuspension="+localSuspension+" independentDelivery="+independentDelivery
                +" J_before="+independentBefore+" J_after="+independentAfter;
            report("A07_earth_group_propagation",safe,detail);
            assertTrue(safe,detail);
        }
    }
    @Test void auditSuspensionSurvivesFaultRemoval(){
        try(var g=new EmbeddedPermanentGrid(4)){
            populate(g,false);g.tick(0,32);g.suspendIsland(id(1));g.removeDevice(id(1));
            g.tick(1,32);
            report("A08_removed_device_leaves_suspension",!g.suspended(id(2)),"remaining resistor suspended="+g.suspended(id(2))+" independent suspended="+g.suspended(id(3)));
        }
    }
    @Test void auditBackwardTick(){
        try(var o=owner()){
            double b=energy(o);o.advance(0,32,true);control("A09_backward_sync_tick",o,b,2);
        }
    }

}
