package io.github.jvfl2006.industrialelectrodynamics;

import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** One durable authority marker + graph payload. Unlike the temporary trial
 * journal, a committed marker must never permit stale legacy startup. A
 * damaged committed checkpoint retains the original payload and fails closed.
 * Normal gameplay activation remains gated until world adapters are complete. */
final class NativeAuthoritySavedData extends SavedData implements AutoCloseable {
    static final String ID="ied_native_authority_v1";
    private EmbeddedGridSavedData data;
    private UUID generation;
    private CompoundTag initial,lastGood,rejected;
    // Serialized legacy/cutover data is retained until the first accepted
    // frame. Subsequent ticks publish detached snapshots, not full NBT trees.
    private EmbeddedPermanentGrid.CheckpointFrame lastFrame;
    private record Projection(UUID device,String kind,CompoundTag state){}
    private java.util.Map<Long,Projection> projections=java.util.Map.of();
    private record ForgeAccount(long position,CompoundTag ledger,boolean blocked){}
    // Accepted base plus coordinator-owned reservations. The latter are also
    // overlaid on the durable last-good frame, even when a solve fails.
    private final java.util.Map<UUID,ForgeAccount> forgeAccounts=new java.util.HashMap<>();
    private final java.util.Map<UUID,CompoundTag> forgeReservations=new java.util.HashMap<>();
    private final java.util.Map<UUID,EmbeddedPermanentGrid.ForgeWindow> forgeWindows=new java.util.HashMap<>();
    private boolean settling;
    private String failure="",lastFault="";
    private CompoundTag invalidInitial;
    private net.minecraft.nbt.ListTag recoveryEvidence;
    private final java.util.Set<UUID> recoveryBlockedDevices=new java.util.HashSet<>();
    boolean recoveryBlocked(UUID id){return recoveryBlockedDevices.contains(id);}
    private static final long WORK_TIMEOUT_NANOS=TimeUnit.SECONDS.toNanos(5);
    private static final long EDIT_TIMEOUT_NANOS=NativeAuthorityTickWorker.ACCESS_TIMEOUT_NANOS;
    // A requested numerical interval grants a running edit a short opportunity
    // to finish. Never merge a stale edit into a newer electrical frame.
    private static final long INTERVAL_EDIT_GRACE_NANOS=TimeUnit.MILLISECONDS.toNanos(35);
    private static final int MAX_RETIRED_EDIT_OWNERS=4;
    private final java.util.ArrayList<NativeAuthorityTickWorker> retiredEditOwners=new java.util.ArrayList<>();
    private int retiredEditOwnerCount(){
        retiredEditOwners.removeIf(NativeAuthorityTickWorker::terminated);
        return retiredEditOwners.size();
    }
    private long pendingSince,editSince;
    private boolean recovering;
    private boolean unreadable;
    private NativeCableViewOwner cableOwner;
    private NativeDeviceViewOwner<IedDeviceBlockEntity> deviceViews;
    private long serverTick=Long.MIN_VALUE;
    // One tick in flight per dimension; world references are retained only
    // in the coordinator-side acceptance record, never in the worker task.
    private NativeAuthorityTickWorker tickWorker;
    private record PendingTick(long tick,UUID generation,CompletableFuture<EmbeddedPermanentGrid.WorldSolveFrame> completion,
            Consumer<EmbeddedPermanentGrid> settle,Runnable accepted){}
    private record RuntimeCallbacks(java.util.function.Function<EmbeddedPermanentGrid.WorldSolveFrame,java.util.Map<UUID,Boolean>> validate,
            java.util.function.BiConsumer<EmbeddedPermanentGrid.WorldSolveFrame,java.util.Map<UUID,Double>> accepted){}
    private RuntimeCallbacks runtime;
    private CompletableFuture<NativeAuthorityTickWorker.Finalized> finalization;
    private java.util.Map<UUID,EmbeddedPermanentGrid.ForgeWindow> frozenForgeWindows=java.util.Map.of();
    boolean finalizationPending(){return finalization!=null;}
    private long lastCatchUpWorldTick=Long.MIN_VALUE,lastLateCatchUpWorldTick=Long.MIN_VALUE;
    private long lastAcceptedClock=Long.MIN_VALUE;
    private double intervalNanosEwma;
    static boolean lateCatchUpEligible(long lag,double measuredNanos){
        return lag>=3&&measuredNanos>0&&measuredNanos<=12_000_000;
    }
    boolean offerLateCatchUp(long worldTick){
        if(!healthy()||hasPending()||lastLateCatchUpWorldTick==worldTick||
            !lateCatchUpEligible(numericalLag(worldTick),intervalNanosEwma))return false;
        lastLateCatchUpWorldTick=worldTick;return true;
    }
    private void acceptClock(){
        lastAcceptedClock=serverTick;
        if(tickWorker!=null){long sample=tickWorker.intervalNanos();if(sample>0)intervalNanosEwma=intervalNanosEwma==0?sample:intervalNanosEwma*.8+sample*.2;}
    }
    boolean offerCatchUp(long worldTick){
        if(!healthy()||hasPending()||numericalLag(worldTick)<2||lastCatchUpWorldTick==worldTick)return false;
        lastCatchUpWorldTick=worldTick;return true;
    }
    private record DetachedEdit(java.util.function.Consumer<EmbeddedPermanentGrid> command,Consumer<RuntimeException> completion){}
    private final java.util.ArrayDeque<DetachedEdit> edits=new java.util.ArrayDeque<>();
    private DetachedEdit activeEdit;
    private CompletableFuture<NativeAuthorityTickWorker.MutationResult> editFuture;
    boolean editing(){return activeEdit!=null||!edits.isEmpty();}
    /** Admission is coordinator-only; the worker receives only the detached
     * numerical command. Results and all world callbacks remain coordinator-side. */
    static final class RetryableEditFailure extends IllegalStateException {RetryableEditFailure(String reason){super(reason);}}
    private boolean pressureNotified;
    boolean mayQueueEdit(){
        requireCoordinator();
        if(recovering||!healthy()||edits.size()>=256||retiredEditOwnerCount()>=MAX_RETIRED_EDIT_OWNERS)return false;
        if(data.grid().retiredNumericalCount()>=EmbeddedPermanentGrid.NUMERICAL_RETIRE_RESERVE){
            data.grid().releaseRetiredWorkers();
            // Coalesce the first pressure event, then keep physical edits available.
            if(!pressureNotified){pressureNotified=true;return false;}
        }else pressureNotified=false;
        return true;
    }
    boolean queueEdit(java.util.function.Consumer<EmbeddedPermanentGrid> command,Consumer<RuntimeException> completion){
        requireCoordinator();
        if(!mayQueueEdit())return false;
        edits.addLast(new DetachedEdit(Objects.requireNonNull(command),Objects.requireNonNull(completion)));
        return true;
    }
    void queueEdit(java.util.function.Consumer<EmbeddedPermanentGrid> command){
        if(!queueEdit(command,error->{if(error!=null)com.mojang.logging.LogUtils.getLogger().warn("IED edit rejected: "+error.getMessage());}))
            throw new IllegalStateException("IED edit mailbox unavailable");
    }
    private void startEdit(){
        if(activeEdit!=null||pending!=null||edits.isEmpty()||!healthy())return;
        activeEdit=edits.removeFirst();
        if(tickWorker==null)tickWorker=new NativeAuthorityTickWorker(this::fail);
        var grid=data.grid();grid.restoreAcceptedReadBeforeSubmit();
        grid.installCoordinatorBarrier(()->finishPending(true));
        editSince=System.nanoTime();editFuture=tickWorker.mutate(grid,activeEdit.command());
    }
    private boolean pollEdit(boolean wait){return pollEdit(wait,Long.MAX_VALUE);}
    private boolean pollEdit(boolean wait,long budgetDeadline){
        if(activeEdit==null&&edits.isEmpty())return false;
        try{if(activeEdit==null)startEdit();}
        catch(RuntimeException|LinkageError ex){fail("native edit dispatch: "+ex.getMessage());return false;}
        if(editFuture==null)return false;
        long remaining=Math.max(0,Math.min(EDIT_TIMEOUT_NANOS-(System.nanoTime()-editSince),
            budgetDeadline==Long.MAX_VALUE?Long.MAX_VALUE:budgetDeadline-System.nanoTime()));
        if(!wait&&!editFuture.isDone()){
            if(remaining==0)fail("native edit deadline exceeded");
            return false;
        }
        var edit=activeEdit;NativeAuthorityTickWorker.MutationResult result;
        try{
            result=await(editFuture,remaining);var grid=data.grid();
            // Rejected edits may have partially mutated the detached graph. Do
            // not accept any post-command checkpoint if the edit was rejected.
            if(result.rejection()!=null&&!Objects.equals(checkpoint(),result.checkpoint().materialize()))throw result.rejection();
            grid.installCoordinatorBarrier(null);grid.acceptDeferredCheckpoint(result.checkpoint());
            publishCheckpoint(result.checkpoint());setDirty();
        }catch(RuntimeException|LinkageError ex){
            if(data!=null)data.grid().installCoordinatorBarrier(null);
            // Keep the active edit visible to recovery so it can fence/count
            // the old owner and deliver the rejection exactly once.
            fail("native detached edit: "+ex.getMessage());
            if(activeEdit==edit){activeEdit=null;editFuture=null;rejectEdit(edit,new IllegalStateException("native detached edit",ex));}
            return false;
        }
        activeEdit=null;editFuture=null;
        try{edit.completion().accept(result.rejection());}
        catch(RuntimeException|LinkageError ex){com.mojang.logging.LogUtils.getLogger().warn("IED edit acknowledgement failed; accepted graph retained",ex);}
        return true;
    }
    private static void rejectEdit(DetachedEdit edit,RuntimeException error){
        try{edit.completion().accept(error);}catch(RuntimeException|LinkageError ex){com.mojang.logging.LogUtils.getLogger().warn("IED edit cancellation callback failed",ex);}
    }
    private record AdvanceRequest(long tick,int substeps,boolean heat,Consumer<EmbeddedPermanentGrid> settle,
            Runnable accepted,RuntimeCallbacks runtime,long deadline){}
    // Coordinator-owned reservation only: no serverTick or energy publication
    // occurs until an actual replacement/ready worker accepts the interval.
    private AdvanceRequest deferredAdvance;
    private boolean arbitratingAdvance;
    private PendingTick pending;
    private EmbeddedPermanentGrid.WorldSolveFrame settlementFrame;
    EmbeddedPermanentGrid.WorldSolveFrame worldFrame(){
        return Objects.requireNonNull(settlementFrame,"no world acceptance frame");
    }
    private long completedAsyncTicks,forcedWaits,forcedWaitNanos;
    record AsyncTiming(long accepted,long waits,long waitNanos,boolean pending){}
    AsyncTiming asyncTiming(){return new AsyncTiming(completedAsyncTicks,forcedWaits,forcedWaitNanos,hasPending());}
    boolean maySubmit(long tick){return healthy()&&!hasPending()&&tick>serverTick;}
    boolean hasPending(){return pending!=null||deferredAdvance!=null||arbitratingAdvance||editing();}
    // World ticks never wait for the numeric clock. If overloaded, the
    // electrical clock advances one complete interval when the owner is ready.
    long nextRuntimeTick(long worldTick){
        return serverTick==Long.MIN_VALUE?worldTick:Math.min(worldTick,serverTick+1);
    }
    long numericalLag(long worldTick){long tick=lastAcceptedClock==Long.MIN_VALUE?serverTick:lastAcceptedClock;return tick==Long.MIN_VALUE?0:Math.max(0,worldTick-tick);}

