package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Native-only authority for each dimension's electrical solve slot.
 * Test fixtures are fenced separately from ordinary gameplay. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class NativeAuthorityRuntime {
    private static final Map<ServerLevel,NativeAuthoritySavedData> committed=new IdentityHashMap<>();
    private static final Map<ServerLevel,Set<UUID>> published=new IdentityHashMap<>();
    private static final Map<ServerLevel,Set<UUID>> pendingCableAttachments=new IdentityHashMap<>();
    private static final Map<ServerLevel,Set<net.minecraft.core.BlockPos>> pendingPlacements=new IdentityHashMap<>();
    private record PlacementRetry(UUID device,int attempts,long afterTick){}
    private static final Map<ServerLevel,Map<net.minecraft.core.BlockPos,PlacementRetry>> placementRetries=new IdentityHashMap<>();
    private static final Map<ServerLevel,NativeSupervisorValidation> supervisorValidation=new IdentityHashMap<>();
    private static volatile AuthorityCompatibility compatibility=AuthorityCompatibility.NONE;
    static void installCompatibility(AuthorityCompatibility adapter){
        Objects.requireNonNull(adapter);
        if(compatibility!=AuthorityCompatibility.NONE)throw new IllegalStateException("authority compatibility already installed");
        compatibility=adapter;
    }
    private NativeAuthorityRuntime(){}
    private static void check(ServerLevel level){if(!level.getServer().isSameThread())throw new IllegalStateException("server thread required");}
    static boolean eligible(String kind){
        if(kind.equals("source")||kind.startsWith("urban_transformer:")||kind.equals(UrbanDistributionBoard.TYPE)||kind.equals(UrbanEnergyBridge.TYPE)||EmbeddedGeneratorDevices.supports(kind))return true;
        try{var k=LabKind.valueOf(kind);return k.resistive()||k.passive()||k.meter();}
        catch(IllegalArgumentException ex){return false;}
    }
    static void noPlayers(ServerLevel level){
        if(!level.players().isEmpty())throw new IllegalStateException("maintenance trial requires a dimension without players");
    }
    static void legacyTopologyChanged(ServerLevel level){compatibility.topologyChanged(level);}
    static String legacyTopologyStatus(ServerLevel level){return compatibility.topologyStatus(level);}
    static void observeLegacyTopology(ServerLevel level){compatibility.observeTopology(level);}
    static void supervisorFootprintChanged(Level level,net.minecraft.core.BlockPos pos){
        if(level instanceof ServerLevel server&&server.getServer().isSameThread()){
            var validation=supervisorValidation.get(server);
            if(validation!=null)validation.changed(pos);
        }
    }
    static String request(ServerLevel level,int ticks,int substeps){return compatibility.request(level,ticks,substeps);}
    static String status(ServerLevel level){
        check(level);var durable=committed.get(level);
        if(durable!=null&&durable.owns())return "IED durable authority | "+(durable.healthy()?"NATIVE":"QUARANTINED")+" | total ticks="+durable.totalTicks()+" | generation="+durable.generation()+" | "+(durable.healthy()?"suspended islands="+durable.grid().suspendedIslandCount()+" | async="+durable.asyncTiming():durable.failure());
        return compatibility.status(level);
    }
    static String recoverNonConvergence(ServerLevel level){
        check(level);var durable=committed.get(level);
        if(durable==null)throw new IllegalStateException("No committed native authority");
        if(durable.healthy()){durable.queueEdit(g->g.resumeSuspended());return "IED explicit resume queued; next accepted tick validates the network.";}
        int disabled=durable.recoverNonConvergence();
        try{verifyCommitted(level,durable);}
        catch(RuntimeException|LinkageError ex){durable.fail("world validation: "+ex.getMessage());throw ex;}
        if(!durable.healthy())throw new IllegalStateException(durable.failure());
        return "IED checkpoint restored; "+disabled+" programmable sources / AC collectors disabled. Next tick validates the network.";
    }
    static String cancel(ServerLevel level){return durableOwns(level)?status(level):compatibility.cancel(level);}
    public static boolean suppressed(Level level){
        if(!(level instanceof ServerLevel l)||!l.getServer().isSameThread())return false;
        return durableOwns(l)||compatibility.suppressed(l);
    }
    static EmbeddedPermanentGrid active(ServerLevel level){
        var durable=committed.get(level);
        return durable!=null&&durable.owns()?durable.grid():compatibility.active(level);
    }
    static NativeAuthoritySavedData openCommitted(ServerLevel level){check(level);return committed.computeIfAbsent(level,NativeAuthoritySavedData::open);}
    static NativeAuthoritySavedData commitSmoke(ServerLevel level){return compatibility.commitSmoke(level);}
    // Legacy hooks only fence the old solver. The native authority submits
    // at dimension END and, when behind, once more at START.
    static boolean fenceLegacy(ServerLevel level){
        check(level);var data=committed.get(level);
        if(data==null||!data.owns())return false;
        return true;
    }
    // Disk-loaded entities may be present in resident chunks without receiving
    // their own entity ticks. Queue only UUIDs; wait until the authoritative
    // server lookup can see the entity. No chunk loads or provisional edges.
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void nativeCableLoaded(net.minecraftforge.event.entity.EntityJoinLevelEvent event){
        if(event.loadedFromDisk()&&event.getLevel() instanceof ServerLevel level&&event.getEntity() instanceof NativeHangingCableEntity cable){
            check(level);
            pendingCableAttachments.computeIfAbsent(level,k->new LinkedHashSet<>()).add(cable.getUUID());
        }
    }
    private static void drainCableAttachments(ServerLevel level,NativeAuthoritySavedData data){
        var pending=pendingCableAttachments.get(level);
        if(pending==null||pending.isEmpty()||!data.healthy())return;
        // A discard can synchronously fire a leave event. Iterate a snapshot,
        // not the live set, and remove the request before binding.
        for(var id:List.copyOf(pending)){
            var entity=level.getEntity(id);if(entity==null)continue;
            pending.remove(id);
            if(entity instanceof NativeHangingCableEntity cable&&cable.awaitingAttachment())bindNativeCable(level,cable);
            if(!data.healthy())return;
        }
    }
    @SubscribeEvent public static void nativeCableLeft(net.minecraftforge.event.entity.EntityLeaveLevelEvent event){
        if(event.getLevel() instanceof ServerLevel level&&event.getEntity() instanceof NativeHangingCableEntity cable){
            check(level);var pending=pendingCableAttachments.get(level);if(pending!=null)pending.remove(cable.getUUID());cable.leftLevel();
        }
    }
    static void bindNativeCable(ServerLevel level,NativeHangingCableEntity entity){
        var data=committed.get(level);if(data==null||!data.healthy())return;
        if(data.retiredCable(entity.getUUID())){entity.discard();return;}
        if(entity.restoredPendingProjection()){
            // A saved provisional projection may precede its graph receipt.
            // It is never allowed to recreate an unaccepted numerical edge.
            if(data.grid().cableSpec(entity.getUUID()).isEmpty()){entity.discard();return;}
            entity.acceptProjection();
        }
        try{entity.attach(data.cableOwner());}catch(RuntimeException ex){com.mojang.logging.LogUtils.getLogger().warn("IED local cable view rejected "+entity.getUUID(),ex);}
    }
    /** Server-thread installation boundary for a committed native graph. The caller
     * must validate player permission, inventory and terminal geometry before use.
     * No legacy cable factory or legacy network mutation is involved. */
    static boolean installNativeCable(ServerLevel level,NativeCableViewState state){return installNativeCable(level,state,null);}
    static boolean installNativeOpenCable(ServerLevel level,NativeCableViewState state,EmbeddedPermanentGrid.Device open){
        return installNativeCable(level,state,java.util.Objects.requireNonNull(open));
    }
    private static boolean installNativeCable(ServerLevel level,NativeCableViewState state,EmbeddedPermanentGrid.Device open){
        check(level);var data=committed.get(level);
        if(data==null||!data.healthy())return false;
        var owner=data.cableOwner();
        if(data.retiredCable(state.id())||level.getEntity(state.id())!=null)return false;
        var entity=NativeHangingCableEntity.create(level,state);
        boolean installed=false;
        try{
            java.util.function.BooleanSupplier publish=()->{
                if(!level.tryAddFreshEntityWithPassengers(entity))return false;
                entity.attach(owner);return entity.attached();
            };
            installed=open==null?owner.install(state,publish):owner.installOpen(state,open,publish);
            if(installed&&data.healthy())publishNativeGeometry(level,data);
            return installed&&data.healthy();
        }finally{
            if(!installed&&!entity.isRemoved())entity.discard();
        }
    }
    /** Reserve vanilla projection entities before dispatch, publish/attach only
     * after the detached graph transaction has been accepted. */
    private static NativeHangingCableEntity reserveCableProjection(ServerLevel level,NativeAuthoritySavedData data,NativeCableViewState state){
        if(data.retiredCable(state.id())||level.getEntity(state.id())!=null)return null;
        var entity=NativeHangingCableEntity.create(level,state);
        if(!NativeLoadedWorld.loaded(level,entity.blockPosition()))return null;
        entity.reserveProjection();
        if(!level.tryAddFreshEntityWithPassengers(entity)){entity.discard();return null;}
        return entity;
    }
    static boolean queueNativeInstall(ServerLevel level,NativeCableViewState state,EmbeddedPermanentGrid.Device open,
                                      java.util.function.Consumer<RuntimeException> complete){
        check(level);var data=committed.get(level);if(data==null||!data.healthy())return false;
        var owner=data.cableOwner();var entity=reserveCableProjection(level,data,state);if(entity==null)return false;
        boolean queued=false;
        try{
            queued=owner.queueInstall(data,state,open,error->{
                if(error!=null){entity.discard();complete.accept(error);return;}
                // The graph is authoritative even if the chunk unloaded during
                // admission. A committed debit may not be refunded while its
                // edge exists; the projection reconciler will recreate the view.
                complete.accept(null);
                if(!entity.isRemoved()){entity.acceptProjection();entity.attach(owner);}
                publishNativeGeometry(level,data);
            });return queued;
        }finally{if(!queued)entity.discard();}
    }
    private static boolean queueNativeReplacement(ServerLevel level,NativeCableViewOwner owner,
            List<NativeHangingCableEntity> old,List<NativeCableViewOwner.Lease> leases,List<NativeCableViewState> replacements,
            java.util.function.Consumer<EmbeddedPermanentGrid> operation,java.util.function.Consumer<RuntimeException> complete){
        check(level);var data=committed.get(level);
        if(data==null||!data.healthy()||owner!=data.cableOwner()||old.stream().anyMatch(e->!e.attached()))return false;
        var views=new ArrayList<NativeHangingCableEntity>();boolean queued=false;
        try{
            for(var state:replacements){var entity=reserveCableProjection(level,data,state);if(entity==null)return false;views.add(entity);}
            queued=owner.queueReplace(data,leases,operation,error->{
                if(error!=null){views.forEach(NativeHangingCableEntity::discard);complete.accept(error);return;}
                // Old leases are retired by the acknowledgement. Their world
                // callbacks therefore cannot submit a second removal.
                complete.accept(null);
                old.forEach(NativeHangingCableEntity::discard);
                for(int n=0;n<views.size();n++){
                    var entity=views.get(n);
                    if(!entity.isRemoved()){entity.acceptProjection();entity.attach(owner);}
                }
                publishNativeGeometry(level,data);
            });return queued;
        }finally{if(!queued)views.forEach(NativeHangingCableEntity::discard);}
    }
    static boolean queueNativeSplit(ServerLevel level,NativeHangingCableEntity entity,NativeCableViewOwner owner,NativeCableViewOwner.Lease lease,
                                    NativeCableSplit plan,java.util.function.Consumer<RuntimeException> complete){
        return queueNativeReplacement(level,owner,List.of(entity),List.of(lease),List.of(plan.left,plan.right),
            g->g.splitPhysical(NativeCableSplit.rebase(plan,g.cableView(plan.original.id()).orElseThrow())),complete);
    }
    static boolean queueNativeMerge(ServerLevel level,NativeHangingCableEntity first,NativeHangingCableEntity second,NativeCableViewOwner owner,
                                    NativeCableViewOwner.Lease a,NativeCableViewOwner.Lease b,NativeCableSplit.Merge plan,
                                    java.util.function.Consumer<RuntimeException> complete){
        return queueNativeReplacement(level,owner,List.of(first,second),List.of(a,b),List.of(plan.merged()),
            g->g.mergePhysical(NativeCableSplit.rebase(plan,g.cableView(plan.first().id()).orElseThrow(),g.cableView(plan.second().id()).orElseThrow())),complete);
    }
    static boolean queueNativeSegment(ServerLevel level,NativeHangingCableEntity entity,NativeCableViewOwner owner,NativeCableViewOwner.Lease lease,
                                      NativeCableSplit.SegmentCut plan,java.util.function.BiConsumer<Double,RuntimeException> complete){
        var receipt=new java.util.concurrent.atomic.AtomicReference<Double>();
        return queueNativeReplacement(level,owner,List.of(entity),List.of(lease),List.of(plan.left(),plan.right()),g->{
            var amps=g.cableCurrent(plan.original().id());
            if(amps.isEmpty())amps=g.lastThermalSample(plan.original().id()).map(v->OptionalDouble.of(v.amps())).orElseGet(OptionalDouble::empty);
            if(amps.isEmpty())throw new IllegalArgumentException("cable current not yet sampled");
            g.cutPhysical(NativeCableSplit.rebase(plan,g.cableView(plan.original().id()).orElseThrow()));receipt.set(amps.getAsDouble());
        },error->complete.accept(receipt.get(),error));
    }
    static boolean splitNativeCable(ServerLevel level,NativeHangingCableEntity original,NativeCableViewOwner owner,NativeCableViewOwner.Lease lease,NativeCableSplit plan){
        return replaceNativeCable(level,original,owner,lease,plan.original,plan.left,plan.right,()->owner.split(lease,plan));
    }
    static boolean cutNativeSegment(ServerLevel level,NativeHangingCableEntity original,NativeCableViewOwner owner,NativeCableViewOwner.Lease lease,NativeCableSplit.SegmentCut plan){
        return replaceNativeCable(level,original,owner,lease,plan.original(),plan.left(),plan.right(),()->owner.cutSegment(lease,plan));
    }
    static boolean mergeNativeCables(ServerLevel level,NativeHangingCableEntity first,NativeHangingCableEntity second,NativeCableViewOwner owner,NativeCableViewOwner.Lease a,NativeCableViewOwner.Lease b,NativeCableSplit.Merge plan){
        check(level);var data=committed.get(level);
        if(data==null||!data.healthy()||owner!=data.cableOwner()||!owner.owns(a)||!owner.owns(b)||
            !first.getUUID().equals(plan.first().id())||!second.getUUID().equals(plan.second().id()))return false;
        var next=NativeHangingCableEntity.create(level,plan.merged());
        if(data.retiredCable(next.getUUID())||level.getEntity(next.getUUID())!=null||!NativeLoadedWorld.loaded(level,next.blockPosition()))return false;
        boolean done=false;
        try{
            if(!level.tryAddFreshEntityWithPassengers(next)||!owner.merge(a,b,plan))return false;
            done=true;first.discard();second.discard();
            if(!data.healthy())return false;
            next.attach(owner);publishNativeGeometry(level,data);return next.attached();
        }catch(RuntimeException|LinkageError ex){if(done)data.fail("native merge projection: "+ex.getMessage());throw ex;}
        finally{if(!done&&!next.isRemoved())next.discard();}
    }
    private static boolean replaceNativeCable(ServerLevel level,NativeHangingCableEntity original,NativeCableViewOwner owner,NativeCableViewOwner.Lease lease,NativeCableViewState old,NativeCableViewState leftState,NativeCableViewState rightState,java.util.function.BooleanSupplier transaction){
        check(level);var data=committed.get(level);
        if(data==null||!data.healthy()||owner!=data.cableOwner()||!owner.owns(lease)||!original.getUUID().equals(old.id()))return false;
        var left=NativeHangingCableEntity.create(level,leftState);var right=NativeHangingCableEntity.create(level,rightState);
        if(data.retiredCable(left.getUUID())||data.retiredCable(right.getUUID())||level.getEntity(left.getUUID())!=null||level.getEntity(right.getUUID())!=null)return false;
        if(!NativeLoadedWorld.loaded(level,left.blockPosition())||!NativeLoadedWorld.loaded(level,right.blockPosition()))return false;
        boolean committed=false;
        try{
            if(!level.tryAddFreshEntityWithPassengers(left)||!level.tryAddFreshEntityWithPassengers(right))return false;
            // Both replacement entities staged on the server thread. No ticks or
            // callbacks may create a second edge before the graph transaction.
            if(!transaction.getAsBoolean())return false;
            committed=true;original.discard();
            if(!data.healthy())return false;
            left.attach(owner);right.attach(owner);publishNativeGeometry(level,data);
            return left.attached()&&right.attached();
        }catch(RuntimeException|LinkageError ex){if(committed)data.fail("native cable split projection: "+ex.getMessage());throw ex;}
        finally{if(!committed){if(!left.isRemoved())left.discard();if(!right.isRemoved())right.discard();}}
    }
    static void publishNativeGeometry(ServerLevel level,NativeAuthoritySavedData data){
        var previous=published.computeIfAbsent(level,k->new HashSet<>());var next=new HashSet<UUID>();
        var grid=data.grid();if(grid!=null)for(var id:grid.physicalCableIds()){
            var physical=grid.physicalCable(id).orElseThrow();
            if(physical.visual()!=null&&!physical.thermal().conductorFailed()){
                io.github.jvfl2006.industrialelectrodynamics.visual.CableVisualServer.upsert(level,physical.visual());next.add(id);
            }
        }
        for(var id:previous)if(!next.contains(id))io.github.jvfl2006.industrialelectrodynamics.visual.CableVisualServer.remove(level,id);
        previous.clear();previous.addAll(next);
    }
    // Only repair projections in chunks whose entity storage has finished
    // loading. Follow accepted identities; never create a second numerical edge
    // and never force-load a chunk. Bound work across very large grids.
    private static final Map<ServerLevel,Integer> cableRepairCursor=new IdentityHashMap<>();
    private static final Map<ServerLevel,Long> lastCableRepairTick=new IdentityHashMap<>();
    private static void repairCableProjections(ServerLevel level,NativeAuthoritySavedData data){
        if(!data.healthy()||data.hasPending()||level.getGameTime()%20!=0)return;
        if(Objects.equals(lastCableRepairTick.put(level,level.getGameTime()),level.getGameTime()))return;
        var grid=data.grid();var ids=grid.physicalCableIds();if(ids.isEmpty()){cableRepairCursor.remove(level);return;}
        int start=Math.floorMod(cableRepairCursor.getOrDefault(level,0),ids.size());int count=Math.min(128,ids.size());
        for(int j=0;j<count;j++){
            var id=ids.get((start+j)%ids.size());if(level.getEntity(id)!=null||data.retiredCable(id))continue;
            var state=grid.cableView(id).orElse(null);if(state==null||state.physical().thermal().conductorFailed())continue;
            var visual=state.visual();
            var pos=net.minecraft.core.BlockPos.containing((visual.a().x+visual.b().x)*.5,visual.a().y,(visual.a().z+visual.b().z)*.5);
            if(!NativeLoadedWorld.loaded(level,pos)||!level.areEntitiesLoaded(new net.minecraft.world.level.ChunkPos(pos).toLong()))continue;
            var entity=reserveCableProjection(level,data,state);
            if(entity!=null){entity.acceptProjection();entity.attach(data.cableOwner());}
        }
        cableRepairCursor.put(level,(start+count)%ids.size());
    }
    static float wireCutThreshold(){return compatibility.wireCutThreshold();}
    static NativeAuthoritySavedData durable(ServerLevel level){return committed.get(level);}
    static boolean durableOwns(Level level){
        if(!(level instanceof ServerLevel l)||!l.getServer().isSameThread())return false;
        var data=committed.get(l);return data!=null&&data.owns();
    }
    static void queuePlacement(ServerLevel level,net.minecraft.core.BlockPos pos){
        check(level);pendingPlacements.computeIfAbsent(level,k->new LinkedHashSet<>()).add(pos.immutable());
    }
    static boolean cancelPlacement(ServerLevel level,net.minecraft.core.BlockPos pos){
        var retries=placementRetries.get(level);if(retries!=null)retries.remove(pos);
        var pending=pendingPlacements.get(level);return pending!=null&&pending.remove(pos);
    }
    private static void retryPlacement(ServerLevel level,net.minecraft.core.BlockPos pos,UUID id){
        var retries=placementRetries.computeIfAbsent(level,k->new HashMap<>());
        var prior=retries.get(pos);int attempts=prior!=null&&prior.device().equals(id)?Math.min(8,prior.attempts()+1):1;
        retries.put(pos.immutable(),new PlacementRetry(id,attempts,level.getGameTime()+Math.min(40,1L<<attempts)));
        queuePlacement(level,pos);
    }
    static void detachResident(ServerLevel level,IedDeviceBlockEntity view){
        check(level);var data=committed.get(level);if(data==null||!data.healthy())return;
        long position=view.getBlockPos().asLong();
        data.grid().deviceAt(position).ifPresent(id->data.deviceViews().detach(position,id,view));
    }
    private static void drainPlacements(ServerLevel level,NativeAuthoritySavedData data){
        var pending=pendingPlacements.get(level);if(pending==null||pending.isEmpty())return;
        for(var pos:List.copyOf(pending)){
            if(!NativeLoadedWorld.loaded(level,pos))continue;
            if(!(NativeLoadedWorld.state(level,pos).getBlock() instanceof IedDeviceBlock)){cancelPlacement(level,pos);continue;}
            if(!(NativeLoadedWorld.entity(level,pos) instanceof IedDeviceBlockEntity view))continue;
            var retries=placementRetries.get(level);var retry=retries==null?null:retries.get(pos);
            if(retry!=null){
                if(!retry.device().equals(view.nativeDeviceToken()))retries.remove(pos);
                else if(level.getGameTime()<retry.afterTick())continue;
            }
            // Mailbox backpressure is not proof that a physical block is invalid.
            if(!data.mayQueueEdit())return;
            try{admit(level,data,view);}
            catch(IllegalArgumentException|IllegalStateException ex){
                cancelPlacement(level,pos);
                com.mojang.logging.LogUtils.getLogger().warn("IED local placement rejected at "+pos,ex);
                continue;
            }
            if(data.editing())return;
            cancelPlacement(level,pos);
        }
    }
    // Explicit placement and block replacement hooks. Preview admission remains
    // restricted to the validated simple families and disposable committed world.
    static void placed(ServerLevel level,IedDeviceBlockEntity view){
        check(level);var data=committed.get(level);
        if(data==null||!data.owns()||!data.healthy())return;
        try{
            if(!NativePreviewPolicy.permitted(level))throw new IllegalStateException("native placement outside disposable preview");
            requireEligibleView(level,view);
            var state=view.captureNativeInitialState();
            // Subclasses can complete their assembly after super.setPlacedBy.
            // Do not commit a partially built footprint.
            if(!state.getBoolean("IEDFootprintVerified")){queuePlacement(level,view.getBlockPos());return;}
            queuePlacement(level,view.getBlockPos());
        }catch(RuntimeException|LinkageError ex){com.mojang.logging.LogUtils.getLogger().warn("IED local placement rejected at "+view.getBlockPos(),ex);}
    }
    private static void admit(ServerLevel level,NativeAuthoritySavedData data,IedDeviceBlockEntity view){
        requireEligibleView(level,view);
        admit(level,data,view,view.captureNativeInitialState());
    }
    private static void requireEligibleView(ServerLevel level,IedDeviceBlockEntity view){
        var type=view.nativeDeviceType();
        if(type==null||!(eligible(type)||NativePreviewPolicy.fresh(level)&&(type.startsWith("coil:")||type.startsWith("conductor:")||type.startsWith("grid:")||EmbeddedPermanentGrid.batteryType(type)||EmbeddedPermanentGrid.supportsFamilyPanel(type)))||view.isRemoved()||NativeLoadedWorld.entity(level,view.getBlockPos())!=view)
            throw new IllegalStateException("unsupported native placement");
    }
    private static void admit(ServerLevel level,NativeAuthoritySavedData data,IedDeviceBlockEntity view,CompoundTag state){
        requireEligibleView(level,view);
        var type=view.nativeDeviceType();
        long pos=view.getBlockPos().asLong();var id=view.nativeDeviceToken();
        if(data.recoveryBlocked(id))throw new IllegalStateException("device state archived by record recovery; replace the affected device");
        var existing=data.grid().deviceAt(pos);
        if(existing.isPresent()){
            if(!existing.get().equals(id)||!data.grid().deviceSpec(id).orElseThrow().type().equals(type))throw new IllegalStateException("placement identity conflict");
            data.deviceViews().attach(pos,new NativeDeviceViewOwner.View<>(id,view));return;
        }
        if(!state.getBoolean("IEDFootprintVerified"))throw new IllegalStateException("unverified new native device footprint");
        var device=new EmbeddedPermanentGrid.Device(id,pos,type,state);
        if(!data.queueEdit(g->g.putDevice(device),error->{
            if(error!=null){
                var bp=view.getBlockPos();
                if(error instanceof NativeAuthoritySavedData.RetryableEditFailure&&data.healthy()&&!data.recoveryBlocked(id)
                        &&(!NativeLoadedWorld.loaded(level,bp)||(NativeLoadedWorld.entity(level,bp) instanceof IedDeviceBlockEntity live&&id.equals(live.nativeDeviceToken())&&type.equals(live.nativeDeviceType())))){
                    retryPlacement(level,bp,id);
                    com.mojang.logging.LogUtils.getLogger().warn("IED local admission will retry at {}: {}",bp,error.getMessage());
                }else{cancelPlacement(level,bp);com.mojang.logging.LogUtils.getLogger().warn("IED local device admission rejected at "+bp,error);}
                return;
            }
            if(!NativeLoadedWorld.loaded(level,view.getBlockPos())){cancelPlacement(level,view.getBlockPos());return;}
            if(!view.isRemoved()&&NativeLoadedWorld.entity(level,view.getBlockPos())==view){
                cancelPlacement(level,view.getBlockPos());
                data.deviceViews().attach(pos,new NativeDeviceViewOwner.View<>(id,view));view.setChanged();
            }else if(!data.queueEdit(g->g.removeDevice(id),rejection->{if(rejection!=null)data.fail("stale admission cleanup: "+rejection.getMessage());})){
                data.fail("stale admission cleanup unavailable");
            }
        }))throw new IllegalStateException("device admission mailbox unavailable");
    }
    static void removing(ServerLevel level,IedDeviceBlockEntity view){
        check(level);var data=committed.get(level);
        if(data==null||!data.healthy())return;
        try{
            if(!NativePreviewPolicy.permitted(level))throw new IllegalStateException("native removal outside disposable preview");
            boolean pending=cancelPlacement(level,view.getBlockPos());
            if(data.recoveryBlocked(view.nativeDeviceToken()))return;
            long pos=view.getBlockPos().asLong();var existing=data.grid().deviceAt(pos);
            if(pending&&(existing.isEmpty()||!existing.get().equals(view.nativeDeviceToken())))return;
            if(existing.isEmpty()&&data.retiredMaster(view.nativeDeviceToken(),pos,view.nativeDeviceType()))return;
            var id=existing.orElseThrow(()->new IllegalStateException("removed device absent from native graph"));
            var spec=data.grid().deviceSpec(id).orElseThrow();
            if(!view.matchesNativeIdentity(id,spec.type()))throw new IllegalStateException("removed device identity mismatch");
            removePhysical(level,data,spec,view,null,view.getBlockPos());
        }catch(RuntimeException|LinkageError ex){data.fail("native removal: "+ex.getMessage());}
    }
    /** The section callback can be delivered while its master chunk is absent.
     * Retire its circuit immediately, without loading the master. */
    static void routeSectionRemoved(Level world,net.minecraft.core.BlockPos master,net.minecraft.core.BlockPos section,net.minecraft.world.level.block.state.BlockState old){
        if(world instanceof ServerLevel level&&!sectionRemoved(world,master,section,old))compatibility.sectionRemoved(level,master,section);
    }
    static boolean sectionRemoved(Level world,net.minecraft.core.BlockPos master,net.minecraft.core.BlockPos section,net.minecraft.world.level.block.state.BlockState old){
        if(!(world instanceof ServerLevel level)||!durableOwns(level))return false;
        var data=committed.get(level);if(data==null||!data.healthy())return true;
        try{
            if(!NativePreviewPolicy.permitted(level))throw new IllegalStateException("native section removal outside disposable preview");
            if(NativeLoadedWorld.loaded(level,master))return true; // Existing block removal handles resident master.
            var id=data.grid().deviceAt(master.asLong());if(id.isEmpty())return true;
            var spec=data.grid().deviceSpec(id.get()).orElseThrow();
            var retired=NativeRetiredMaster.of(spec);
            if(master.equals(section)||!retired.footprint().matchesCell(section.asLong(),old))
                throw new IllegalStateException("remote section identity mismatch");
            removePhysical(level,data,spec,null,retired,section);
            if(NativeLoadedWorld.loaded(level,master))throw new IllegalStateException("native retirement unexpectedly loaded master chunk");
        }catch(RuntimeException|LinkageError ex){data.fail("native remote section removal: "+ex.getMessage());}
        return true;
    }
    private static void reconcileRetiredMasters(ServerLevel level,NativeAuthoritySavedData data){
        for(var retired:data.retiredMasters()){
            var pos=net.minecraft.core.BlockPos.of(retired.position());if(!NativeLoadedWorld.loaded(level,pos))continue;
            if(!(NativeLoadedWorld.entity(level,pos) instanceof IedDeviceBlockEntity view)||!view.matchesNativeIdentity(retired.device(),retired.kind()))continue;
            if(!retired.footprint().matchesCell(retired.position(),NativeLoadedWorld.state(level,pos)))throw new IllegalStateException("retired master footprint mismatch");
            if(!level.destroyBlock(pos,true))throw new IllegalStateException("retired master destruction failed");
        }
    }
    private static void removePhysical(ServerLevel level,NativeAuthoritySavedData data,EmbeddedPermanentGrid.Device spec,
            IedDeviceBlockEntity view,NativeRetiredMaster remote,net.minecraft.core.BlockPos dropAt){
            if(data.deviceRemovalPending(spec.id()))return;
            var plan=NativeDeviceRemoval.prepare(data.grid(),spec.id());
            var loaded=new HashMap<UUID,NativeHangingCableEntity>();
            for(var cable:plan.cables()){
                var resident=level.getEntity(cable.id());
                if(resident!=null){
                    if(!(resident instanceof NativeHangingCableEntity entity)||!entity.attached())
                        throw new IllegalStateException("incident cable view identity mismatch: "+cable.id());
                    loaded.put(cable.id(),entity);
                }
                var item=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(cable.installation().item());
                if(item==net.minecraft.world.item.Items.AIR)throw new IllegalStateException("unknown cable material");
            }
            data.markDeviceRemoval(spec.id());
            if(view!=null)data.deviceViews().detach(spec.position(),spec.id(),view);
            var receipt=new java.util.concurrent.atomic.AtomicReference<NativeDeviceRemoval>();
            if(!data.queueEdit(g->{
                var current=g.deviceSpec(spec.id()).orElseThrow();
                if(current.position()!=spec.position()||!current.type().equals(spec.type()))throw new IllegalArgumentException("device removal identity changed");
                if(remote!=null&&!remote.equals(NativeRetiredMaster.of(current)))throw new IllegalArgumentException("remote footprint changed before retirement");
                var actual=NativeDeviceRemoval.prepare(g,spec.id());
                g.editTopology(List.of(spec.id()),actual.ids(),List.of(),List.of());receipt.set(actual);
            },error->{
                if(error!=null){data.fail("native device removal: "+error.getMessage());return;}
                var actual=receipt.get();data.acceptDeviceRetirement(actual,remote);
                for(var cable:actual.cables()){
                    var resident=level.getEntity(cable.id());
                    if(resident instanceof NativeHangingCableEntity entity)entity.discard();
                    var item=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(cable.installation().item());
                    if(item==net.minecraft.world.item.Items.AIR)throw new IllegalStateException("unknown cable material");
                    int count=actual.recoverable(cable);
                    while(count>0){
                        int portion=Math.min(count,item.getMaxStackSize());
                        net.minecraft.world.level.block.Block.popResource(level,dropAt,new net.minecraft.world.item.ItemStack(item,portion));
                        count-=portion;
                    }
                }
                publishNativeGeometry(level,data);
            }))throw new IllegalStateException("device removal mailbox unavailable");
    }
    static EmbeddedPermanentGrid.Device controlTarget(ServerLevel level,IedDeviceBlockEntity view){
        check(level);
        var data=committed.get(level);
        if(data==null||!data.healthy())throw new IllegalStateException("native authority not writable"+(data==null?"":": "+data.failure()));
        var pos=view.getBlockPos();
        if(!NativeLoadedWorld.loaded(level,pos)||NativeLoadedWorld.entity(level,pos)!=view)throw new IllegalStateException("stale native device view");
        var id=data.grid().deviceAt(pos.asLong()).orElseThrow(()->new IllegalStateException("device absent from native graph"));
        var spec=data.grid().deviceSpec(id).orElseThrow();
        if(data.deviceRemovalPending(id))throw new IllegalStateException("device removal pending");
        if(!view.matchesNativeIdentity(id,spec.type())||!data.deviceViews().matches(pos.asLong(),id,view))throw new IllegalStateException("native device identity or resident lease mismatch");
        return spec;
    }
    /** All resident commands use the same exclusive routing and identity gate.
     * Returning false is permitted only when native authority is not active.
     * A fenced but unavailable native model is an error, never a legacy write. */
    private static boolean command(ServerLevel level,IedDeviceBlockEntity view,
            java.util.function.Predicate<String> typeCheck,
            java.util.function.BiConsumer<NativeAuthoritySavedData,UUID> action){
        if(!suppressed(level))return false;
        var spec=controlTarget(level,view);
        if(!typeCheck.test(spec.type()))throw new IllegalArgumentException("unsupported native control for "+spec.type());
        action.accept(committed.get(level),spec.id());return true;
    }
    private static <T> T read(ServerLevel level,IedDeviceBlockEntity view,
            java.util.function.BiFunction<EmbeddedPermanentGrid,UUID,T> action){
        if(!suppressed(level))return null;
        var spec=controlTarget(level,view);
        return Objects.requireNonNull(action.apply(committed.get(level).grid(),spec.id()));
    }
    static CompoundTag livePanel(ServerLevel level,IedDeviceBlockEntity view){
        return read(level,view,(grid,id)->{
            var panel=grid.acceptedPanel(id);
            if(UrbanEnergyBridge.TYPE.equals(view.nativeDeviceType()))
                committed.get(level).projectDevice(view.getBlockPos().asLong(),id,UrbanEnergyBridge.TYPE)
                    .ifPresent(state->panel.merge(state.getCompound("IEDUrbanFE")));
            panel.putBoolean("numericalSuspended",grid.suspended(id));
            if(view instanceof UrbanDistributionBoard.EntityView)UrbanDistributionBoard.linkCounts(grid,id,panel);
            if(view instanceof NativeLabDeviceEntity lab&&lab.kind().luminaire())panel.putInt("light",grid.suspended(id)?0:lab.getBlockState().getValue(NativeUrbanLampBlock.LIGHT));
            if("supervisor".equals(view.nativeDeviceType())){
                var family=WindingViewFactory.assemblyClass(view.getBlockState().getBlock());
                panel.putBoolean("monumentalConsole",family!=SupervisorAssemblyClass.STANDARD);
                panel.putBoolean("experimentalConsole",family==SupervisorAssemblyClass.EXPERIMENTAL);
                panel.putString("assemblyFamily",family.name());
            }
            if("supervisor".equals(view.nativeDeviceType())){
                var discovery=NativeSupervisorStructure.scanDetailed(level,grid,id,view.getBlockPos());
                var choices=discovery.choices();
                panel.put("choices",NativeSupervisorStructure.choices(choices));
                panel.put("assemblyIssues",discovery.issues());
                String diagnosis=NativeSupervisorStructure.diagnosis(choices,grid.deviceState(id).getCompound("IEDSupervisor"),grid.suspended(id));
                if(diagnosis.equals("formed")){
                    var footprint=PersistentGridFootprint.read(grid.deviceState(id));
                    var residency=footprint.verify(level);
                    panel.putString("structureResidency",residency.name());
                    if(residency==PersistentGridFootprint.Status.UNLOADED)diagnosis="formed_unloaded";
                    else if(residency==PersistentGridFootprint.Status.BROKEN)diagnosis="structure_changed";
                }
                if(diagnosis.equals("formed")&&panel.getBoolean("insulationTripped"))diagnosis="insulation_tripped";
                panel.putString("diagnosisKey",diagnosis.equals("no_candidate")?WindingViewFactory.assemblyClass(view.getBlockState().getBlock()).missingKey():diagnosis);
            }
            return panel;
        });
    }
    static boolean configureSource(ServerLevel level,IedDeviceBlockEntity view,io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings settings){
        return command(level,view,"source"::equals,(data,id)->data.queueEdit(g->g.configureSource(id,settings)));
    }
    static io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings sourceSettings(ServerLevel level,IedDeviceBlockEntity view){
        return read(level,view,(grid,id)->{
            var s=grid.observeSource(id).snapshot().orElseThrow();
            return new io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings(s.enabled(),s.dcVolts(),s.acRmsVolts(),s.frequencyHz(),s.phaseDegrees(),s.resistanceOhms(),s.peakTripAmps());
        });
    }
    private static void reportEdit(net.minecraft.server.level.ServerPlayer actor,RuntimeException error){
        if(error!=null)actor.displayClientMessage(net.minecraft.network.chat.Component.literal("IED: "+error.getMessage()),true);
    }
    static boolean configureBattery(ServerLevel level,IedDeviceBlockEntity view,CompoundTag config,net.minecraft.server.level.ServerPlayer actor){
        if(!suppressed(level))return false;
        if(actor==null||actor.serverLevel()!=level||actor.isSpectator()||!actor.getAbilities().mayBuild||!level.mayInteract(actor,view.getBlockPos())
            ||!LargeEquipmentAssembly.nearby(level,view.getBlockPos(),actor.getX(),actor.getY(),actor.getZ()))throw new IllegalArgumentException("Battery actor not authorized");
        return command(level,view,EmbeddedPermanentGrid::batteryType,(data,id)->{
            if(config.getBoolean("installBms")){
                var panel=data.grid().acceptedPanel(id);
                if(!panel.getString("kind").equals("cell_pack")||!panel.getBoolean("configured")||panel.getBoolean("bmsInstalled")||panel.getBoolean("wired"))
                    throw new IllegalArgumentException("Assembled disconnected pack without BMS required");
                boolean creative=actor.isCreative(),operator=creative&&actor.hasPermissions(2);
                var item=LabRegistry.CELL_BMS.get();net.minecraft.world.item.ItemStack payment=null;
                if(!creative){
                    for(var stack:actor.getInventory().items)if(stack.is(item)&&!stack.isEmpty()){payment=stack;break;}
                    if(payment==null)throw new IllegalArgumentException("BMS module required");
                }
                var detached=config.copy();
                var ticket=creative?null:NativeInventoryJournal.create(level,actor,data,List.of(NativeInventoryJournal.Material.of(item,1)),List.of());
                if(!data.queueEdit(g->g.configureBattery(id,detached,creative,operator),error->{
                    if(ticket!=null)NativeInventoryJournal.complete(data,ticket,error);reportEdit(actor,error);
                }))throw new IllegalStateException("edit mailbox unavailable");
                if(payment!=null){payment.shrink(1);NativeInventoryJournal.reserve(actor,data,ticket);}actor.getInventory().setChanged();return;
            }
            if(config.getBoolean("deposit")||config.getBoolean("withdraw")){
                if(config.getBoolean("deposit")&&config.getBoolean("withdraw"))throw new IllegalArgumentException("Conflicting inventory commands");
                var panel=data.grid().acceptedPanel(id);boolean cell=panel.getString("kind").equals("cell_pack");
                if(!cell&&!panel.getString("kind").equals("lead_battery"))throw new IllegalArgumentException("not a constructed battery");
                boolean depositing=config.getBoolean("deposit");
                if(depositing&&(panel.getBoolean("configured")||panel.getBoolean("invalidLeadSave")))throw new IllegalArgumentException("Case already assembled or damaged");
                var before=panel.getIntArray("stock");var stock=before.clone();var inv=actor.getInventory();
                var items=cell?LabRegistry.cellMaterials(io.github.jvfl2006.industrialelectrodynamics.battery.BatteryChemistry.valueOf(panel.getString("chemistry"))):
                    java.util.Arrays.stream(io.github.jvfl2006.industrialelectrodynamics.battery.LeadAcidMaterial.values()).map(m->LabRegistry.LEAD_MATERIALS.get(m).get()).toArray(net.minecraft.world.item.Item[]::new);
                if(stock.length!=items.length)throw new IllegalArgumentException("battery stock unavailable");
                var payments=new java.util.IdentityHashMap<net.minecraft.world.item.ItemStack,Integer>();
                var remaining=new ArrayList<net.minecraft.world.item.ItemStack>();for(var item:inv.items)remaining.add(item.copy());
                for(int index=0;index<items.length;index++){
                    var item=items[index];
                    if(depositing){
                        for(var stack:inv.items)if(stack.is(item)){
                            int count=Math.min(stack.getCount(),io.github.jvfl2006.industrialelectrodynamics.battery.LeadAcidMaterial.STOCK_LIMIT-stock[index]);
                            if(count>0){payments.put(stack,count);stock[index]+=count;}
                        }
                    }else{
                        // Preview capacity without mutating the player's inventory.
                        for(var stack:remaining)if(stack.is(item)&&!stack.hasTag()){
                            int count=Math.min(stock[index],stack.getMaxStackSize()-stack.getCount());stack.grow(count);stock[index]-=count;
                        }
                        for(int j=0;j<remaining.size()&&stock[index]>0;j++)if(remaining.get(j).isEmpty()){
                            int count=Math.min(stock[index],item.getMaxStackSize());remaining.set(j,new net.minecraft.world.item.ItemStack(item,count));stock[index]-=count;
                        }
                    }
                }
                var debit=new ArrayList<NativeInventoryJournal.Material>();var credit=new ArrayList<NativeInventoryJournal.Material>();
                for(int i=0;i<items.length;i++){
                    int delta=stock[i]-before[i];
                    if(delta>0)debit.add(NativeInventoryJournal.Material.of(items[i],delta));
                    if(delta<0)credit.add(NativeInventoryJournal.Material.of(items[i],-delta));
                }
                if(debit.isEmpty()&&credit.isEmpty())return;
                var ticket=NativeInventoryJournal.create(level,actor,data,debit,credit);
                if(!data.queueEdit(g->{
                    if(!Arrays.equals(before,g.livePanel(id).getIntArray("stock")))throw new IllegalArgumentException("Battery inventory changed; retry");
                    g.batteryStock(id,stock,depositing);
                },error->{NativeInventoryJournal.complete(data,ticket,error);reportEdit(actor,error);}))throw new IllegalStateException("edit mailbox unavailable");
                payments.forEach((stack,count)->stack.shrink(count));NativeInventoryJournal.reserve(actor,data,ticket);inv.setChanged();
            }else{
                if(LabKind.valueOf(view.nativeDeviceType()).constructedBattery()&&!config.getBoolean("resetNumericalFault")&&!config.contains("creativeSoc",99)){
                    var state=level.getBlockState(view.getBlockPos());var layout=LargeEquipmentAssembly.layout(state);
                    if(layout==null)throw new IllegalArgumentException("Place complete enclosure first");
                    var footprint=PersistentGridFootprint.read(data.grid().deviceState(id));
                    if(footprint.verify(level)!=PersistentGridFootprint.Status.COMPLETE)throw new IllegalArgumentException("Incomplete enclosure");
                }
                var detached=config.copy();boolean creative=actor.isCreative(),operator=creative&&actor.hasPermissions(2);
                data.queueEdit(g->g.configureBattery(id,detached,creative,operator));
            }
        });
    }
    static boolean replaceHvdcValve(ServerLevel level,IedDeviceBlockEntity view,CompoundTag config,net.minecraft.server.level.ServerPlayer actor){
        if(actor==null||actor.serverLevel()!=level||actor.isSpectator()||!actor.getAbilities().mayBuild||!level.mayInteract(actor,view.getBlockPos())||!LargeEquipmentAssembly.nearby(level,view.getBlockPos(),actor.getX(),actor.getY(),actor.getZ()))throw new IllegalArgumentException("Valve maintenance not authorized");
        return command(level,view,type->type.startsWith("hvdc:"),(data,id)->{
            var grid=data.grid();var fp=PersistentGridFootprint.read(grid.deviceState(id));
            if(fp.verify(level)!=PersistentGridFootprint.Status.COMPLETE||!grid.incidentCables(id).isEmpty())throw new IllegalArgumentException("Disconnect station and load all modules before service");
            net.minecraft.world.item.ItemStack payment=null;boolean creative=actor.isCreative();
            var item=LabRegistry.HVDC_MODULES.get(HvdcModuleBlock.Role.VALVE).get().asItem();
            if(!creative){
                for(var stack:actor.getInventory().items)if(stack.is(item)&&!stack.isEmpty()){payment=stack;break;}
                if(payment==null)throw new IllegalArgumentException("Replacement valve module required");
            }
            var detached=config.copy();
            var ticket=creative?null:NativeInventoryJournal.create(level,actor,data,List.of(NativeInventoryJournal.Material.of(item,1)),List.of());
            if(!data.queueEdit(g->{
                if(!g.incidentCables(id).isEmpty()||!fp.equals(PersistentGridFootprint.read(g.deviceState(id))))throw new IllegalArgumentException("Station changed; retry service");
                g.configureFamily(id,detached);
            },error->{if(ticket!=null)NativeInventoryJournal.complete(data,ticket,error);reportEdit(actor,error);}))throw new IllegalStateException("edit mailbox unavailable");
            if(payment!=null){payment.shrink(1);NativeInventoryJournal.reserve(actor,data,ticket);}actor.getInventory().setChanged();
        });
    }
    static boolean configureFamily(ServerLevel level,IedDeviceBlockEntity view,CompoundTag config){
        return command(level,view,EmbeddedPermanentGrid::supportsFamilyPanel,(data,id)->{
            if("supervisor".equals(view.nativeDeviceType())&&config.getBoolean("select")&&!config.getBoolean("auto")){
                long root=config.getLong("root");if(NativeSupervisorStructure.scan(level,data.grid(),id,view.getBlockPos()).stream().noneMatch(c->c.root()==root))throw new IllegalArgumentException("Unknown core selection");
            }
            var detached=config.copy();data.queueEdit(g->g.configureFamily(id,detached));
        });
    }
    static boolean supportsSwitchControl(String type){
        if(!type.startsWith("grid:"))return false;
        var kind=GridKind.valueOf(type.substring(5));return kind.switching;
    }
    static boolean sourceEarth(ServerLevel level,IedDeviceBlockEntity view,boolean grounded){
        if(!suppressed(level))return false;
        double quality=EarthNetwork.at(level,view.getBlockPos().below());
        return command(level,view,"source"::equals,(data,id)->data.queueEdit(g->g.configureSourceEarth(id,grounded,quality)));
    }
    static boolean linkPilot(ServerLevel level,IedDeviceBlockEntity view,net.minecraft.core.BlockPos target){
        if(!suppressed(level))return false;
        if(!(NativeLoadedWorld.entity(level,target) instanceof IedDeviceBlockEntity breaker))throw new IllegalArgumentException("Breaker not loaded");
        var spec=controlTarget(level,breaker);
        return command(level,view,"grid:PILOT"::equals,(data,id)->data.queueEdit(g->g.linkPilot(id,spec.id())));
    }
    static boolean commandSwitch(ServerLevel level,IedDeviceBlockEntity view,boolean closed,boolean reset,double limit){
        return command(level,view,NativeAuthorityRuntime::supportsSwitchControl,(data,id)->data.queueEdit(g->g.commandSwitch(id,closed,reset,limit)));
    }
    static boolean configureReactive(ServerLevel level,IedDeviceBlockEntity view,double value,double resistance){
        return command(level,view,type->LabKind.valueOf(type).passive(),(data,id)->data.queueEdit(g->g.configureReactive(id,value,resistance)));
    }
    static boolean configureResistor(ServerLevel level,IedDeviceBlockEntity view,double resistance){
        return command(level,view,type->LabKind.valueOf(type).resistive(),(data,id)->data.queueEdit(g->g.configureResistor(id,resistance)));
    }
    private static boolean verifyCommitted(ServerLevel level,NativeAuthoritySavedData data){
        if(NativePreviewPolicy.freshFixture(level))noPlayers(level);
        else if(NativePreviewPolicy.clientSmoke(level)&&level.players().size()>1)throw new IllegalStateException("graphical test admits at most one local CI player");
        reconcileRetiredMasters(level,data);
        if(!data.healthy())throw new IllegalStateException(data.failure());
        drainPlacements(level,data);if(data.editing())return false;
        drainCableAttachments(level,data);
        if(!data.healthy())throw new IllegalStateException(data.failure());
        var grid=data.grid();if(grid==null)return false;
        var resident=new LinkedHashMap<Long,NativeDeviceViewOwner.View<IedDeviceBlockEntity>>();
        var validation=supervisorValidation.computeIfAbsent(level,key->new NativeSupervisorValidation());
        validation.prune(grid);
        for(var d:grid.deviceSpecs()){
            if(d.type().equals(NativeCableJunction.TYPE)){NativeCableJunction.point(d);continue;}
            // A lost/cancelled removal callback must not strand the entire
            // dimension on a permanently invalid master. Only retire an identity
            // when the loaded world proves that its block has been replaced or
            // a different live device now owns its position. Unloaded chunks,
            // changed orientation and temporarily missing BEs are not proof.
            var masterPos=net.minecraft.core.BlockPos.of(d.position());
            var masterState=NativeLoadedWorld.state(level,masterPos);
            var masterEntity=masterState==null?null:NativeLoadedWorld.entity(level,masterPos);
            if(masterState!=null){
                boolean sameIdentity=masterEntity instanceof IedDeviceBlockEntity view&&view.matchesNativeIdentity(d.id(),d.type());
                boolean replacement=masterEntity instanceof IedDeviceBlockEntity view&&!view.isRemoved()
                    &&view.nativeDeviceToken()!=null&&!d.id().equals(view.nativeDeviceToken());
                if(!sameIdentity){
                    // Do not parse a large footprint again on the usual path.
                    var expected=PersistentGridFootprint.read(d.state()).masterOnly().cells().get(0).block();
                    var actual=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(masterState.getBlock()).toString();
                    boolean definitelyAbsent=!expected.equals(actual)&&!(masterState.getBlock() instanceof IedDeviceBlock);
                    if(definitelyAbsent||replacement){
                        removePhysical(level,data,d,null,null,masterPos);
                        if(replacement)queuePlacement(level,masterPos);
                        return false;
                    }
                }
            }
            // Reuse the supervisor footprint observation in this synchronous
            // validation pass. Structural mutation invalidates the observation.
            PersistentGridFootprint observedFootprint=null;
            PersistentGridFootprint.Status observedStatus=null;
            if(NativePreviewPolicy.fresh(level)&&d.type().equals("supervisor")){
                var observed=validation.observe(level,d);
                var fp=observed.footprint();var status=observed.status();
                observedFootprint=fp;observedStatus=status;var n=observed.structure();var pos=net.minecraft.core.BlockPos.of(d.position());
                if(n.getBoolean("formed")&&((status==PersistentGridFootprint.Status.BROKEN&&fp.masterOnly().verify(level)!=PersistentGridFootprint.Status.BROKEN)||!NativeSupervisorStructure.matchesLoaded(level,n))){
                    // Critical loss of an already-formed magnetic path is committed
                    // before any subsequent solve, not queued behind routine controls.
                    data.updateSupervisorStructure(d.id(),null);return false;
                }else if(!n.getBoolean("formed")&&status==PersistentGridFootprint.Status.COMPLETE
                         &&Math.floorMod(level.getGameTime()+d.position(),10)==0){
                    var candidate=NativeSupervisorStructure.choose(NativeSupervisorStructure.scan(level,grid,d.id(),pos),n);
                    if(candidate!=null&&NativeSupervisorStructure.fits(candidate,n)){
                        var id=d.id();data.queueEdit(g->g.updateSupervisorStructure(id,candidate));return false;
                    }
                }
            }
            if(NativePreviewPolicy.fresh(level)&&d.type().startsWith("hvdc:")){
                var current=PersistentGridFootprint.read(d.state());var status=current.verify(level);
                var n=grid.deviceState(d.id()).getCompound("IEDHvdc");
                if(n.getBoolean("formed")&&status==PersistentGridFootprint.Status.BROKEN&&current.masterOnly().verify(level)!=PersistentGridFootprint.Status.BROKEN){
                    var id=d.id();data.queueEdit(g->g.updateHvdcStructure(id,null));return false;
                }else if(!n.getBoolean("formed")&&status==PersistentGridFootprint.Status.COMPLETE&&level.getGameTime()%10==0&&grid.incidentCables(d.id()).isEmpty()&&n.getDouble("storedJ")<=1){
                    var fp=HvdcStructure.scan(level,net.minecraft.core.BlockPos.of(d.position()),HvdcRating.valueOf(d.type().substring(5)));
                    if(fp!=null&&grid.hvdcCanClaim(d.id(),fp)){var id=d.id();data.queueEdit(g->g.updateHvdcStructure(id,fp));return false;}
                }
            }
            if(NativePreviewPolicy.fresh(level)&&d.type().equals("tesla")){
                var current=PersistentGridFootprint.read(d.state());var pos=net.minecraft.core.BlockPos.of(d.position());var status=current.verify(level);
                var n=grid.deviceState(d.id()).getCompound("IEDTesla");
                if(n.getBoolean("formed")){
                    var layout=new TeslaStructure.Layout(net.minecraft.core.BlockPos.of(n.getLong("center")),n.getInt("radius"),n.getInt("sections"));
                    boolean changed=status==PersistentGridFootprint.Status.BROKEN&&current.masterOnly().verify(level)!=PersistentGridFootprint.Status.BROKEN;
                    if(!changed&&status==PersistentGridFootprint.Status.COMPLETE&&level.getGameTime()%10==0){
                        var scan=TeslaStructure.scan(level,pos,net.minecraft.core.Direction.NORTH);changed=!layout.equals(scan.layout());
                    }
                    if(changed){var id=d.id();if(!data.queueEdit(g->g.updateTeslaStructure(id,null,null),error->{if(error==null){var controller=TeslaStructure.owner(level,layout.center());if(controller==null||controller.equals(pos))TeslaStructure.clearVisuals(level,layout);}}))throw new IllegalStateException("edit mailbox unavailable");return false;}
                }else if(status==PersistentGridFootprint.Status.COMPLETE&&n.getDouble("stored")<=1e-3&&level.getGameTime()%10==0){
                    var layout=TeslaStructure.scan(level,pos,net.minecraft.core.Direction.NORTH).layout();
                    if(layout!=null){
                        boolean valid=true;try{new io.github.jvfl2006.industrialelectrodynamics.physics.TeslaDesign(layout.radius(),layout.secondary(),n.getInt("p"),n.getInt("s"),n.getDouble("trim"));}catch(IllegalArgumentException ex){valid=false;}
                        if(valid){var id=d.id();var fp=TeslaStructure.footprint(level,pos,layout);data.queueEdit(g->g.updateTeslaStructure(id,layout,fp));return false;}
                    }
                }
            }
            if(NativePreviewPolicy.fresh(level)&&d.type().equals("transformer:modular")){
                var current=PersistentGridFootprint.read(d.state());var pos=net.minecraft.core.BlockPos.of(d.position());var status=current.verify(level);
                if(status==PersistentGridFootprint.Status.BROKEN&&d.state().getCompound("IEDTransformer").getBoolean("formed")&&current.masterOnly().verify(level)!=PersistentGridFootprint.Status.BROKEN){data.updateTransformerStructure(d.id(),null);return false;}
                else if(status==PersistentGridFootprint.Status.COMPLETE&&!d.state().getCompound("IEDTransformer").getBoolean("formed")&&grid.incidentCables(d.id()).isEmpty()){var layout=NativeTransformerStructure.scan(level,pos);if(layout!=null){var settings=grid.deviceState(d.id()).getCompound("IEDTransformer");if((long)layout.primary()*settings.getInt("p")<=6400&&(long)layout.secondary()*settings.getInt("s")<=6400){var id=d.id();data.queueEdit(g->g.updateTransformerStructure(id,layout));return false;}}}
            }
            if(d.type().startsWith("conductor:")){
                var s=masterState;
                if(s!=null&&(!s.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING)||!s.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING).getName().equals(d.state().getCompound("IEDConductor").getString("axis"))))throw new IllegalStateException("conductor orientation changed without topology transaction");
            }
            var fp=observedFootprint==null?PersistentGridFootprint.read(d.state()):observedFootprint;
            var footprintStatus=observedStatus==null?fp.verify(level):observedStatus;
            if(fp.master()!=d.position()||footprintStatus==PersistentGridFootprint.Status.BROKEN)
                throw new IllegalStateException("native device footprint changed at "+d.position());
            var pos=masterPos;
            boolean loaded=masterState!=null;
            if(loaded){
                if(!(masterEntity instanceof IedDeviceBlockEntity view)||!view.matchesNativeIdentity(d.id(),d.type()))
                    throw new IllegalStateException("native device identity changed at "+pos);
                resident.put(d.position(),new NativeDeviceViewOwner.View<>(d.id(),view));
            }
            if(d.type().equals("phase:SOURCE")&&grid.phaseRedstoneStart(d.id()))
                grid.samplePhaseRedstone(d.id(),loaded&&residentRedstone(level,pos));
        }
        // Publish residency only after validating the entire loaded footprint.
        // Missing chunks detach views; they do not remove devices or cables.
        data.deviceViews().reconcile(resident);
        return true;
    }
    private static boolean residentRedstone(ServerLevel level,net.minecraft.core.BlockPos pos){
        // Weak-power checks can sample the neighbors of the adjacent blocks.
        for(int x:new int[]{-2,2})for(int z:new int[]{-2,2})if(!NativeLoadedWorld.loaded(level,pos.offset(x,0,z)))return false;
        return level.hasNeighborSignal(pos);
    }
    static Optional<CompoundTag> projectedState(ServerLevel level,IedDeviceBlockEntity view){
        check(level);var data=committed.get(level);
        if(data==null||!data.owns())return Optional.empty();
        var type=view.nativeDeviceType();if(type==null)return Optional.empty();
        var queued=pendingPlacements.get(level);if(data.healthy()&&queued!=null&&queued.contains(view.getBlockPos())&&!data.grid().deviceAt(view.getBlockPos().asLong()).equals(Optional.of(view.nativeDeviceToken())))return Optional.empty();
        return data.projectDevice(view.getBlockPos().asLong(),view.nativeDeviceToken(),type);
    }
    private static void publishResidentState(ServerLevel level,NativeAuthoritySavedData data){
        for(var binding:data.deviceViews().residentViews()){
            var view=binding.identity();var pos=view.getBlockPos();
            if(!NativeLoadedWorld.loaded(level,pos)||NativeLoadedWorld.entity(level,pos)!=view||view.isRemoved())continue;
            var spec=data.grid().deviceSpec(binding.device()).orElseThrow();
            if(!view.matchesNativeIdentity(spec.id(),spec.type()))throw new IllegalStateException("native visual identity changed");
            // Audio consumes read-only, post-solve observations, never persistent electrical history.
            if(view.hasTransformerAudio()&&Math.floorMod(level.getGameTime()+pos.asLong(),20)==0){
                var grid=data.grid();
                view.updateTransformerAudio(grid.suspended(spec.id())?new CompoundTag():grid.acceptedPanel(spec.id()));
            }
            if(view instanceof NativeLabDeviceEntity lab&&lab.kind().luminaire()){
                var grid=data.grid();var state=lab.getBlockState();
                if(grid.suspended(spec.id())||Math.floorMod(level.getGameTime()+pos.asLong(),4)==0){
                    var panel=grid.suspended(spec.id())?new CompoundTag():grid.acceptedPanel(spec.id());
                    int light=lab.updateLamp(panel,state.getValue(NativeUrbanLampBlock.LIGHT));
                    int oldLight=state.getValue(NativeUrbanLampBlock.LIGHT);
                    if(oldLight!=light)level.setBlock(pos,state.setValue(NativeUrbanLampBlock.LIGHT,light),3);
                    if(oldLight!=light||Math.floorMod(level.getGameTime()+pos.asLong(),UrbanLightProjection.REFRESH)==0)
                        UrbanLightProjection.update(level,pos,lab.kind(),state.getValue(IedHorizontalDeviceBlock.HORIZONTAL_FACING),light);
                }
            }
            view.nativeVisualTick(level,data.projectDevice(spec.position(),spec.id(),spec.type()).orElseThrow());
        }
    }
    private static void sampleResidentEnvironment(ServerLevel level,NativeAuthoritySavedData data){
        var grid=data.grid();
        for(var binding:data.deviceViews().residentViews()){
            var view=binding.identity();var pos=view.getBlockPos();if(!NativeLoadedWorld.loaded(level,pos)||NativeLoadedWorld.entity(level,pos)!=view)continue;
            var type=view.nativeDeviceType();var id=binding.device();
            if(type.equals("source")){
                var p=grid.acceptedPanel(id);boolean ref=p.getBoolean("earthReference");double quality=EarthNetwork.at(level,pos.below());grid.stageEnvironment(()->grid.configureSourceEarth(id,ref,quality));
            }else if(type.equals("supervisor")){
                SupervisorServiceBlock.count(level,pos).ifPresent(units->grid.sampleSupervisorServices(id,units));
            }else if(type.startsWith("CELL_")){
                // Minecraft biome climate is dimensionless. This is an explicitly game-calibrated mapping.
                double biome=level.getBiome(pos).value().getBaseTemperature();
                double ambient=Math.max(-35,Math.min(65,25+30*(biome-.8)));
                var layout=LargeEquipmentAssembly.layout(view.getBlockState());
                if(level.isRainingAt(pos.above(layout==null?1:layout.height)))ambient-=3;
                grid.sampleCellAmbient(id,ambient);
            }else if(type.startsWith("grid:")){
                var kind=GridKind.valueOf(type.substring(5));var layout=LargeEquipmentAssembly.layout(view.getBlockState());
                if(kind.airSwitch){boolean wet=level.isRainingAt(pos.above(layout==null||layout.down?1:layout.height));if(grid.acceptedPanel(id).getBoolean("weatherWet")!=wet)grid.stageEnvironment(()->grid.updateSwitchWeather(id,wet));}
                if(kind==GridKind.GROUND){
                    double q=EarthNetwork.at(level,pos.below(layout==null?1:layout.height));
                    if(layout!=null)for(int j=1;j<layout.height;j++)for(var dir:net.minecraft.core.Direction.Plane.HORIZONTAL)q=Math.max(q,EarthNetwork.at(level,pos.below(j).relative(dir)));
                    var p=grid.acceptedPanel(id);if(!p.getBoolean("earthSampled")||p.getDouble("earthQuality")!=q){var sample=new GroundElectrodeState(q,true);grid.stageEnvironment(()->grid.updateGround(id,sample));}
                }
            }
        }
    }
    private static void advanceCommitted(ServerLevel level,NativeAuthoritySavedData data){
        final long tick=data.nextRuntimeTick(level.getServer().getTickCount());
        if(!data.maySubmit(tick))return;
        long began=System.nanoTime();
        try{
            if(!verifyCommitted(level,data)||data.hasPending())return;compatibility.reconcileCables(level,data);
            repairCableProjections(level,data);
            long validated=System.nanoTime();
            if(NativePreviewPolicy.fresh(level)&&level.getGameTime()%10==0)sampleResidentEnvironment(level,data);
            NativeWorldEffects.prepare(level,data.grid());
            var generatorDrives=NativeGeneratorBridge.prepareDetached(level,data.grid());
            data.grid().applyGeneratorInputs(generatorDrives.inputs(),generatorDrives.auxiliary());
            var cableEffects=new ArrayList<PhysicalCableSnapshot>();
            final long prepared=System.nanoTime(),visualTick=level.getGameTime();
            final long[] settlementNanos={0};
            data.submitRuntimeAdvance(tick,128,compatibility.overheating(),frame->{
                long settling=System.nanoTime();
                var rf=NativeTeslaRF.validate(level,frame);
                for(var c:frame.physical()){
                    var h=c.thermal();if(c.visual()!=null&&(h.conductorFailed()||h.temperature()>=h.threshold()*.9&&visualTick%5==0))cableEffects.add(c);
                }
                settlementNanos[0]=System.nanoTime()-settling;return rf;
            },(frame,rf)->{
                long accepting=System.nanoTime();
                NativeTeslaRF.accept(level,rf);
                NativeGeneratorBridge.settle(level,data.grid(),generatorDrives.rotors());
                UrbanEnergyBridge.pushResident(level,data);
                for(var c:cableEffects)NativeCableBurnEffects.emit(level,c);
                NativeTeslaRF.deliver(level,data.grid());
                NativeWorldConductors.deliverDetachedDeviceEffects(level,frame.devices());
                NativeWorldEffects.deliverDetached(level,frame.effects());
                publishNativeGeometry(level,data);publishResidentState(level,data);
                data.recordRuntimeTiming(data.totalTicks(),validated-began,prepared-began+settlementNanos[0]+System.nanoTime()-accepting);
            });
        }
        catch(RuntimeException|LinkageError ex){com.mojang.logging.LogUtils.getLogger().error("IED native tick validation failed",ex);data.fail("world validation: "+ex.getMessage());}
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void load(LevelEvent.Load e){
        if(e.getLevel() instanceof ServerLevel l){var data=NativeAuthoritySavedData.open(l);committed.put(l,data);}
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void start(TickEvent.LevelTickEvent ev){
        if(ev.phase!=TickEvent.Phase.START||!(ev.level instanceof ServerLevel l))return;
        var data=committed.get(l);
        if(data!=null&&!data.owns()){
            if(NativePreviewPolicy.freshFixture(l)||NativePreviewPolicy.clientSmoke(l)){
                noPlayers(l);
                if(NativePreviewPolicy.freshRestart()||l.getGameTime()>=20)throw new IllegalStateException("fresh native fixture requires newly generated world");
            }
            // New dimensions in a new native-only world receive their own graph.
            // A damaged existing authority file remains owned/quarantined, never replaced.
            data.initializeEmpty(UUID.randomUUID(),l.getServer().getTickCount());
        }
        // No deadline join on the world thread. A complete frame is accepted
        // exactly once; an overloaded electrical clock may fall behind.
        if(data!=null&&data.owns()){
            data.finishPendingForWorldClock(l.getServer().getTickCount());
            if(data.offerCatchUp(l.getServer().getTickCount()))advanceCommitted(l,data);
        }
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void pollCompleted(TickEvent.ServerTickEvent ev){
        if(ev.phase!=TickEvent.Phase.END)return;
        for(var entry:List.copyOf(committed.entrySet()))if(entry.getKey().getServer().isSameThread()){
            var level=entry.getKey();var data=entry.getValue();data.finishPendingForWorldClock(level.getServer().getTickCount());
            if(level.getGameTime()%20==0)try{repairCableProjections(level,data);}catch(RuntimeException ex){data.fail("cable projection recovery: "+ex.getMessage());}
            if(data.offerLateCatchUp(level.getServer().getTickCount()))advanceCommitted(level,data);
        }
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void end(TickEvent.LevelTickEvent ev){
        if(ev.phase!=TickEvent.Phase.END||!(ev.level instanceof ServerLevel l))return;
        var durable=committed.get(l);if(durable!=null&&durable.owns()){
            durable.finishPendingForWorldClock(l.getServer().getTickCount());
            if(durable.healthy()&&!durable.hasPending()){
                if(durable.maySubmit(durable.nextRuntimeTick(l.getServer().getTickCount())))advanceCommitted(l,durable);
                else try{verifyCommitted(l,durable);}catch(RuntimeException|LinkageError ex){durable.fail("world validation: "+ex.getMessage());}
            }
            return;
        }
        compatibility.end(l);
    }
    @SubscribeEvent public static void inventoryJournalTick(TickEvent.PlayerTickEvent event){
        if(event.phase==TickEvent.Phase.END&&event.player instanceof net.minecraft.server.level.ServerPlayer player&&player.tickCount%20==0){
            try{NativeInventoryJournal.reconcile(player);}
            catch(RuntimeException error){if(player.tickCount%100==0)com.mojang.logging.LogUtils.getLogger().error("IED inventory transaction recovery",error);}
        }
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload e){
        if(e.getLevel() instanceof ServerLevel l){var pending=committed.get(l);if(pending!=null)pending.finishPending(true);UrbanLightProjection.unload(l);NativeWorldEffects.unload(l);NativeDM300Runtime.unload(l);compatibility.unload(l);var data=committed.remove(l);if(data!=null)data.close();published.remove(l);pendingPlacements.remove(l);placementRetries.remove(l);pendingCableAttachments.remove(l);cableRepairCursor.remove(l);lastCableRepairTick.remove(l);supervisorValidation.remove(l);}
    }
}

