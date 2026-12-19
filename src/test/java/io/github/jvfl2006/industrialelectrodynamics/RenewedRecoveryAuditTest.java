package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.nio.file.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.jvfl2006.industrialelectrodynamics.ReliabilityExpandedAuditTest.*;

/** Faults specific to Renewed recovery. Production sources remain unchanged. */
class RenewedRecoveryAuditTest {
    static void observation(String name,boolean safe,String detail){
        String line="IED_RENEWED_CASE|"+name+"|"+(safe?"SAFE":"UNSAFE")+"|"+detail.replace('\n',' ');
        System.out.println(line);
        try{var p=Path.of("build","renewed-recovery.tsv");Files.createDirectories(p.getParent());Files.writeString(p,line+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);}
        catch(java.io.IOException ex){throw new AssertionError(ex);}
    }
    static boolean deviceExists(NativeAuthoritySavedData o,long n){
        return o.checkpoint().getList("Devices",10).stream().map(x->(CompoundTag)x).anyMatch(d->d.getUUID("Id").equals(id(n)));
    }
    static void expireEdit(NativeAuthoritySavedData o)throws Exception{
        var f=NativeAuthoritySavedData.class.getDeclaredField("editSince");f.setAccessible(true);
        // Advance watchdog age only; the worker itself really is held.
        f.setLong(o,System.nanoTime()-TimeUnit.SECONDS.toNanos(10));
    }
    @Test void rejectedEditMustBeAtomic(){
        try(var o=owner()){
            var before=o.checkpoint();var rejected=new AtomicReference<RuntimeException>();
            assertTrue(o.queueEdit(g->{g.removeDevice(id(2));throw new IllegalArgumentException("injected after mutation");},rejected::set));
            o.finishPending(true);
            observation("R01_partial_rejected_edit",rejected.get()!=null&&deviceExists(o,2)&&before.equals(o.checkpoint()),
                "callback_rejected="+(rejected.get()!=null)+" original_device_present="+deviceExists(o,2)+" graph_identical="+before.equals(o.checkpoint()));
        }
    }
    @Test void expiredWorkerCannotPublishLate()throws Exception{
        try(var o=owner()){
            var entered=new CountDownLatch(1);var release=new CountDownLatch(1);var finished=new CountDownLatch(1);
            var callbacks=new AtomicInteger();var rejected=new AtomicInteger();var initial=o.checkpoint();double before=energy(o);
            assertTrue(o.queueEdit(g->{
                entered.countDown();
                try{if(release.await(10,TimeUnit.SECONDS))g.removeDevice(id(2));}
                catch(InterruptedException ex){Thread.currentThread().interrupt();}
                finally{finished.countDown();}
            },e->{callbacks.incrementAndGet();if(e!=null)rejected.incrementAndGet();}));
            try{
                o.finishPending(false);assertTrue(entered.await(3,TimeUnit.SECONDS));
                var oldWorker=(NativeAuthorityTickWorker)field(o,"tickWorker");
                expireEdit(o);o.finishPending(false);
                boolean restored=o.healthy()&&initial.equals(o.checkpoint());
                boolean advanced=advance(o,2)&&energy(o)>before;
                release.countDown();assertTrue(finished.await(3,TimeUnit.SECONDS));
                var executor=(ThreadPoolExecutor)field(oldWorker,"executor");
                boolean terminated=executor.awaitTermination(3,TimeUnit.SECONDS);
                boolean safe=restored&&advanced&&terminated&&callbacks.get()==1&&rejected.get()==1&&deviceExists(o,2);
                observation("R02_late_retired_worker",safe,"restored="+restored+" advanced="+advanced+" retired_executor_terminated="+terminated+" callback_count="+callbacks+" rejection_count="+rejected+" device_present="+deviceExists(o,2));
            }finally{release.countDown();}
        }
    }
    @Test void cancellationCallbackCannotBreakRemainingCallbacks(){
        try(var o=owner()){
            var second=new AtomicInteger();
            assertTrue(o.queueEdit(g->{},e->{throw new LinkageError("injected cancellation callback linkage failure");}));
            assertTrue(o.queueEdit(g->{},e->second.incrementAndGet()));
            boolean escaped=false;try{o.fail("synthetic cancellation");}catch(LinkageError ex){escaped=true;}
            boolean advanced=advance(o,2);
            observation("R03_cancellation_callback_isolation",!escaped&&second.get()==1&&advanced,
                "exception_escaped="+escaped+" later_callbacks="+second+" healthy="+o.healthy());
        }
    }
    @Test void repeatedRecoveriesPreserveAcceptedState(){
        try(var o=owner()){
            boolean safe=true;
            for(int i=0;i<8;i++){
                var before=o.checkpoint();double joules=energy(o);long ticks=o.totalTicks();
                o.fail("synthetic recovery "+i);
                safe &= o.healthy()&&before.equals(o.checkpoint())&&ticks==o.totalTicks();
                safe &= advance(o,i+2)&&energy(o)>joules;
            }
            try(var reloaded=NativeAuthoritySavedData.load(o.save(new CompoundTag()))){
                safe &= reloaded.healthy()&&reloaded.checkpoint().equals(o.checkpoint());
            }
            observation("R04_repeated_recovery_reload",safe,"accepted_ticks="+o.totalTicks()+" healthy="+o.healthy()+" control_J="+energy(o));
        }
    }
    @Test void validationFailureMustNotLoseHealthyInterval(){
        try(var o=owner()){
            double before=energy(o);long ticks=o.totalTicks();var hit=new AtomicBoolean();
            assertTrue(o.submitRuntimeAdvance(2,32,true,f->{hit.set(true);throw new IllegalStateException("injected pre-publication validation");},(f,r)->{}));
            o.finishPending(true);boolean sameInterval=energy(o)>before&&o.totalTicks()==ticks+1;boolean subsequent=advance(o,3)&&energy(o)>before;
            observation("R05_validation_interval_isolation",hit.get()&&sameInterval&&subsequent,"injected="+hit+" control_advanced_in_failed_interval="+sameInterval+" later_recovery="+subsequent);
        }
    }
    @Test void forgeReservationSurvivesRecoveryExactlyOnce(){
        try(var o=new NativeAuthoritySavedData();var g=new EmbeddedPermanentGrid(4)){
            populate(g,false);var n=new CompoundTag();n.putBoolean("enabled",true);n.putBoolean("import",true);
            var s=new CompoundTag();s.put("IEDUrbanFE",n);
            g.putDevice(new EmbeddedPermanentGrid.Device(id(5),new BlockPos(0,64,60).asLong(),UrbanEnergyBridge.TYPE,s));
            o.commit(g.save(),id(501),0);assertTrue(advance(o,1));
            int amount=o.exchangeForgeEnergy(id(5),1000,true,false,1);assertEquals(1000,amount,"real irrevocable FE receipt");
            var before=o.forgeEnergyView(id(5));o.fail("injected after external receipt");var after=o.forgeEnergyView(id(5));
            boolean safe=before!=null&&before.equals(after)&&advance(o,2);
            var persisted=o.save(new CompoundTag());
            try(var loaded=NativeAuthoritySavedData.load(persisted)){
                var finalView=loaded.forgeEnergyView(id(5));safe &= finalView!=null&&Math.abs(finalView.stored()-950)<1e-6&&finalView.used()==1000;
            }
            observation("R06_irrevocable_FE_receipt",safe,"accepted_FE="+amount+" before="+before+" after="+after);
        }
    }
    @Test void malformedRetirementMetadataMustNotBlockGraph(){
        CompoundTag saved;try(var o=owner()){saved=o.save(new CompoundTag());}
        saved.putString("RetiredCables","injected wrong tag type");
        try(var o=NativeAuthoritySavedData.load(saved)){
            double before=energy(o);boolean alive=advance(o,2)&&energy(o)>before;
            observation("R07_invalid_retirement_metadata",alive,"healthy="+o.healthy()+" failure="+o.failure());
        }
    }
    @Test void synchronousOwnerCallHasDeadline()throws Exception{
        var started=new CountDownLatch(1);var release=new CountDownLatch(1);var finished=new CountDownLatch(1);
        var external=Executors.newSingleThreadExecutor();
        try{
            var task=external.submit(()->{
                try(var worker=new NativeAuthorityTickWorker()){
                    worker.stage(()->{started.countDown();try{release.await(5,TimeUnit.SECONDS);}catch(InterruptedException ex){Thread.currentThread().interrupt();}});
                    worker.call(()->null);
                }finally{finished.countDown();}
            });
            assertTrue(started.await(3,TimeUnit.SECONDS));
            boolean returned=finished.await(250,TimeUnit.MILLISECONDS);
            release.countDown();task.get(3,TimeUnit.SECONDS);
            observation("R08_synchronous_worker_deadline",returned,"coordinator_released_within_250ms="+returned+" (held worker released externally after measurement)");
        }finally{release.countDown();external.shutdownNow();}
    }
}