    private void requireCoordinator(){if(tickWorker!=null)tickWorker.requireCoordinator();}
    boolean submitAdvance(long tick,int substeps,boolean heat,Consumer<EmbeddedPermanentGrid> settle,Runnable accepted){
        return requestAdvance(tick,substeps,heat,settle,accepted,null);
    }
    private boolean requestAdvance(long tick,int substeps,boolean heat,Consumer<EmbeddedPermanentGrid> settle,Runnable accepted,RuntimeCallbacks callbacks){
        requireCoordinator();
        Objects.requireNonNull(settle);Objects.requireNonNull(accepted);
        if(!healthy()||recovering||arbitratingAdvance||pending!=null||deferredAdvance!=null||tick<=serverTick)return false;
        var request=new AdvanceRequest(tick,substeps,heat,settle,accepted,callbacks,System.nanoTime()+INTERVAL_EDIT_GRACE_NANOS);
        if(editing()){
            // Do not overtake operations that were queued before this request.
            // A single running detached transaction can be cancelled safely.
            if(activeEdit==null||!edits.isEmpty())return false;
            deferredAdvance=request;return true;
        }
        return dispatchAdvance(request);
    }
    private boolean dispatchAdvance(AdvanceRequest request){
        if(!healthy()||recovering||pending!=null||activeEdit!=null||request.tick()<=serverTick)return false;
        long tick=request.tick();int substeps=request.substeps();boolean heat=request.heat();
        var grid=data.grid();
        if(tickWorker==null)tickWorker=new NativeAuthorityTickWorker(this::fail);
        grid.installCoordinatorBarrier(()->finishPending(true));
        try{
            forgeWindows.clear();
            for(var entry:forgeAccounts.entrySet()){
                if(!acceptedForgeDevice(entry.getValue().position(),entry.getKey()))continue;
                var before=UrbanEnergyBridge.view(forgeReservations.getOrDefault(entry.getKey(),entry.getValue().ledger()));
                int limit=before.preview(UrbanEnergyBridge.MAX_FE_TICK,before.importMode(),before.exchangeTick()==Long.MAX_VALUE?Long.MIN_VALUE:before.exchangeTick()+1);
                if(limit>0)forgeWindows.put(entry.getKey(),new EmbeddedPermanentGrid.ForgeWindow(limit,0,before,before));
            }
            grid.restoreAcceptedReadBeforeSubmit();
            var result=tickWorker.start(grid,tick,substeps,heat,java.util.Map.copyOf(forgeWindows));
            pendingSince=System.nanoTime();pending=new PendingTick(tick,generation,result,request.settle(),request.accepted());
            runtime=request.runtime();serverTick=tick;
            return true;
        }catch(RuntimeException|LinkageError ex){
            grid.installCoordinatorBarrier(null);
            fail("native async dispatch: "+ex.getMessage());
            return false;
        }
    }
    boolean submitRuntimeAdvance(long tick,int substeps,boolean heat,
            java.util.function.Function<EmbeddedPermanentGrid.WorldSolveFrame,java.util.Map<UUID,Boolean>> validate,
            java.util.function.BiConsumer<EmbeddedPermanentGrid.WorldSolveFrame,java.util.Map<UUID,Double>> accepted){
        return requestAdvance(tick,substeps,heat,g->{},()->{},new RuntimeCallbacks(Objects.requireNonNull(validate),Objects.requireNonNull(accepted)));
    }
    private boolean finishRuntime(boolean wait){
        var work=pending;
        if(!healthy()||!Objects.equals(work.generation(),generation)||work.tick()!=serverTick)
            throw new IllegalStateException("native runtime generation/tick mismatch");
        if(finalization==null){
            if(!wait&&!work.completion().isDone())return false;
            var frame=await(work.completion());settlementFrame=frame;
            java.util.Map<UUID,Boolean> rf;
            try{rf=java.util.Map.copyOf(runtime.validate().apply(frame));}
            catch(RuntimeException|LinkageError ex){
                // The current runtime validation callback authorizes Tesla RF
                // settlement. Without a Tesla, no external authorization can
                // have been lost; retain the electrical result. With Tesla,
                // fail closed until the independent RF receipt path is proven.
                if(frame.specs().values().stream().anyMatch(d->"tesla".equals(d.type())))throw ex;
                lastFault="runtime validation (no RF devices): "+ex;
                com.mojang.logging.LogUtils.getLogger().warn("IED validation callback failed without RF devices; numerical frame retained",ex);
                rf=java.util.Map.of();
            }
            var retired=frame.physical().stream().filter(c->c.thermal().conductorFailed()).map(PhysicalCableSnapshot::id).toList();
            frozenForgeWindows=java.util.Map.copyOf(forgeWindows);
            pendingSince=System.nanoTime();finalization=tickWorker.finalizeInterval(data.grid(),frozenForgeWindows,rf,retired);
            if(!wait)return false;
        }
        if(!wait&&!finalization.isDone())return false;
        var result=await(finalization);var callbacks=runtime;var frame=settlementFrame;
        var late=new java.util.HashMap<UUID,CompoundTag>();
        var grid=data.grid();
        for(var device:result.checkpoint().forgeDevices()){
            var id=device.id();var frozen=frozenForgeWindows.get(id);var current=forgeWindows.get(id);
            if(frozen==null||current==null||current.traded()==frozen.traded())continue;
            int count=current.traded()-frozen.traded();
            var base=device.state().getCompound("IEDUrbanFE");
            late.put(id,UrbanEnergyBridge.lateLedger(base,count,current.after()));
        }
        for(var e:forgeWindows.entrySet()){
            var frozen=frozenForgeWindows.get(e.getKey());
            if(frozen!=null&&e.getValue().traded()!=frozen.traded()&&!late.containsKey(e.getKey()))
                throw new IllegalStateException("late FE receipt lost device "+e.getKey());
        }
        grid.installCoordinatorBarrier(null);grid.acceptDeferredCheckpoint(result.checkpoint());
        retiredCables.addAll(result.retired());
        if(cableOwner!=null)for(var id:result.retired())cableOwner.forgetRemoved(id);
        publishCheckpoint(result.checkpoint());
        forgeReservations.putAll(late);
        for(var e:late.entrySet()){
            var id=e.getKey();var current=forgeWindows.get(id);var frozen=frozenForgeWindows.get(id);
            grid.stageLateForgeEnergy(id,current.traded()-frozen.traded(),UrbanEnergyBridge.view(forgeAccounts.get(id).ledger()),current.after(),UrbanEnergyBridge.view(e.getValue()));
        }
        pending=null;runtime=null;finalization=null;settlementFrame=null;forgeWindows.clear();frozenForgeWindows=java.util.Map.of();
        totalTicks=Math.incrementExact(totalTicks);completedAsyncTicks++;acceptClock();setDirty();
        try{callbacks.accepted().accept(frame,result.rf());}
        catch(RuntimeException|LinkageError ex){com.mojang.logging.LogUtils.getLogger().warn("IED world acknowledgement failed; accepted graph retained",ex);}
        return true;
    }
    private <T> T await(CompletableFuture<T> future){return await(future,WORK_TIMEOUT_NANOS);}
    private <T> T await(CompletableFuture<T> future,long timeoutNanos){
        long began=System.nanoTime();boolean forced=!future.isDone();
        try{return future.get(timeoutNanos,TimeUnit.NANOSECONDS);}
        catch(InterruptedException ex){Thread.currentThread().interrupt();throw new CompletionException(ex);}
        catch(ExecutionException|TimeoutException ex){throw new CompletionException(ex instanceof ExecutionException&&ex.getCause()!=null?ex.getCause():ex);}
        finally{if(forced){forcedWaits++;forcedWaitNanos+=System.nanoTime()-began;}}
    }
    /** Poll normally; wait only at a logical deadline or immediate live
     * operation which cannot safely use the last published projection. */
    boolean finishPending(boolean wait){return finishPending(wait,Long.MAX_VALUE);}
    // Runtime sampling must be recreated after rollback, not retained from
    // the superseded graph. Give overdue edits a bounded arbitration budget.
    boolean finishPendingForWorldClock(long worldTick){
        long deadline=activeEdit!=null&&numericalLag(worldTick)>=2
            ?editSince+INTERVAL_EDIT_GRACE_NANOS:Long.MAX_VALUE;
        return finishPending(false,deadline);
    }
    private boolean finishPending(boolean wait,long editDeadline){
        requireCoordinator();
        if(arbitratingAdvance)return false;
        boolean completed=finishNumerical(wait);
        if(pending!=null||!healthy())return completed;
        if(deferredAdvance!=null){
            // Keep the admitted intent locally through a possible edit
            // rollback. All other recovery paths discard old callbacks.
            var request=deferredAdvance;deferredAdvance=null;
            arbitratingAdvance=true;
            try{if(activeEdit!=null)completed=pollEdit(wait,request.deadline())||completed;}
            finally{arbitratingAdvance=false;}
            if(!healthy())return completed;
            if(activeEdit!=null){deferredAdvance=request;return completed;}
            if(!dispatchAdvance(request))return completed;
            if(!wait)return completed;
            completed=finishNumerical(true)||completed;
            if(pending!=null||!healthy())return completed;
        }
        if(wait){while(editing()&&healthy())completed=pollEdit(true)||completed;}
        else if(editing())completed=pollEdit(false,editDeadline)||completed;
        return completed;
    }
    private boolean finishNumerical(boolean wait){
        requireCoordinator();
        var work=pending;
        if(work==null)return false;
        if(!wait&&System.nanoTime()-pendingSince>=WORK_TIMEOUT_NANOS&&
            !(finalization!=null?finalization.isDone():work.completion().isDone())){
            fail("native interval deadline exceeded");return false;
        }
        if(runtime!=null){
            try{return finishRuntime(wait);}catch(RuntimeException|LinkageError ex){
                com.mojang.logging.LogUtils.getLogger().error("IED asynchronous finalization failed",ex);
                var cause=ex instanceof CompletionException&&ex.getCause()!=null?ex.getCause():ex;
                fail("native solve: "+cause.getMessage());return false;
            }
        }
        if(!wait&&!work.completion().isDone())return false;
        Throwable error=null;
        EmbeddedPermanentGrid.WorldSolveFrame frame=null;
        try{frame=await(work.completion());}catch(CompletionException ex){error=ex.getCause();}
        pending=null;
        var grid=data.grid();
        grid.installCoordinatorBarrier(null);
        grid.invalidateAcceptedProjection();
        if(error!=null){fail("native solve: "+error.getMessage());return false;}
        if(!healthy()||!Objects.equals(work.generation(),generation)||work.tick()!=serverTick){
            fail("native async generation/tick mismatch");return false;
        }
        try{
            if(!forgeWindows.isEmpty())grid.closeForgeWindows(java.util.Map.copyOf(forgeWindows));
            forgeWindows.clear();
            settlementFrame=frame;
            if(!commitSolved(work.settle()))return false;
            completedAsyncTicks++;acceptClock();
            try{work.accepted().run();}catch(RuntimeException|LinkageError ex){com.mojang.logging.LogUtils.getLogger().warn("IED world acknowledgement failed; accepted graph retained",ex);}
            return true;
        }catch(RuntimeException|LinkageError ex){
            com.mojang.logging.LogUtils.getLogger().error("IED native acceptance failed",ex);
            fail("native acceptance: "+ex.getMessage());
            return false;
        }finally{settlementFrame=null;}
    }
    private long totalTicks;
    private long restoredTicks;
    // Persist retired cable IDs with the authoritative graph; a late unloaded
    // entity must never recreate an edge or yield a second item recovery.
    private final java.util.Set<UUID> retiredCables=new java.util.LinkedHashSet<>();
    private final java.util.Map<UUID,NativeRetiredMaster> retiredMasters=new java.util.LinkedHashMap<>();
    private final java.util.Map<UUID,NativeInventoryJournal.Ticket> inventoryReceipts=new java.util.LinkedHashMap<>();
    private final java.util.Map<UUID,java.util.List<NativeInventoryJournal.Ticket>> receiptsByPlayer=new java.util.HashMap<>();
    private final java.util.Set<UUID> inventoryPending=new java.util.HashSet<>();
    private java.util.Set<UUID> durableInventory=java.util.Set.of();
    void trackInventory(NativeInventoryJournal.Ticket ticket){
        requireCoordinator();if(!ticket.generation().equals(generation)||inventoryReceipts.containsKey(ticket.id())||!inventoryPending.add(ticket.id()))
            throw new IllegalArgumentException("duplicate or stale inventory transaction");
    }
    private void recordInventory(NativeInventoryJournal.Ticket ticket){
        if(!ticket.generation().equals(generation)||inventoryReceipts.putIfAbsent(ticket.id(),ticket)!=null)throw new IllegalArgumentException("invalid inventory receipt");
        receiptsByPlayer.computeIfAbsent(ticket.player(),id->new java.util.ArrayList<>()).add(ticket);
    }
    void finishInventory(NativeInventoryJournal.Ticket ticket,boolean accepted){
        requireCoordinator();if(!inventoryPending.remove(ticket.id()))throw new IllegalStateException("untracked inventory transaction");
        if(accepted){recordInventory(ticket);setDirty();}
    }
    boolean inventoryPending(UUID id){return inventoryPending.contains(id);}
    boolean inventoryAccepted(UUID id){return inventoryReceipts.containsKey(id);}
    boolean inventoryDurable(UUID id){return durableInventory.contains(id);}
    java.util.List<NativeInventoryJournal.Ticket> inventoryReceipts(UUID player){return java.util.List.copyOf(receiptsByPlayer.getOrDefault(player,java.util.List.of()));}
    static NativeAuthoritySavedData open(ServerLevel l){
        if(!l.getServer().isSameThread())throw new IllegalStateException("server thread required");
        var path=net.minecraft.world.level.dimension.DimensionType.getStorageFolder(l.dimension(),l.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)).resolve("data").resolve(ID+".dat");
        boolean fileMayExist=!java.nio.file.Files.notExists(path);
        var result=l.getDataStorage().computeIfAbsent(tag->DcDcSaveRescue.load(tag,path),NativeAuthoritySavedData::new,ID);
        if(fileMayExist&&!result.owns())result.unreadableCheckpoint();
        return result;
    }
    static NativeAuthoritySavedData load(CompoundTag tag){
        var original=loadStrict(tag);
        if(original.healthy()||!original.owns())return original;
        NativeAuthoritySavedData recovered=null;
        try{
            var candidate=NativeSaveRecordRecovery.candidate(tag);
            if(candidate==null)return original;
            recovered=loadStrict(candidate);
            if(!recovered.healthy()){recovered.close();return original;}
            recovered.setDirty();
            original.close();
            return recovered;
        }catch(RuntimeException|LinkageError ex){
            if(recovered!=null)recovered.close();
            com.mojang.logging.LogUtils.getLogger().warn("IED record recovery refused; original retained",ex);
            return original;
        }
    }
    static NativeAuthoritySavedData loadFromWorld(CompoundTag tag,java.nio.file.Path path){
        var recovered=load(tag);
        if(!recovered.healthy()||!recovered.isDirty())return recovered;
        try{
            var backup=path.resolveSibling(path.getFileName()+".before-record-rescue-"+UUID.randomUUID()+".bak");
            java.nio.file.Files.copy(path,backup);
            try(var channel=java.nio.channels.FileChannel.open(backup,java.nio.file.StandardOpenOption.WRITE)){channel.force(true);}
            recovered.save(path.toFile());
            if(recovered.isDirty())throw new java.io.IOException("record recovery write failed");
            com.mojang.logging.LogUtils.getLogger().warn("IED record recovery backup: {}",backup);
            return recovered;
        }catch(java.io.IOException|RuntimeException|LinkageError ex){
            recovered.close();com.mojang.logging.LogUtils.getLogger().error("IED record recovery could not persist",ex);
            return loadStrict(tag);
        }
    }
    static NativeAuthoritySavedData loadStrict(CompoundTag tag){
        var result=new NativeAuthoritySavedData();
        try{
            if(tag.getInt("Schema")!=1||!tag.contains("Owner",8))throw new IllegalArgumentException("authority schema");
            if("LEGACY".equals(tag.getString("Owner")))return result;
            if(!"NATIVE".equals(tag.getString("Owner"))||!tag.hasUUID("Generation")||!tag.contains("Initial",10)||!tag.contains("Grid",10)||!tag.contains("TotalTicks",4)||tag.getLong("TotalTicks")<0)
                throw new IllegalArgumentException("invalid native authority");
            result.generation=tag.getUUID("Generation");result.initial=tag.getCompound("Initial").copy();
            result.lastGood=tag.getCompound("Grid").copy();result.totalTicks=tag.getLong("TotalTicks");result.restoredTicks=result.totalTicks;
            result.failure="";
            result.lastFault=tag.getString("Failure");
            if(result.lastFault.isEmpty())result.lastFault=tag.getString("LastFault");
            result.data=EmbeddedGridSavedData.load(result.lastGood);
            if(result.data.quarantined())throw new IllegalArgumentException(result.data.error());
            result.publishCheckpoint(result.lastGood);
            try(var original=EmbeddedGridSavedData.load(result.initial)){if(original.quarantined()){
                result.invalidInitial=result.initial.copy();result.initial=result.lastGood.copy();
                com.mojang.logging.LogUtils.getLogger().warn("IED historical cutover checkpoint invalid; verified current graph retained");
            }}
            if(tag.contains("InvalidInitial",10))result.invalidInitial=tag.getCompound("InvalidInitial").copy();
            if(tag.contains("RetiredCables")){
                if(!tag.contains("RetiredCables",9))throw new IllegalArgumentException("invalid retired cable list");
                var retired=tag.getList("RetiredCables",11);
                if(retired.size()!=((net.minecraft.nbt.ListTag)tag.get("RetiredCables")).size())throw new IllegalArgumentException("invalid retired cable ID type");
                for(var entry:retired){var id=net.minecraft.nbt.NbtUtils.loadUUID(entry);
                    if(result.data.grid().cableSpec(id).isEmpty())result.retiredCables.add(id);
                    else com.mojang.logging.LogUtils.getLogger().warn("IED ignored stale retirement for live cable {}",id);
                }
            }
            if(tag.contains("RetiredMasters")){
                if(!tag.contains("RetiredMasters",9))throw new IllegalArgumentException("invalid retired master list");
                var entries=tag.getList("RetiredMasters",10);
                if(entries.size()!=((net.minecraft.nbt.ListTag)tag.get("RetiredMasters")).size())throw new IllegalArgumentException("invalid retired master type");
                for(var entry:entries){var master=NativeRetiredMaster.read((CompoundTag)entry);
                    if(result.data.grid().deviceSpec(master.device()).isEmpty())result.retiredMasters.putIfAbsent(master.device(),master);
                    else com.mojang.logging.LogUtils.getLogger().warn("IED ignored stale retirement for live master {}",master.device());
                }
            }
            if(tag.contains("InventoryReceipts",9))for(var entry:tag.getList("InventoryReceipts",10))
                result.recordInventory(NativeInventoryJournal.Ticket.read((CompoundTag)entry));
            if(tag.contains("RecoveryEvidence",9))result.recoveryEvidence=tag.getList("RecoveryEvidence",10).copy();
            if(tag.contains("RecoveryBlockedDevices",9))for(var entry:tag.getList("RecoveryBlockedDevices",11)){
                var id=net.minecraft.nbt.NbtUtils.loadUUID(entry);
                if(result.data.grid().deviceSpec(id).isPresent())throw new IllegalArgumentException("blocked device is live");
                result.recoveryBlockedDevices.add(id);
            }
            result.durableInventory=java.util.Set.copyOf(result.inventoryReceipts.keySet());
            return result;
        }catch(RuntimeException|LinkageError ex){
            result.close();result.rejected=tag.copy();result.failure="quarantined: "+ex.getMessage();return result;
        }
    }
    void unreadableCheckpoint(){if(!owns()){unreadable=true;failure="authority file exists but could not be decoded";setDirty(false);}}
    boolean owns(){return generation!=null||rejected!=null||unreadable;}
    boolean healthy(){return owns()&&!unreadable&&rejected==null&&failure.isEmpty()&&data!=null&&!data.quarantined();}
    UUID generation(){return generation;}
    String failure(){return failure;}
    record RuntimeTiming(long tick,long validationNanos,long totalNanos){}
    private RuntimeTiming runtimeTiming;
    void recordRuntimeTiming(long tick,long validationNanos,long totalNanos){
        runtimeTiming=new RuntimeTiming(tick,validationNanos,totalNanos);
    }
    RuntimeTiming runtimeTiming(){return runtimeTiming;}
    long totalTicks(){return totalTicks;}
    long restoredTicks(){return restoredTicks;}
    CompoundTag initial(){return initial==null?null:initial.copy();}
    CompoundTag checkpoint(){
        var out=lastFrame!=null?lastFrame.materialize():lastGood==null?null:lastGood.copy();
        if(out!=null&&!forgeReservations.isEmpty())for(var entry:out.getList("Devices",10)){
            var d=(CompoundTag)entry;var ledger=forgeReservations.get(d.getUUID("Id"));
            if(ledger!=null){var state=d.getCompound("State");state.put("IEDUrbanFE",ledger.copy());d.put("State",state);}
        }
        return out;
    }
    private void publishCheckpoint(EmbeddedPermanentGrid.CheckpointFrame frame){
        lastFrame=Objects.requireNonNull(frame);lastGood=null;projections=java.util.Map.of();
        forgeAccounts.clear();
        for(var d:frame.forgeDevices())forgeAccounts.put(d.id(),new ForgeAccount(d.position(),d.state().getCompound("IEDUrbanFE"),frame.forgeBlocked(d.id())));
        forgeReservations.clear();
    }
    private void publishCheckpoint(CompoundTag checkpoint){
        var next=new java.util.HashMap<Long,Projection>();
        for(var element:checkpoint.getList("Devices",10)){
            var d=(CompoundTag)element;
            if(NativeCableJunction.TYPE.equals(d.getString("Type")))continue;
            if(next.put(d.getLong("Pos"),new Projection(d.getUUID("Id"),d.getString("Type"),d.getCompound("State")))!=null)
                throw new IllegalArgumentException("duplicate projected device position");
        }
        projections=java.util.Map.copyOf(next);lastGood=checkpoint;lastFrame=null;
        forgeAccounts.clear();
        for(var entry:next.entrySet())if(entry.getValue().kind().equals(UrbanEnergyBridge.TYPE)){
            var p=entry.getValue();forgeAccounts.put(p.device(),new ForgeAccount(entry.getKey(),p.state().getCompound("IEDUrbanFE").copy(),false));
        }
        forgeReservations.clear();
    }
    java.util.Optional<CompoundTag> projectDevice(long position,UUID device,String kind){
        if(lastFrame!=null)return lastFrame.project(position,device,kind).map(state->overlayForge(device,state));
        var projection=projections.get(position);
        if(projection==null)return java.util.Optional.empty();
        if(!projection.device().equals(device)||!projection.kind().equals(kind))throw new IllegalStateException("stale native device projection");
        return java.util.Optional.of(overlayForge(device,projection.state().copy()));
    }
    private CompoundTag overlayForge(UUID device,CompoundTag state){
        var ledger=forgeReservations.get(device);if(ledger!=null)state.put("IEDUrbanFE",ledger.copy());return state;
    }
    boolean acceptedForgeDevice(long position,UUID id){
        if(!healthy())return false;
        var a=forgeAccounts.get(id);
        return a!=null&&a.position()==position&&!a.blocked()&&(data.grid().permanentlyOwned()||!data.grid().suspended(id));
    }
    EmbeddedPermanentGrid.EnergyView forgeEnergyView(UUID id){
        requireCoordinator();var a=forgeAccounts.get(id);
        if(a==null||!acceptedForgeDevice(a.position(),id))return null;
        return UrbanEnergyBridge.view(forgeReservations.getOrDefault(id,a.ledger()));
    }
    EmbeddedPermanentGrid grid(){return healthy()?data.grid():null;}
    NativeCableViewOwner cableOwner(){if(!healthy())return null;if(cableOwner==null)cableOwner=new NativeCableViewOwner(data,this::checkpointMutation,retiredCables::add);return cableOwner;}
    NativeDeviceViewOwner<IedDeviceBlockEntity> deviceViews(){
        if(!healthy())throw new IllegalStateException("native authority unavailable");
        if(deviceViews==null)deviceViews=new NativeDeviceViewOwner<>(data);
        return deviceViews;
    }
    /** Shared persistent command boundary. Invalid settings are rejected by
     * the model before checkpointing; a failed checkpoint quarantines authority. */
    private void mutate(java.util.function.Consumer<EmbeddedGridSavedData> command){
        finishPending(true);
        if(!healthy())throw new IllegalStateException("native authority unavailable");
        command.accept(data);checkpointMutation();
        if(!healthy())throw new IllegalStateException(failure);
    }
    void configureSource(UUID id,io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings settings){
        mutate(d->d.configureSource(id,settings));
    }
    void configureResistor(UUID id,double resistance){mutate(d->d.configureResistor(id,resistance));}
    void configureReactive(UUID id,double value,double resistance){mutate(d->d.configureReactive(id,value,resistance));}
    void linkPilot(UUID id,UUID target){mutate(d->d.linkPilot(id,target));}
    void configureSourceEarth(UUID id,boolean grounded,double quality){mutate(d->d.configureSourceEarth(id,grounded,quality));}
    void commandSwitch(UUID id,boolean closed,boolean reset,double limit){mutate(d->d.commandSwitch(id,closed,reset,limit));}
    void configureBattery(UUID id,CompoundTag config,boolean creative,boolean operator){mutate(d->d.configureBattery(id,config,creative,operator));}
    void batteryStock(UUID id,int[] stock,boolean depositing){mutate(d->d.batteryStock(id,stock,depositing));}
    void updateSupervisorStructure(UUID id,NativeSupervisorStructure.Candidate candidate){mutate(d->d.updateSupervisorStructure(id,candidate));}
    void updateHvdcStructure(UUID id,PersistentGridFootprint fp){mutate(d->d.updateHvdcStructure(id,fp));}
    void updateTeslaStructure(UUID id,TeslaStructure.Layout layout,PersistentGridFootprint fp){mutate(d->d.updateTeslaStructure(id,layout,fp));}
    void updateTransformerStructure(UUID id,NativeTransformerStructure.Layout layout){mutate(d->d.updateTransformerStructure(id,layout));}
    void editUrbanLinks(java.util.List<UUID> remove,java.util.List<EmbeddedPermanentGrid.Cable> add){
        mutate(d->{var g=d.grid();for(var id:remove){var edge=g.cableSpec(id).orElseThrow();if(!UrbanDistributionBoard.virtualLink(g,edge))throw new IllegalArgumentException("not an embedded building circuit");}for(var edge:add)if(!UrbanDistributionBoard.validLink(g,edge))throw new IllegalArgumentException("invalid building circuit");d.editTopology(java.util.List.of(),remove,java.util.List.of(),add);});
    }
    void queueUrbanLinks(java.util.List<UUID> remove,java.util.List<EmbeddedPermanentGrid.Cable> add){
        var removals=java.util.List.copyOf(remove);var additions=java.util.List.copyOf(add);
        queueEdit(g->{
            for(var id:removals)if(!UrbanDistributionBoard.virtualLink(g,g.cableSpec(id).orElseThrow()))throw new IllegalArgumentException("not an embedded building circuit");
            for(var edge:additions)if(!UrbanDistributionBoard.validLink(g,edge)||!g.incidentCables(edge.b().device()).isEmpty())throw new IllegalArgumentException("invalid or occupied building circuit");
            g.editTopology(java.util.List.of(),removals,java.util.List.of(),additions);
        });
    }
    int exchangeForgeEnergy(UUID id,int requested,boolean receive,boolean simulate,long tick){
        requireCoordinator();
        // The synchronous Forge API returns an exact reservation without waiting
        // for the electrical owner. No unaccepted solve may be spent.
        if(settling||arbitratingAdvance||activeEdit!=null||!healthy()||requested<=0)return 0;
        var a=forgeAccounts.get(id);
        if(a==null||!acceptedForgeDevice(a.position(),id))return 0;
        var old=forgeReservations.getOrDefault(id,a.ledger());var before=UrbanEnergyBridge.view(old);
        var window=pending!=null?forgeWindows.get(id):null;
        if(pending!=null&&window==null)return 0;
        int amount=before.preview(requested,receive,tick);
        if(window!=null)amount=Math.min(amount,window.limit()-window.traded());
        if(simulate||amount==0)return amount;
        var next=UrbanEnergyBridge.reservedLedger(old,amount,receive,tick);
        if(window!=null)forgeWindows.put(id,window.trade(amount,UrbanEnergyBridge.view(next)));
        else data.grid().stageForgeEnergy(id,amount,receive,tick,before,UrbanEnergyBridge.view(next));
        forgeReservations.put(id,next);setDirty();return amount;
    }
    void configureFamily(UUID id,CompoundTag config){mutate(d->d.configureFamily(id,config));}
    void createDevice(EmbeddedPermanentGrid.Device device){
        if(retiredMasters.containsKey(device.id()))throw new IllegalArgumentException("retired device identity reused");
        mutate(d->d.editTopology(java.util.List.of(),java.util.List.of(),java.util.List.of(device),java.util.List.of()));
    }
    /** Lazy migration of a previously unloaded, electrically incomplete wire.
     * Never import a completed unknown branch or reconnect to replacement equipment. */
    void importLegacyStub(EmbeddedWorldSnapshot.Part part){
        if(invalidInitial!=null||!healthy()||retiredCable(part.id())||grid().cableSpec(part.id()).isPresent()||part.installation()==null||!part.supported())
            throw new IllegalArgumentException("invalid late legacy stub");
        var endpoints=java.util.List.of(part.a(),part.b());var nodes=new java.util.ArrayList<EmbeddedPermanentGrid.Device>();
        var terminals=new java.util.ArrayList<EmbeddedPermanentGrid.Terminal>();boolean open=false;
        for(int side=0;side<2;side++){
            var endpoint=endpoints.get(side);UUID id;
            if(endpoint.junction()!=null){
                id=endpoint.junction();var existing=grid().deviceSpec(id);
                boolean synthetic=id.equals(EmbeddedWorldSnapshot.openEndId(part.id(),side));
                if(synthetic)open=true;
                var expected=NativeCableJunction.device(id,endpoint.point());
                if(existing.isPresent()){if(!expected.equals(existing.get()))throw new IllegalArgumentException("late stub junction mismatch");}
                else if(synthetic)nodes.add(expected);
                else throw new IllegalArgumentException("late stub original junction absent");
            }else{
                id=grid().deviceAt(endpoint.pos()).orElseThrow(()->new IllegalArgumentException("late stub original device absent"));
                boolean original=false;
                for(var entry:initial.getList("Devices",10)){
                    var d=(CompoundTag)entry;if(d.getLong("Pos")==endpoint.pos()&&d.getUUID("Id").equals(id)){original=true;break;}
                }
                if(!original)throw new IllegalArgumentException("late stub would reconnect to replacement device");
            }
            terminals.add(new EmbeddedPermanentGrid.Terminal(id,endpoint.terminal()));
        }
        if(!open)throw new IllegalArgumentException("late cable has no original open end");
        var physical=new PhysicalCableSnapshot(part.id(),part.resistance(),part.thermal(),part.visual());
        var view=new NativeCableViewState(part.id(),part.installation(),physical);
        if(!part.a().matches(view.installation().a())||!part.b().matches(view.installation().b())||physical.thermal().conductorFailed())
            throw new IllegalArgumentException("late stub payload mismatch");
        var cable=new EmbeddedPermanentGrid.Cable(part.id(),terminals.get(0),terminals.get(1),part.resistance());
        mutate(d->{
            d.editTopology(java.util.List.of(),java.util.List.of(),nodes,java.util.List.of(cable));
            d.grid().attachPhysical(physical);d.attachInstallation(view);
        });
    }
    boolean retiredCable(UUID id){return retiredCables.contains(id);}
    void retireProjectionCable(UUID id){if(grid().cableSpec(id).isPresent())throw new IllegalStateException("cannot retire a live cable");retiredCables.add(id);setDirty();}
    java.util.List<NativeRetiredMaster> retiredMasters(){return java.util.List.copyOf(retiredMasters.values());}
    boolean retiredMaster(UUID id,long pos,String kind){var record=retiredMasters.get(id);return record!=null&&record.matches(id,pos,kind);}
    private final java.util.Set<UUID> pendingDeviceRemovals=new java.util.HashSet<>();
    boolean deviceRemovalPending(UUID id){return pendingDeviceRemovals.contains(id);}
    void markDeviceRemoval(UUID id){if(!pendingDeviceRemovals.add(id))throw new IllegalStateException("duplicate pending device removal");}
    void acceptDeviceRetirement(NativeDeviceRemoval plan,NativeRetiredMaster remote){
        if(grid().deviceSpec(plan.device()).isPresent())throw new IllegalStateException("device still live after retirement");
        pendingDeviceRemovals.remove(plan.device());
        for(var id:plan.ids()){retiredCables.add(id);if(cableOwner!=null)cableOwner.forgetRemoved(id);}
        if(remote!=null)retiredMasters.put(remote.device(),remote);setDirty();
    }
    void removeDevice(NativeDeviceRemoval plan){removeDevice(plan,null);}
    void removeDevice(NativeDeviceRemoval plan,NativeRetiredMaster remote){
        mutate(d->{
            for(var id:plan.ids())if(retiredCables.contains(id))throw new IllegalStateException("live cable already retired");
            if(remote!=null){
                var device=d.grid().deviceSpec(plan.device()).orElseThrow();
                if(!remote.equals(NativeRetiredMaster.of(device))||retiredMasters.containsKey(remote.device()))throw new IllegalArgumentException("retired master identity mismatch");
            }
            plan.apply(d);retiredCables.addAll(plan.ids());
            if(remote!=null)retiredMasters.put(remote.device(),remote);
        });
    }
    private void checkpointMutation(){if(healthy())try{publishCheckpoint(data.grid().captureCheckpoint());setDirty();}catch(RuntimeException|LinkageError ex){fail("native mutation checkpoint: "+ex.getMessage());}}
    /** Call only after exclusive world ownership has been proven. No rollback
     * to the stale legacy graph once a native tick has been committed. */
    void commit(CompoundTag candidate,UUID id,long currentTick){commitValidated(candidate,id,currentTick,false);}
    /** New empty dimension ownership, never an escape from failed legacy import. */
    void initializeEmpty(UUID id,long currentTick){
        try(var empty=new EmbeddedGridSavedData()){commitValidated(empty.save(new CompoundTag()),id,currentTick,true);}
    }
    private void commitValidated(CompoundTag candidate,UUID id,long currentTick,boolean fresh){
        if(owns())throw new IllegalStateException("authority already committed or quarantined");
        Objects.requireNonNull(id);var next=EmbeddedGridSavedData.load(candidate);
        try{
            if(next.quarantined()||!candidate.equals(next.save(new CompoundTag())))throw new IllegalArgumentException("candidate cannot round-trip");
            var state=next.grid().status();
            if(fresh?(state.devices()!=0||state.cables()!=0):(state.devices()==0||state.cables()==0))throw new IllegalArgumentException("invalid initial native authority topology");
        }catch(RuntimeException ex){next.close();throw ex;}
        data=next;generation=id;initial=candidate.copy();publishCheckpoint(candidate.copy());serverTick=currentTick;lastAcceptedClock=currentTick;setDirty();
    }
    /** Explicit operator recovery from a numerical failure only. Reopen the last
     * published graph, never the partially advanced model or legacy graph.
     * Programmable sources and AC armatures must be explicitly enabled again.
     * This emergency recovery intentionally de-energizes both source families. */
    int resumeSuspended(){
        finishPending(true);
        if(!healthy())throw new IllegalStateException("native authority unavailable");
        int count=data.grid().resumeSuspended();checkpointMutation();
        if(!healthy())throw new IllegalStateException(failure);
        return count;
    }
    int recoverNonConvergence(){
        finishPending(true);
        if(!owns()||unreadable||rejected!=null||(lastGood==null&&lastFrame==null)||
            !failure.startsWith("native solve: native island did not converge"))
            throw new IllegalStateException("Recovery is available only for a native convergence quarantine");
        var candidate=checkpoint();int disabled=0;
        for(var element:candidate.getList("Devices",10)){
            var d=(CompoundTag)element;
            var type=d.getString("Type");
            var state=d.getCompound("State");
            if(type.equals("source")){
                var source=state.getCompound("IEDSource");
                if(source.getBoolean("Enabled")){source.putBoolean("Enabled",false);state.put("IEDSource",source);d.put("State",state);disabled++;}
                continue;
            }
            if(!EmbeddedGeneratorDevices.acOutput(type))continue;
            var gen=state.getCompound("IEDGenerator");
            gen.putBoolean("enabled",false);state.put("IEDGenerator",gen);d.put("State",state);disabled++;
        }
        var next=EmbeddedGridSavedData.load(candidate);
        try{
            if(next.quarantined())throw new IllegalStateException("Recovery checkpoint invalid: "+next.error());
            var verified=next.save(new CompoundTag());
            publishCheckpoint(verified);
        }catch(RuntimeException|LinkageError ex){next.close();throw ex;}
        if(data!=null){next.grid().inheritNumericalBudget(data.grid());data.close();}
        data=next;failure="";serverTick=lastAcceptedClock;setDirty();return disabled;
    }
    boolean advance(long tick,int substeps,boolean heat){return advance(tick,substeps,heat,g->{});}
    boolean advance(long tick,int substeps,boolean heat,java.util.function.Consumer<EmbeddedPermanentGrid> settle){
        finishPending(true);
        if(!owns())return false;
        if(serverTick==tick)return false;
        if(tick<serverTick){com.mojang.logging.LogUtils.getLogger().warn("IED ignored out-of-order server tick {}",tick);return false;}
        serverTick=tick;
        if(!healthy())return false;
        try{
            data.grid().tick(tick,substeps,heat);
            if(!data.grid().activeIslandsConvergedLastTick())throw new IllegalStateException("native island did not converge: "+data.grid().unconvergedIslands());
            settlementFrame=data.grid().captureWorldSolve();
            try{return commitSolved(settle);}finally{settlementFrame=null;}
        }catch(RuntimeException|LinkageError ex){com.mojang.logging.LogUtils.getLogger().error("IED native solve failed",ex);fail("native solve: "+ex.getMessage());return false;}
    }
    private boolean commitSolved(Consumer<EmbeddedPermanentGrid> settle){
        settling=true;
        try{
            // Only the coordinator can perform world/entity settlement.
            settle.accept(data.grid());
            // A burnt conductor is removed by the graph owner even when its
            // entity is not resident. Its late save must never recreate an edge.
            var failed=worldFrame().physical().stream().filter(c->c.thermal().conductorFailed()).map(PhysicalCableSnapshot::id).toList();
            if(!failed.isEmpty()){
                data.editTopology(java.util.List.of(),failed,java.util.List.of(),java.util.List.of());
                retiredCables.addAll(failed);
                if(cableOwner!=null)for(var id:failed)cableOwner.forgetRemoved(id);
            }
            var next=data.grid().captureCheckpoint();long count=Math.incrementExact(totalTicks);
            publishCheckpoint(next);totalTicks=count;lastAcceptedClock=serverTick;setDirty();return true;
        }catch(RuntimeException|LinkageError ex){com.mojang.logging.LogUtils.getLogger().error("IED native solve failed",ex);fail("native solve: "+ex.getMessage());return false;}
        finally{settling=false;}
    }
    void fail(String reason){
        if(!owns()||unreadable||rejected!=null||recovering)return;
        lastFault=Objects.requireNonNull(reason);
        com.mojang.logging.LogUtils.getLogger().warn("IED authority recovery: {}",reason);
        recovering=true;
        try{
            // Materialize only the accepted frame, including irrevocable FE
            // reservations. The rejected worker cannot publish another frame.
            var accepted=checkpoint();
            var next=accepted==null?null:EmbeddedGridSavedData.load(accepted);
            if(next==null||next.quarantined()){
                failure=reason+"; accepted checkpoint unavailable";
                if(next!=null)next.close();
                setDirty();return;
            }
            var old=data;var worker=tickWorker;
            if(old!=null)old.grid().installCoordinatorBarrier(null);
            pending=null;runtime=null;finalization=null;settlementFrame=null;deferredAdvance=null;
            forgeWindows.clear();frozenForgeWindows=java.util.Map.of();
            var active=activeEdit;activeEdit=null;editFuture=null;
            var queued=new java.util.ArrayList<>(edits);edits.clear();
            if(cableOwner!=null)cableOwner.close();cableOwner=null;
            // Old view leases belong to the detached graph; never dispatch
            // synchronous commands back to that worker during replacement.
            deviceViews=null;
            if(old!=null)next.grid().inheritNumericalBudget(old.grid());
            data=next;tickWorker=null;publishCheckpoint(accepted);
            serverTick=lastAcceptedClock;failure="";setDirty();
            if(old!=null){if(worker!=null){
                if(active!=null){retiredEditOwners.add(worker);retiredEditOwnerCount();}
                worker.abandon(old::close);
            }else old.close();}
            else if(worker!=null)worker.close();
            var error=new RetryableEditFailure(reason);
            if(active!=null)rejectEdit(active,error);
            for(var edit:queued)rejectEdit(edit,error);
            pendingDeviceRemovals.clear();
        }finally{recovering=false;}
    }
    @Override public CompoundTag save(CompoundTag ignored){
        requireCoordinator();
        // A running interval is not yet committed. Persist the last accepted
        // frame plus irrevocable external reservations without touching the worker.
        if(unreadable)throw new IllegalStateException("unreadable authority file must not be overwritten");
        if(rejected!=null)return rejected.copy();
        var t=new CompoundTag();t.putInt("Schema",1);t.putString("Owner",owns()?"NATIVE":"LEGACY");
        if(owns()){
            t.putUUID("Generation",generation);t.put("Initial",initial.copy());t.put("Grid",checkpoint());t.putLong("TotalTicks",totalTicks);
            t.putString("Failure",failure);if(!lastFault.isEmpty())t.putString("LastFault",lastFault);
            if(invalidInitial!=null)t.put("InvalidInitial",invalidInitial.copy());
            if(recoveryEvidence!=null)t.put("RecoveryEvidence",recoveryEvidence.copy());
            if(!recoveryBlockedDevices.isEmpty()){
                var blocked=new net.minecraft.nbt.ListTag();recoveryBlockedDevices.stream().sorted().forEach(id->blocked.add(net.minecraft.nbt.NbtUtils.createUUID(id)));
                t.put("RecoveryBlockedDevices",blocked);
            }
            if(!inventoryReceipts.isEmpty()){var records=new net.minecraft.nbt.ListTag();for(var receipt:inventoryReceipts.values())records.add(receipt.write());t.put("InventoryReceipts",records);}
            if(!retiredCables.isEmpty()){
                var list=new net.minecraft.nbt.ListTag();retiredCables.stream().sorted().forEach(id->list.add(net.minecraft.nbt.NbtUtils.createUUID(id)));t.put("RetiredCables",list);
            }
            if(!retiredMasters.isEmpty()){
                var list=new net.minecraft.nbt.ListTag();retiredMasters.values().stream().sorted(java.util.Comparator.comparing(NativeRetiredMaster::device)).forEach(m->list.add(m.write()));t.put("RetiredMasters",list);
            }
        }
        return t;
    }
    @Override public void save(java.io.File file){
        requireCoordinator();if(!isDirty())return;
        var root=new CompoundTag();root.put("data",save(new CompoundTag()));
        root.putInt("DataVersion",net.minecraft.SharedConstants.getCurrentVersion().getDataVersion().getVersion());
        var target=file.toPath().toAbsolutePath();java.nio.file.Path temp=null;
        try{
            java.nio.file.Files.createDirectories(target.getParent());
            temp=java.nio.file.Files.createTempFile(target.getParent(),ID,".tmp");
            net.minecraft.nbt.NbtIo.writeCompressed(root,temp.toFile());
            try(var channel=java.nio.channels.FileChannel.open(temp,java.nio.file.StandardOpenOption.WRITE)){channel.force(true);}
            java.nio.file.Files.move(temp,target,java.nio.file.StandardCopyOption.ATOMIC_MOVE,java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            durableInventory=java.util.Set.copyOf(inventoryReceipts.keySet());setDirty(false);
        }catch(java.io.IOException ex){com.mojang.logging.LogUtils.getLogger().error("IED durable checkpoint save failed",ex);}
        finally{if(temp!=null)try{java.nio.file.Files.deleteIfExists(temp);}catch(java.io.IOException ignored){}}
    }
    @Override public void close(){
        finishPending(true);
        try{
            if(cableOwner!=null)cableOwner.close();cableOwner=null;
            if(deviceViews!=null)deviceViews.close();deviceViews=null;
            if(data!=null){var old=data;data=null;old.close();}
        }finally{if(tickWorker!=null){tickWorker.close();tickWorker=null;}}
    }
}

