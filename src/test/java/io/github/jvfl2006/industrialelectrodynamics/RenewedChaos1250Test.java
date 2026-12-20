package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.nio.file.*;
import java.util.stream.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.function.Executable;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.jvfl2006.industrialelectrodynamics.ReliabilityExpandedAuditTest.*;
import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;

/** Deterministic model/boundary bench: each named fault × five distinct electrical configurations
 * × lifecycle/solver conditions. World-level actions are explicitly proxies, not Forge entity tests. */
class RenewedChaos1250Test {
    record Group(String name,String[] faults,int phases){}
    static Group group(String n,int p,String names){return new Group(n,names.split(","),p);}
    static final List<Group> GROUPS=List.of(
      group("numeric",3,"nan-cable,infinite-cable,zero-cable,negative-cable,nan-resistor,hook-nan,hook-infinity,hook-arithmetic,hook-state,hook-linkage"),
      group("topology",3,"remove-branch,remove-machine,replace-with-new-identity,parallel-wire,join-circuits,split-rejoin,duplicate-cable,absent-endpoint,invalid-terminal,atomic-mixed-edit"),
      group("machine",2,"resistor-invalid,source-invalid,capacitor-invalid,reactor-invalid,breaker-invalid,unknown-type,duplicate-position,stale-transformer,stale-supervisor,stale-hvdc,stale-tesla,wrong-family"),
      group("concurrency",2,"reject-before-edit,reject-after-delete,unexpected-edit,ack-exception,ack-linkage,validation-throw,publication-throw,duplicate-removal,stale-environment,mailbox-full,cancel-callback-linkage,blocked-worker"),
      group("persistence",2,"bad-device-kind,missing-state,duplicate-device,duplicate-cable,missing-cable-endpoint,invalid-resistance,invalid-retired-cables,invalid-retired-masters,live-retired-cable,invalid-initial,old-failure,missing-grid"),
      group("residency-proxy",2,"detach-source,detach-load,detach-both,late-source-view,late-load-view,unknown-view,duplicate-view,reconcile-invalid,stale-detach,unload-reload"),
      group("integration-proxy",2,"fe-receipt,fe-simulate,fe-budget,fe-wrong-direction,fe-negative,fe-replay-mismatch,fe-recover,fe-reservation-reload,stale-generator-sample,stale-ambient"),
      group("environment-proxy",2,"lightning-direct,lightning-nearby,lightning-missing-target,lightning-removed-target,lightning-wrong-terminal,weather-stale,ground-stale,probe-invalid,metal-invalid,contact-replaced"),
      group("recovery",2,"rollback-owner,rollback-repeated,rollback-reload,suspended-retry,double-resume,suspension-removed,suspension-join,failed-validation-recover,late-ack-recover,stale-edit-recover"),
      group("dimension-proxy",2,"fault-other-owner,invalid-other-save,remove-other-device,stop-other-worker,other-owner-backward,other-owner-restart,other-owner-suspend,other-owner-reject"),
      group("performance",2,"8-islands,16-islands,32-islands,64-islands,topology-churn,checkpoint-churn"),
      group("migration-synthetic",1,"legacy-failure,legacy-initial-bad,legacy-device-kind,legacy-retired-live,legacy-retired-malformed,legacy-suspended,legacy-diagnostic-only,legacy-owner-legacy,legacy-owner-invalid,legacy-schema-invalid")
    );
    static final String[] PROFILES={"dc240","dc24","dc690","ac120","shared-earth"};
    static final Path OUT=Path.of("build","chaos1250.tsv");
    static synchronized void report(String name,String status,String detail,long elapsed){
        String line="IED_CHAOS|"+name+"|"+status+"|"+elapsed+"|"+detail.replace('\n',' ').replace('|','/');
        System.out.println(line);
        try{Files.createDirectories(OUT.getParent());Files.writeString(OUT,line+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);}
        catch(java.io.IOException e){throw new AssertionError(e);}
    }
    @TestFactory Stream<DynamicTest> deterministic(){
       String selected=System.getenv("IED_CHAOS_GROUP");
       assertEquals(1250,GROUPS.stream().mapToInt(g->g.faults.length*g.phases*PROFILES.length).sum());
       var cases=new ArrayList<DynamicTest>();
       for(var group:GROUPS)if(selected==null||selected.equals(group.name))
        for(String fault:group.faults)for(int profile=0;profile<5;profile++)for(int phase=0;phase<group.phases;phase++){
          final int p=profile,q=phase;String name=group.name+"/"+fault+"/"+PROFILES[p]+"/"+q;
          cases.add(DynamicTest.dynamicTest(name,()->{
            long began=System.nanoTime();String stage="SETUP";
            try{
              // Start a separately verified live control circuit before any injection.
              try(var setup=grid(p,2)){setup.tick(0,32);assertTrue(controlJ(setup)>0,"control was not energized");}
              stage="FAULT";
              switch(group.name){
                case "numeric","topology","machine","environment-proxy" -> direct(group.name,fault,p,q);
                case "concurrency","recovery" -> ownerFault(group.name,fault,p,q);
                case "persistence","migration-synthetic" -> persistence(fault,p,q);
                case "residency-proxy" -> residency(fault,p,q);
                case "integration-proxy" -> integration(fault,p,q);
                case "dimension-proxy" -> dimensions(fault,p,q);
                case "performance" -> performance(fault,p,q);
                default -> throw new AssertionError(group.name);
              }
              report(name,"PASS","fault-specific invariants satisfied",System.nanoTime()-began);
            }catch(Throwable ex){
              if(ex instanceof VirtualMachineError fatal)throw fatal;
              report(name,stage.equals("SETUP")?"SETUP_ERROR":"FAIL",ex.toString(),System.nanoTime()-began);
              throw ex;
            }
          }));
       }
       assertFalse(cases.isEmpty(),"unknown matrix group "+selected);return cases.stream();
    }
    static EmbeddedPermanentGrid.Terminal term(long n,int i){return new EmbeddedPermanentGrid.Terminal(id(n),i);}
    static EmbeddedPermanentGrid grid(int p,int workers){
       var g=new EmbeddedPermanentGrid(workers);populate(g,false);
       if(p==1||p==2||p==3){
         double dc=p==1?24:p==2?690:0,rms=p==3?120:0;
         g.configureSource(id(1),new SourceSettings(true,dc,rms,p==3?60:0,0,.25,1000));
       }
       if(p==4){g.configureSourceEarth(id(1),true,.8);g.configureSourceEarth(id(3),true,.8);}
       return g;
    }
    static double controlJ(EmbeddedPermanentGrid g){return g.deviceState(id(3)).getCompound("IEDSource").getDouble("DeliveredJ");}
    static void healthy(EmbeddedPermanentGrid g,double before){
       assertFalse(g.status().faulted(),"global grid fault");
       assertFalse(g.suspended(id(3)),"healthy control suspended");
       assertTrue(Double.isFinite(controlJ(g))&&controlJ(g)>before,"healthy circuit did not advance");
       assertTrue(g.deviceSpec(id(4)).isPresent(),"healthy load removed");
    }
    static void rejected(EmbeddedPermanentGrid g,Executable action){
       var before=g.save();
       assertThrows(RuntimeException.class,action,"invalid operation was accepted");
       assertEquals(before,g.save(),"rejected edit changed durable checkpoint");
    }
    static NativeAuthoritySavedData owner(int p){
       var o=new NativeAuthoritySavedData();try(var g=grid(p,2)){o.commit(g.save(),id(500),0);}
       assertTrue(advance(o,1));assertTrue(energy(o)>0);return o;
    }
    static void controls(NativeAuthoritySavedData o,double before,long tick){
       assertTrue(o.healthy(),o.failure());assertTrue(advance(o,tick),"control tick rejected");
       assertTrue(energy(o)>before,"healthy control did not advance");assertFalse(o.grid().suspended(id(3)));
    }
    static void faultHook(EmbeddedPermanentGrid g,String fault,AtomicBoolean fired){
       var net=(ElectricalNetwork)field(island(g),"network");int stamp=net.getStamp();
       net.innerHooks.add(new ISolverHook(){
         public Collection<IElectricNode> coupledNodes(){return List.of();}
         public void addResidual(IResidualAdder r){
           if(net.getStamp()<stamp+2)return;fired.set(true);
           switch(fault){
             case "hook-nan" -> r.add(0,Double.NaN);
             case "hook-infinity" -> r.add(0,Double.POSITIVE_INFINITY);
             case "hook-arithmetic" -> throw new ArithmeticException("injected residual");
             case "hook-state" -> throw new IllegalStateException("injected solver state");
             case "hook-linkage" -> throw new LinkageError("injected solver linkage");
             default -> throw new AssertionError(fault);
           }
         }
       });
    }
    static void direct(String family,String fault,int p,int phase)throws Exception{
       // Three numerical execution modes; two other lifecycle modes (live or restored).
       int workers=family.equals("numeric")?new int[]{0,2,4}[phase]:2;
       try(var base=grid(p,workers)){
         base.tick(0,32);
         if(!family.equals("numeric")&&phase==1){
           try(var restored=EmbeddedPermanentGrid.restore(base.save())){restored.tick(1,32);directOn(restored,family,fault,2,32);}
         }else if(family.equals("topology")&&phase==2){
           base.tick(1,128);directOn(base,family,fault,2,128);
         }else directOn(base,family,fault,1,32);
       }
    }
    static void directOn(EmbeddedPermanentGrid g,String family,String f,long tick,int steps)throws Exception{
       double before=controlJ(g);var fired=new AtomicBoolean();
       if(family.equals("numeric")){
         if(f.startsWith("hook-"))faultHook(g,f,fired);
         else switch(f){
           case "nan-cable" -> rejected(g,()->g.resistance(id(11),Double.NaN));
           case "infinite-cable" -> rejected(g,()->g.resistance(id(11),Double.POSITIVE_INFINITY));
           case "zero-cable" -> rejected(g,()->g.resistance(id(11),0));
           case "negative-cable" -> rejected(g,()->g.resistance(id(11),-1));
           case "nan-resistor" -> rejected(g,()->g.configureResistor(id(2),Double.NaN));
           default -> throw new AssertionError(f);
         }
       }else if(family.equals("topology")){
         switch(f){
           case "remove-branch" -> {g.disconnect(id(11));assertTrue(g.cableSpec(id(11)).isEmpty());}
           case "remove-machine" -> {g.removeDevice(id(2));assertTrue(g.deviceSpec(id(2)).isEmpty());}
           case "replace-with-new-identity" -> {g.removeDevice(id(2));g.putDevice(resistor(6,10));assertEquals(Optional.of(id(6)),g.deviceAt(new BlockPos(0,64,10).asLong()));}
           case "parallel-wire" -> {g.connect(cable(21,1,0,2,0,.75));assertTrue(g.cableSpec(id(21)).isPresent());}
           case "join-circuits" -> {g.connect(cable(21,2,0,4,0,20));assertTrue(g.cableSpec(id(21)).isPresent());}
           case "split-rejoin" -> {var c=g.cableSpec(id(11)).orElseThrow();g.disconnect(c.id());g.connect(c);assertEquals(c,g.cableSpec(c.id()).orElseThrow());}
           case "duplicate-cable" -> rejected(g,()->g.connect(cable(11,1,0,2,1,1)));
           case "absent-endpoint" -> rejected(g,()->g.connect(cable(21,1,0,999,0,1)));
           case "invalid-terminal" -> rejected(g,()->g.connect(cable(21,1,8,2,0,1)));
           case "atomic-mixed-edit" -> rejected(g,()->g.editTopology(List.of(id(2)),List.of(),List.of(),List.of(cable(22,1,1,999,0,1))));
           default -> throw new AssertionError(f);
         }
       }else if(family.equals("machine")){
         switch(f){
           case "resistor-invalid" -> rejected(g,()->g.configureResistor(id(2),-1));
           case "source-invalid" -> rejected(g,()->g.configureSource(id(1),new SourceSettings(true,Double.NaN,0,0,0,.25,1000)));
           case "capacitor-invalid","reactor-invalid" -> {
             var n=new CompoundTag();n.putDouble("value",.1);n.putDouble("resistance",.05);n.putDouble("reactiveVoltage",3);n.putDouble("reactiveCurrent",1);
             var state=new CompoundTag();state.put("IEDDevice",n);
             g.putDevice(new EmbeddedPermanentGrid.Device(id(6),new BlockPos(0,64,75).asLong(),f.startsWith("cap")?"CAPACITOR":"REACTOR",state));
             rejected(g,()->g.configureReactive(id(6),Double.NaN,.1));
           }
           case "breaker-invalid" -> {
             var n=new CompoundTag();for(String k:List.of("heat","stress","fuseHeat","loss","insulationWear"))n.putDouble(k,0);n.putDouble("limit",800);
             var s=new CompoundTag();s.put("IEDGrid",n);
             g.putDevice(new EmbeddedPermanentGrid.Device(id(6),new BlockPos(0,64,75).asLong(),"grid:BREAKER",s));
             rejected(g,()->g.commandSwitch(id(6),true,false,Double.NaN));
           }
           case "unknown-type" -> rejected(g,()->g.putDevice(new EmbeddedPermanentGrid.Device(id(6),new BlockPos(0,64,75).asLong(),"UNKNOWN_CHAOS_TEST",new CompoundTag())));
           case "duplicate-position" -> rejected(g,()->g.putDevice(resistor(6,10)));
           case "stale-transformer" -> rejected(g,()->g.updateTransformerStructure(id(999),null));
           case "stale-supervisor" -> rejected(g,()->g.updateSupervisorStructure(id(999),null));
           case "stale-hvdc" -> rejected(g,()->g.updateHvdcStructure(id(999),null));
           case "stale-tesla" -> rejected(g,()->g.updateTeslaStructure(id(999),null,null));
           case "wrong-family" -> rejected(g,()->g.configureReactive(id(1),.1,.1));
           default -> throw new AssertionError(f);
         }
       }else{
         switch(f){
           case "lightning-direct" -> assertTrue(g.lightning(term(1,0),term(1,1),true));
           case "lightning-nearby" -> assertTrue(g.lightning(term(1,0),term(1,1),false));
           case "lightning-missing-target" -> g.stageLightning(term(999,0),term(1,1),true);
           case "lightning-removed-target" -> {g.removeDevice(id(2));g.stageLightning(term(2,0),term(1,1),true);}
           case "lightning-wrong-terminal" -> g.stageLightning(term(1,99),term(1,1),true);
           case "weather-stale" -> g.stageEnvironment(()->g.updateSwitchWeather(id(999),true));
           case "ground-stale" -> g.stageEnvironment(()->g.updateGround(id(999),new GroundElectrodeState(.8,true)));
           case "probe-invalid" -> rejected(g,()->g.setWorldInstrument(id(77),List.of(term(1,0),term(999,0))));
           case "metal-invalid" -> rejected(g,()->g.setWorldConnections(List.of(new NativeEarthTopology.Contact(term(1,0),term(999,0))),Map.of()));
           case "contact-replaced" -> {g.setWorldConnections(List.of(),Map.of(id(77),List.of(term(1,0),term(2,0))));g.setWorldConnections(List.of(),Map.of(id(78),List.of(term(1,0),term(2,0))));assertEquals(0,g.status().cables()-4);}
           default -> throw new AssertionError(f);
         }
       }
       g.tick(tick,steps);
       if(f.startsWith("hook-"))assertTrue(fired.get(),"hook did not execute");
       healthy(g,before);
       if(f.startsWith("hook-")){g.tick(tick+1,steps);assertFalse(g.suspended(id(1)),"local island failed to recover");}
    }
    static void ownerFault(String family,String f,int p,int phase)throws Exception{
       try(var o=owner(p)){
         if(phase==1)assertTrue(advance(o,2));long tick=phase+2;double before=energy(o);
         if(family.equals("concurrency")){
           var callback=new AtomicInteger();var error=new AtomicReference<RuntimeException>();
           switch(f){
             case "reject-before-edit" -> {var old=o.checkpoint();assertTrue(o.queueEdit(g->{throw new IllegalArgumentException("before mutation");},error::set));o.finishPending(true);assertNotNull(error.get());assertEquals(old,o.checkpoint());}
             case "reject-after-delete" -> {var old=o.checkpoint();assertTrue(o.queueEdit(g->{g.removeDevice(id(2));throw new IllegalArgumentException("after mutation");},error::set));o.finishPending(true);assertNotNull(error.get());assertEquals(old,o.checkpoint());}
             case "unexpected-edit" -> {assertTrue(o.queueEdit(g->{throw new IllegalStateException("detached failure");},error::set));o.finishPending(true);assertNotNull(error.get());}
             case "ack-exception" -> {assertTrue(o.queueEdit(g->{},e->{callback.incrementAndGet();throw new IllegalStateException("ack");}));o.finishPending(true);assertEquals(1,callback.get());}
             case "ack-linkage" -> {assertTrue(o.queueEdit(g->{},e->{callback.incrementAndGet();throw new LinkageError("ack");}));o.finishPending(true);assertEquals(1,callback.get());}
             case "validation-throw" -> {assertTrue(o.submitRuntimeAdvance(tick,32,true,fm->{callback.incrementAndGet();throw new IllegalStateException("validation");},(a,b)->{}));o.finishPending(true);assertEquals(1,callback.get());assertTrue(energy(o)>before,"healthy interval lost");tick++;}
             case "publication-throw" -> {assertTrue(o.submitRuntimeAdvance(tick,32,true,fm->Map.of(),(a,b)->{callback.incrementAndGet();throw new IllegalStateException("publication");}));o.finishPending(true);assertEquals(1,callback.get());tick++;}
             case "duplicate-removal" -> {assertTrue(o.queueEdit(g->g.removeDevice(id(2)),e->callback.incrementAndGet()));assertTrue(o.queueEdit(g->g.removeDevice(id(2)),e->callback.incrementAndGet()));o.finishPending(true);assertEquals(2,callback.get());}
             case "stale-environment" -> {var g=o.grid();g.stageEnvironment(()->g.updateGround(id(999),new GroundElectrodeState(.8,true)));}
             case "mailbox-full" -> {int n=0;for(int i=0;i<257;i++)if(o.queueEdit(g->{},e->callback.incrementAndGet()))n++;assertEquals(256,n);o.finishPending(true);assertEquals(256,callback.get());}
             case "cancel-callback-linkage" -> {assertTrue(o.queueEdit(g->{},e->{throw new LinkageError("cancelled");}));assertTrue(o.queueEdit(g->{},e->callback.incrementAndGet()));o.fail("cancel both");assertEquals(1,callback.get());}
             case "blocked-worker" -> {
               var entered=new CountDownLatch(1);var release=new CountDownLatch(1);
               assertTrue(o.queueEdit(g->{entered.countDown();try{release.await(5,TimeUnit.SECONDS);}catch(InterruptedException e){Thread.currentThread().interrupt();}},e->{}));
               try{o.finishPending(false);assertTrue(entered.await(2,TimeUnit.SECONDS));assertTrue(o.submitRuntimeAdvance(tick,32,true,fm->Map.of(),(a,b)->{}),"held edit blocked independent interval");}
               finally{release.countDown();o.finishPending(true);}
               assertTrue(energy(o)>before,"held worker lost independent interval");
               assertFalse(advance(o,tick),"duplicate tick accepted");tick++;
             }
             default -> throw new AssertionError(f);
           }
         }else switch(f){
           case "rollback-owner" -> {var old=o.checkpoint();o.fail("forced recovery");assertEquals(old,o.checkpoint());}
           case "rollback-repeated" -> {for(int i=0;i<5;i++){var old=o.checkpoint();o.fail("repeated "+i);assertEquals(old,o.checkpoint());}}
           case "rollback-reload" -> {o.fail("restart recovery");try(var next=NativeAuthoritySavedData.load(o.save(new CompoundTag()))){assertTrue(next.healthy(),next.failure());assertEquals(o.checkpoint(),next.checkpoint());}}
           case "suspended-retry" -> {assertTrue(o.queueEdit(g->g.suspendIsland(id(1)),e->{}));o.finishPending(true);}
           case "double-resume" -> {assertTrue(o.queueEdit(g->g.resumeSuspended(),e->{}));assertTrue(o.queueEdit(g->g.resumeSuspended(),e->{}));o.finishPending(true);}
           case "suspension-removed" -> {assertTrue(o.queueEdit(g->{g.suspendIsland(id(1));g.removeDevice(id(2));},e->{}));o.finishPending(true);}
           case "suspension-join" -> {assertTrue(o.queueEdit(g->{g.suspendIsland(id(1));g.connect(cable(21,2,0,4,0,20));},e->{}));o.finishPending(true);}
           case "failed-validation-recover" -> {assertTrue(o.submitRuntimeAdvance(tick,32,true,fm->{throw new IllegalStateException("validation");},(a,b)->{}));o.finishPending(true);tick++;}
           case "late-ack-recover" -> {assertTrue(o.queueEdit(g->{},e->{throw new IllegalStateException("ack");}));o.finishPending(true);o.fail("second fault");}
           case "stale-edit-recover" -> {assertTrue(o.queueEdit(g->g.removeDevice(id(999)),e->{}));o.finishPending(true);o.fail("second fault");}
           default -> throw new AssertionError(f);
         }
         controls(o,before,tick);
       }
    }
    static CompoundTag device(CompoundTag grid,long n){return grid.getList("Devices",10).stream().map(e->(CompoundTag)e).filter(d->d.getUUID("Id").equals(id(n))).findFirst().orElseThrow();}
    static void persistence(String f,int p,int phase){
       CompoundTag saved;double before;
       try(var o=owner(p)){if(phase==1)assertTrue(advance(o,2));before=energy(o);saved=o.save(new CompoundTag());}
       var graph=saved.getCompound("Grid");var devices=graph.getList("Devices",10);var cables=graph.getList("Cables",10);
       switch(f){
         case "bad-device-kind","legacy-device-kind" -> device(graph,2).putString("Type","UNKNOWN_SAVE_DEVICE");
         case "missing-state" -> device(graph,2).remove("State");
         case "duplicate-device" -> devices.add(device(graph,2).copy());
         case "duplicate-cable" -> cables.add(cables.getCompound(0).copy());
         case "missing-cable-endpoint" -> cables.getCompound(0).putUUID("A",id(999));
         case "invalid-resistance" -> cables.getCompound(0).putDouble("R",Double.NaN);
         case "invalid-retired-cables","legacy-retired-malformed" -> saved.putString("RetiredCables","bad");
         case "invalid-retired-masters" -> saved.putString("RetiredMasters","bad");
         case "live-retired-cable","legacy-retired-live" -> {var l=new ListTag();l.add(NbtUtils.createUUID(id(11)));saved.put("RetiredCables",l);}
         case "invalid-initial","legacy-initial-bad" -> saved.getCompound("Initial").putInt("Schema",999);
         case "old-failure","legacy-failure" -> saved.putString("Failure","historical solver failure");
         case "missing-grid" -> saved.remove("Grid");
         case "legacy-suspended" -> {var l=new ListTag();l.add(NbtUtils.createUUID(id(1)));graph.put("NumericallySuspended",l);}
         case "legacy-diagnostic-only" -> graph.putString("NumericalDiagnostics","obsolete");
         case "legacy-owner-legacy" -> saved.putString("Owner","LEGACY");
         case "legacy-owner-invalid" -> saved.putString("Owner","UNKNOWN");
         case "legacy-schema-invalid" -> saved.putInt("Schema",999);
         default -> throw new AssertionError(f);
       }
       boolean fullEnvelopeInvalid=Set.of("missing-grid","legacy-owner-invalid","legacy-schema-invalid").contains(f);
       try(var next=NativeAuthoritySavedData.load(saved)){
         if(fullEnvelopeInvalid){assertFalse(next.healthy(),"unreadable envelope falsely accepted");assertEquals(saved,next.save(new CompoundTag()),"raw save evidence lost");return;}
         if(f.equals("legacy-owner-legacy")){assertFalse(next.owns(),"legacy should not claim native ownership");return;}
         controls(next,before,phase+2);
       }
    }
    static void residency(String f,int p,int phase){
       CompoundTag save;try(var original=grid(p,2)){original.tick(0,32);save=original.save();}
       try(var data=EmbeddedGridSavedData.load(save);var owner=new NativeDeviceViewOwner<Object>(data)){
         assertFalse(data.quarantined());var g=data.grid();long pos1=g.deviceSpec(id(1)).orElseThrow().position(),pos2=g.deviceSpec(id(2)).orElseThrow().position();
         Object a=new Object(),b=new Object(),replacement=new Object();
         var v1=new NativeDeviceViewOwner.View<>(id(1),a);var v2=new NativeDeviceViewOwner.View<>(id(2),b);
         owner.reconcile(Map.of(pos1,v1,pos2,v2));g.tick(1,32);double before=controlJ(g);var old=g.save();
         switch(f){
           case "detach-source" -> assertTrue(owner.detach(pos1,id(1),a));
           case "detach-load" -> assertTrue(owner.detach(pos2,id(2),b));
           case "detach-both" -> owner.reconcile(Map.of());
           case "late-source-view" -> {owner.reconcile(Map.of(pos2,v2));owner.attach(pos1,new NativeDeviceViewOwner.View<>(id(1),replacement));}
           case "late-load-view" -> {owner.reconcile(Map.of(pos1,v1));owner.attach(pos2,new NativeDeviceViewOwner.View<>(id(2),replacement));}
           case "unknown-view" -> assertThrows(RuntimeException.class,()->owner.attach(1234L,new NativeDeviceViewOwner.View<>(id(999),replacement)));
           case "duplicate-view" -> assertThrows(RuntimeException.class,()->owner.attach(pos1,new NativeDeviceViewOwner.View<>(id(1),replacement)));
           case "reconcile-invalid" -> assertThrows(RuntimeException.class,()->owner.reconcile(Map.of(pos1,new NativeDeviceViewOwner.View<>(id(999),replacement))));
           case "stale-detach" -> assertFalse(owner.detach(pos1,id(1),replacement));
           case "unload-reload" -> {owner.reconcile(Map.of());owner.reconcile(Map.of(pos1,v1,pos2,v2));}
           default -> throw new AssertionError(f);
         }
         assertEquals(old,g.save(),"view operation mutated electrical state");
         if(phase==1){try(var restored=EmbeddedPermanentGrid.restore(g.save())){restored.tick(2,32);healthy(restored,before);}}
         else{g.tick(2,32);healthy(g,before);}
       }
    }
    static NativeAuthoritySavedData bridgeOwner(int p){
       var o=new NativeAuthoritySavedData();try(var g=grid(p,2)){
         var n=new CompoundTag();n.putBoolean("enabled",true);n.putBoolean("import",true);
         var s=new CompoundTag();s.put("IEDUrbanFE",n);g.putDevice(new EmbeddedPermanentGrid.Device(id(5),new BlockPos(0,64,60).asLong(),UrbanEnergyBridge.TYPE,s));
         o.commit(g.save(),id(500),0);
       }assertTrue(advance(o,1));return o;
    }
    static void integration(String f,int p,int phase){
       try(var o=bridgeOwner(p)){
         if(phase==1)assertTrue(advance(o,2));long t=phase+2;double before=energy(o);
         switch(f){
           case "fe-receipt" -> {assertEquals(1000,o.exchangeForgeEnergy(id(5),1000,true,false,t));assertEquals(950,o.forgeEnergyView(id(5)).stored(),1e-6);}
           case "fe-simulate" -> {var old=o.forgeEnergyView(id(5));assertEquals(1000,o.exchangeForgeEnergy(id(5),1000,true,true,t));assertEquals(old,o.forgeEnergyView(id(5)));}
           case "fe-budget" -> {assertEquals(10000,o.exchangeForgeEnergy(id(5),20000,true,false,t));assertEquals(0,o.exchangeForgeEnergy(id(5),1,true,false,t));}
           case "fe-wrong-direction" -> assertEquals(0,o.exchangeForgeEnergy(id(5),1000,false,false,t));
           case "fe-negative" -> assertEquals(0,o.exchangeForgeEnergy(id(5),-1,true,false,t));
           case "fe-replay-mismatch" -> {var invalid=new EmbeddedPermanentGrid.EnergyView(true,true,false,999,0,0);assertTrue(o.queueEdit(g->g.stageLateForgeEnergy(id(5),1,invalid,invalid,invalid),e->{}));o.finishPending(true);}
           case "fe-recover" -> {assertEquals(1000,o.exchangeForgeEnergy(id(5),1000,true,false,t));var old=o.forgeEnergyView(id(5));o.fail("receipt before failure");assertEquals(old,o.forgeEnergyView(id(5)));}
           case "fe-reservation-reload" -> {assertEquals(1000,o.exchangeForgeEnergy(id(5),1000,true,false,t));try(var next=NativeAuthoritySavedData.load(o.save(new CompoundTag()))){assertEquals(o.forgeEnergyView(id(5)),next.forgeEnergyView(id(5)));}}
           case "stale-generator-sample" -> {assertTrue(o.queueEdit(g->g.generatorDrive(id(999),3600,1,.5,.1),e->{}));o.finishPending(true);}
           case "stale-ambient" -> {var g=o.grid();g.stageEnvironment(()->g.sampleCellAmbient(id(999),25));}
           default -> throw new AssertionError(f);
         }
         controls(o,before,t);
       }
    }
    static void dimensions(String f,int p,int phase){
       try(var a=owner(p);var b=owner((p+1)%5)){
         if(phase==1){assertTrue(advance(a,2));assertTrue(advance(b,2));}long tick=phase+2;double before=energy(b);
         switch(f){
           case "fault-other-owner" -> a.fail("other dimension failed");
           case "invalid-other-save" -> {var s=a.save(new CompoundTag());device(s.getCompound("Grid"),2).putString("Type","UNKNOWN");try(var next=NativeAuthoritySavedData.load(s)){
               assertTrue(next.healthy(),next.failure());assertTrue(next.recoveryBlocked(id(2)));
               assertTrue(next.grid().deviceSpec(id(2)).isEmpty());assertTrue(next.retiredCable(id(11)));
               assertTrue(next.retiredCable(id(12)));controls(next,energy(next),tick);
             }}
           case "remove-other-device" -> {assertTrue(a.queueEdit(g->g.removeDevice(id(2)),e->{}));a.finishPending(true);}
           case "stop-other-worker" -> a.fail("worker replacement");
           case "other-owner-backward" -> a.advance(0,32,true);
           case "other-owner-restart" -> {try(var next=NativeAuthoritySavedData.load(a.save(new CompoundTag()))){assertTrue(next.healthy());}}
           case "other-owner-suspend" -> {assertTrue(a.queueEdit(g->g.suspendIsland(id(1)),e->{}));a.finishPending(true);}
           case "other-owner-reject" -> {assertTrue(a.queueEdit(g->{throw new IllegalStateException("other dimension");},e->{}));a.finishPending(true);}
           default -> throw new AssertionError(f);
         }
         controls(b,before,tick);
       }
    }
    static void performance(String f,int p,int phase){
       int count=switch(f){case "8-islands"->8;case "16-islands"->16;case "32-islands"->32;case "64-islands"->64;default->8;};
       try(var g=grid(p,phase==0?0:4)){
         var ds=new ArrayList<EmbeddedPermanentGrid.Device>();var cs=new ArrayList<EmbeddedPermanentGrid.Cable>();
         for(int i=0;i<count;i++){long n=1000+i*4;ds.add(source(n,200+i*20));ds.add(resistor(n+1,210+i*20));cs.add(cable(n+2,n,0,n+1,0,.25));cs.add(cable(n+3,n,1,n+1,1,.25));}
         g.editTopology(List.of(),List.of(),ds,cs);g.tick(0,16);double before=controlJ(g);
         for(int t=1;t<=8;t++){
           if(f.equals("topology-churn")){g.disconnect(id(11));g.connect(cable(11,1,0,2,0,.25));}
           if(f.equals("checkpoint-churn")){try(var reload=EmbeddedPermanentGrid.restore(g.save())){assertEquals(g.status().devices(),reload.status().devices());}}
           g.tick(t,16);
         }
         healthy(g,before);assertEquals(4+2*count,g.status().devices());
       }
    }
}
