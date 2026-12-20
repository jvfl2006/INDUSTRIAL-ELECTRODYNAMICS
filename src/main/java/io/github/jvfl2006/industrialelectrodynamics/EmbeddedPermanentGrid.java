package io.github.jvfl2006.industrialelectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.WindingGeometry;

import io.github.jvfl2006.industrialelectrodynamics.solverlab.*;
import java.util.*;
import java.util.concurrent.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.RemoteCableThermal;
import io.github.jvfl2006.industrialelectrodynamics.physics.SignalSampler;
import io.github.jvfl2006.industrialelectrodynamics.visual.CableVisual;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * Dimension-local logical electrical ownership. No Level, chunk, BlockEntity or PG
 * reference. Residency is diagnostic only. Only explicit topology transactions can
 * create/remove branches. All operations are confined to the creating server thread.
 * Experimental: not registered as a world ticker and never shares live PG state.
 */
final class EmbeddedPermanentGrid implements AutoCloseable {
    static final int SCHEMA=1;
    record Terminal(UUID device,int index) {
        Terminal {Objects.requireNonNull(device);if(index<0)throw new IllegalArgumentException("negative terminal");}
    }
    record Device(UUID id,long position,String type,CompoundTag state) {
        Device {
            Objects.requireNonNull(id);Objects.requireNonNull(type);
            state=Objects.requireNonNull(state).copy();
        }
        @Override public CompoundTag state(){return state.copy();}
    }
    record Cable(UUID id,Terminal a,Terminal b,double resistance) {
        Cable {
            Objects.requireNonNull(id);Objects.requireNonNull(a);Objects.requireNonNull(b);
            if(a.equals(b)||!Double.isFinite(resistance)||resistance<=0)
                throw new IllegalArgumentException("invalid cable");
        }
    }
    record Status(int devices,int cables,int islands,int residentViews,long solvedTicks,boolean faulted){}
    private static final class Island {
        final ElectricalNetwork network=new ElectricalNetwork(true,true);
        final EmbeddedTransientEffects effects=new EmbeddedTransientEffects(network);
        final NativeVoltageSweep voltageSweep=new NativeVoltageSweep();
        final Map<UUID,EmbeddedDM300Session> instruments=new LinkedHashMap<>();
        void closeInstruments(){for(var s:instruments.values())s.close();instruments.clear();}
        final LinkedHashMap<UUID,Device> specs=new LinkedHashMap<>();
        final LinkedHashMap<UUID,Cable> cables=new LinkedHashMap<>();
        final LinkedHashMap<UUID,EmbeddedPersistentGridDevice> models=new LinkedHashMap<>();
        final Map<Terminal,IElectricNode> nodes=new HashMap<>();
        final Map<UUID,ElectricWire> branches=new HashMap<>();
        final Map<UUID,EmbeddedCableDynamics> reactiveCables=new HashMap<>();
        final List<EmbeddedLightningPulseWire> lightning=new ArrayList<>();
        List<NativeEarthTopology.Contact> meshContacts=List.of(),metalContacts=List.of();
        boolean sampled;
        int retrySteps,stableTicks;
        long numericalNanos;
        void clearLightning(){if(lightning.isEmpty())return;for(var w:lightning)if(w.getNetwork()!=null)w.remove();lightning.clear();network.setDirty();}
        volatile boolean retiredNumerical;
        void close(){if(!retiredNumerical)closeResources();}
        void closeResources(){closeInstruments();effects.close();clearLightning();network.cleanup();}
    }
    private record DriveSample(double rpm,double inertia,double field,double resistance,Map<UUID,Double> excitation){}
    private Map<UUID,double[]> acceptedFieldWaveforms=Map.of();
    private final Map<UUID,DriveSample> driveSamples=new HashMap<>();
    private final Thread coordinator=Thread.currentThread();
    private volatile Thread owner=coordinator;
    // Production grids transfer once to the permanent owner. Standalone
    // fixtures remain confined to their constructing thread.
    private volatile NativeAuthorityTickWorker authorityWorker;
    private static final ThreadLocal<IdentityHashMap<EmbeddedPermanentGrid,Runnable>> COORDINATOR_BARRIERS=new ThreadLocal<>();
    void installCoordinatorBarrier(Runnable barrier){
        if(Thread.currentThread()!=coordinator)throw new IllegalStateException("grid coordinator required");
        var barriers=COORDINATOR_BARRIERS.get();
        if(barrier==null){
            if(barriers!=null){barriers.remove(this);if(barriers.isEmpty())COORDINATOR_BARRIERS.remove();}
        }else{
            if(barriers==null){barriers=new IdentityHashMap<>();COORDINATOR_BARRIERS.set(barriers);}
            barriers.put(this,barrier);
        }
    }
    void activateOwner(NativeAuthorityTickWorker worker){
        if(Thread.currentThread()!=coordinator||owner!=coordinator||authorityWorker!=null||closed)
            throw new IllegalStateException("invalid authority activation");
        authorityWorker=Objects.requireNonNull(worker);
        owner=null;
        worker.adopt(this);
    }
    void adoptOwner(NativeAuthorityTickWorker worker){
        if(Thread.currentThread()==coordinator||owner!=null||authorityWorker!=worker)throw new IllegalStateException("invalid authority adoption");
        owner=Thread.currentThread();
        captureCheckpoint();
    }
    boolean permanentlyOwned(){return authorityWorker!=null;}
    void invalidateAcceptedProjection(){
        if(Thread.currentThread()!=coordinator)throw new IllegalStateException("grid coordinator required");
        readProjection=null;
    }
    private boolean dispatchFromCoordinator(){return authorityWorker!=null&&Thread.currentThread()==coordinator;}
    private void beforeOwnerAccess(){
        var barriers=COORDINATOR_BARRIERS.get();
        if(barriers!=null){var barrier=barriers.get(this);if(barrier!=null)barrier.run();}
    }
    private <T> T ownerRead(java.util.function.Supplier<T> operation){
        beforeOwnerAccess();return authorityWorker.call(operation);
    }
    private void ownerCommand(Runnable operation,boolean invalidates){
        beforeOwnerAccess();
        if(invalidates)readProjection=null;
        authorityWorker.call(()->{operation.run();return null;});
    }
    private <T> T ownerMutation(java.util.function.Supplier<T> operation){
        beforeOwnerAccess();readProjection=null;return authorityWorker.call(operation);
    }
    // Explicit edit boundary: only transactional player/world mutations
    // need the exact accepted topology, not read-only view acquisition.
    void awaitEditBoundary(){if(dispatchFromCoordinator())beforeOwnerAccess();}
    void ownedTick(long tick,int substeps,boolean heat){
        check();tick(tick,substeps,heat);
        if(!activeIslandsConvergedLastTick())throw new IllegalStateException("native island did not converge: "+unconvergedIslands());
    }
    record WorldSolveFrame(List<PhysicalCableSnapshot> physical,EmbeddedTransientEffects.Frame effects,
            List<NativeWorldConductors.PositionedEffect> devices,Map<UUID,Device> specs,Set<UUID> suspended){
        WorldSolveFrame{physical=List.copyOf(physical);devices=List.copyOf(devices);specs=Map.copyOf(specs);suspended=Set.copyOf(suspended);}
    }
    WorldSolveFrame captureWorldSolve(){
        if(dispatchFromCoordinator())return ownerRead(this::captureWorldSolve);
        check();var physical=new ArrayList<PhysicalCableSnapshot>();
        for(var id:physicalCableIds())physicalCable(id).ifPresent(physical::add);
        var positioned=new ArrayList<NativeWorldConductors.PositionedEffect>();
        for(var effect:drainDeviceEffects()){
            var d=devices.get(effect.device());if(d!=null)positioned.add(new NativeWorldConductors.PositionedEffect(d.position(),effect));
        }
        var blocked=new HashSet<UUID>();for(var id:devices.keySet())if(suspended(id))blocked.add(id);
        return new WorldSolveFrame(physical,drainEffects(),positioned,devices,blocked);
    }
    // The authority owner retains topology ownership; isolated numerical workspaces
    // can be temporarily transferred to the bounded numerical pool.
    private final int workerLimit;
    static final int NUMERICAL_RETIRE_RESERVE=4;
    private static final long NUMERICAL_TIMEOUT=TimeUnit.MILLISECONDS.toNanos(200);
    private static final class NumericalBudget {
        final java.util.concurrent.atomic.AtomicInteger retired=new java.util.concurrent.atomic.AtomicInteger();
        final Set<NumericalInput> held=ConcurrentHashMap.newKeySet();
        // Interrupt only a revoked task that still owns its thread. A reused pool
        // thread must never receive a cancellation intended for an older task.
        void relievePressure(){
            if(retired.get()>=NUMERICAL_RETIRE_RESERVE)
                for(var task:held)task.requestExit();
        }
        boolean overlaps(NumericalInput next){
            if(retired.get()<NUMERICAL_RETIRE_RESERVE||Math.floorMod(next.frame.tick(),40)==0)return false;
            for(var task:held)if(!Collections.disjoint(task.before.keySet(),next.before.keySet()))return true;
            return false;
        }
    }
    void releaseRetiredWorkers(){numericalBudget.relievePressure();}
    private volatile NumericalBudget numericalBudget=new NumericalBudget();
    int retiredNumericalCount(){return numericalBudget.retired.get();}
    void inheritNumericalBudget(EmbeddedPermanentGrid previous){if(authorityWorker!=null)throw new IllegalStateException("active replacement");numericalBudget=previous.numericalBudget;}
    private ThreadPoolExecutor numericalWorkers;
    EmbeddedPermanentGrid(){this(Math.max(1,Integer.getInteger("ied.ase.workers",Math.min(4,Math.max(1,Runtime.getRuntime().availableProcessors()-2)))));}
    EmbeddedPermanentGrid(int workers){workerLimit=Math.max(0,Math.min(6,workers));}
    private ThreadPoolExecutor numericalWorkers(){
        if(numericalWorkers==null){
            int capacity=workerLimit+NUMERICAL_RETIRE_RESERVE;
            numericalWorkers=new ThreadPoolExecutor(capacity,capacity,1,TimeUnit.SECONDS,
                    new ArrayBlockingQueue<>(Math.max(1,workerLimit)),task->{
                var thread=new Thread(task,"IED-island-worker");
                thread.setDaemon(true);return thread;
            });
            numericalWorkers.allowCoreThreadTimeOut(true);
        }
        return numericalWorkers;
    }
    private LinkedHashMap<UUID,Device> devices=new LinkedHashMap<>();
    private LinkedHashMap<UUID,Cable> cables=new LinkedHashMap<>();
    private List<Island> islands=List.of();
    private Map<UUID,Island> byDevice=Map.of();
    private Map<Long,UUID> byPosition=Map.of();
    // Transient physical world links never enter device/cable checkpoints.
    private List<NativeEarthTopology.Contact> worldMetal=List.of();
    private Map<UUID,List<Terminal>> worldContacts=Map.of(),worldInstruments=Map.of();
    private static final Comparator<Terminal> TERMINAL_ORDER=Comparator.comparing(Terminal::device).thenComparingInt(Terminal::index);
    private static List<Terminal> orderedTerminals(Collection<Terminal> input){return input.stream().distinct().sorted(TERMINAL_ORDER).toList();}
    private static boolean validTransient(Map<UUID,Device> ds,Terminal t){
        var d=ds.get(t.device());return d!=null&&t.index()>=0&&t.index()<EmbeddedPersistentGridDevice.terminals(d.type());
    }
    private static Map<UUID,List<Terminal>> validGroups(Map<UUID,Device> ds,Map<UUID,List<Terminal>> groups){
        var out=new LinkedHashMap<UUID,List<Terminal>>();
        for(var e:groups.entrySet())if(e.getValue().stream().allMatch(t->validTransient(ds,t)))out.put(e.getKey(),e.getValue());
        return Map.copyOf(out);
    }
    private void worldTopology(List<NativeEarthTopology.Contact> metal,Map<UUID,List<Terminal>> contacts,Map<UUID,List<Terminal>> instruments){
        editable();
        if(worldMetal.equals(metal)&&worldContacts.equals(contacts)&&worldInstruments.equals(instruments))return;
        var oldMetal=worldMetal;var oldContacts=worldContacts;var oldInstruments=worldInstruments;
        worldMetal=List.copyOf(metal);worldContacts=Map.copyOf(contacts);worldInstruments=Map.copyOf(instruments);
        try{replace(new LinkedHashMap<>(devices),new LinkedHashMap<>(cables),null,true);}
        catch(RuntimeException|LinkageError ex){worldMetal=oldMetal;worldContacts=oldContacts;worldInstruments=oldInstruments;throw ex;}
    }
    void setWorldConnections(Collection<NativeEarthTopology.Contact> metal,Map<UUID,List<Terminal>> groups){
        if(dispatchFromCoordinator()){var copy=new LinkedHashMap<UUID,List<Terminal>>();groups.forEach((id,ports)->copy.put(id,List.copyOf(ports)));var links=List.copyOf(metal);var p=readProjection;if(p!=null&&p.metal().equals(links)&&p.contacts().equals(copy))return;ownerCommand(()->setWorldConnections(links,Map.copyOf(copy)),true);return;}
        editable();if(metal.size()>1024||groups.size()>256)throw new IllegalArgumentException("transient world capacity");
        var links=new ArrayList<NativeEarthTopology.Contact>();
        for(var link:metal){
            validateTerminal(devices,link.a());validateTerminal(devices,link.b());
            if(link.a().equals(link.b()))continue;
            links.add(TERMINAL_ORDER.compare(link.a(),link.b())<0?link:new NativeEarthTopology.Contact(link.b(),link.a()));
        }
        var next=links.stream().distinct().sorted(Comparator.comparing(NativeEarthTopology.Contact::a,TERMINAL_ORDER).thenComparing(NativeEarthTopology.Contact::b,TERMINAL_ORDER)).toList();
        var contacts=new LinkedHashMap<UUID,List<Terminal>>();
        for(var e:groups.entrySet()){
            var terms=orderedTerminals(e.getValue());if(terms.size()>8)throw new IllegalArgumentException("too many contact ports");
            for(var t:terms)validateTerminal(devices,t);
            if(terms.size()>1)contacts.put(e.getKey(),terms);
        }
        worldTopology(next,contacts,worldInstruments);
    }
    /** World sampling produces immutable topology inputs. Rebuilds occur on the
     * electrical owner before the next interval, not in the dimension tick. */
    boolean stageWorldConnections(Collection<NativeEarthTopology.Contact> metal,Map<UUID,List<Terminal>> groups){
        if(metal.size()>1024||groups.size()>256)throw new IllegalArgumentException("transient world capacity");
        var links=metal.stream().filter(l->!l.a().equals(l.b()))
            .map(l->TERMINAL_ORDER.compare(l.a(),l.b())<0?l:new NativeEarthTopology.Contact(l.b(),l.a()))
            .distinct().sorted(Comparator.comparing(NativeEarthTopology.Contact::a,TERMINAL_ORDER).thenComparing(NativeEarthTopology.Contact::b,TERMINAL_ORDER)).toList();
        var normalized=new LinkedHashMap<UUID,List<Terminal>>();
        groups.forEach((id,ports)->{var terms=orderedTerminals(ports);if(terms.size()>8)throw new IllegalArgumentException("too many contact ports");if(terms.size()>1)normalized.put(id,terms);});
        var detached=Map.copyOf(normalized);
        if(dispatchFromCoordinator()){
            var p=readProjection;
            if(p!=null&&p.metal().equals(links)&&p.contacts().equals(detached))return false;
            authorityWorker.stage(()->setWorldConnections(links,detached));return true;
        }
        boolean changed=!worldMetal.equals(links)||!worldContacts.equals(detached);
        setWorldConnections(links,detached);return changed;
    }
    void stageWorldContact(EmbeddedTransientEffects.ContactSpec spec){
        Runnable apply=()->{
            var first=spec.ports().get(0);
            if(!spec.ports().stream().allMatch(t->validTransient(devices,t)&&effectConnected(first,t))||spec.soil()>0&&!effectGrounded(first)){
                removeContactEffect(spec.entity());return;
            }
            contactEffect(spec);
        };
        if(dispatchFromCoordinator())authorityWorker.stage(apply);else apply.run();
    }
    void setWorldInstrument(UUID id,Collection<Terminal> terminals){
        if(dispatchFromCoordinator()){var detached_terminals=List.copyOf(terminals);ownerCommand(()->setWorldInstrument(id,detached_terminals),true);return;}
        editable();var next=new LinkedHashMap<>(worldInstruments);var terms=orderedTerminals(terminals);
        if(terms.size()>2)throw new IllegalArgumentException("too many probe ports");
        for(var t:terms)validateTerminal(devices,t);
        if(terms.size()>1)next.put(id,terms);else next.remove(id);
        if(next.size()>128)throw new IllegalArgumentException("instrument capacity");
        worldTopology(worldMetal,worldContacts,next);
    }
    int worldMetalContactCount(){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return p.metalCount();return ownerRead(()->worldMetalContactCount());}check();return islands.stream().mapToInt(i->i.metalContacts.size()).sum();}
    private Map<UUID,List<UUID>> cableIdsByDevice=Map.of();
    private Map<UUID,Device> publishedSpecs=Map.of();
    private Map<UUID,Cable> publishedCableSpecs=Map.of();
    private Object publishedDeviceSource,publishedCableSource,publishedGroupSource;
    private Map<UUID,Integer> publishedGroups=Map.of(),publishedTurns=Map.of();
    private long cableRevision,publishedCableRevision=-1;
    private Map<UUID,Device> stableSpecs(){
        if(publishedDeviceSource!=devices){publishedDeviceSource=devices;publishedSpecs=Collections.unmodifiableMap(new LinkedHashMap<>(devices));}
        return publishedSpecs;
    }
    private Map<UUID,Cable> stableCables(){
        if(publishedCableSource!=cables||publishedCableRevision!=cableRevision){
            publishedCableSource=cables;publishedCableRevision=cableRevision;publishedCableSpecs=Map.copyOf(cables);
        }
        return publishedCableSpecs;
    }
    record CableSample(double amps,double resistance,long tick){}
    private final Map<UUID,CableSample> lastCableSamples=new HashMap<>();
    private final Map<UUID,RemoteCableThermal.State> thermal=new HashMap<>();
    private double retiredCableReactiveJ;
    private final Map<UUID,CableVisual> geometry=new HashMap<>();
    private final Map<UUID,Object> cableLifetimes=new HashMap<>();
    private final Map<UUID,CableSavedState> installations=new HashMap<>();
    // Passive measurements use actual solver substeps, not the 20 Hz game clock.
    record CableReading(io.github.jvfl2006.industrialelectrodynamics.physics.MeasurementWindow.Reading values,
                        double frequency,long tick){}
    private static final class CableMeter {
        final SignalSampler sampler=new SignalSampler(true);
        CableReading reading;
        void reset(){sampler.reset();reading=null;}
    }
    private final Map<UUID,CableMeter> meters=new HashMap<>();
    void connectInstrument(UUID id,EmbeddedDM300Session.Spec spec){
        if(dispatchFromCoordinator()){ownerCommand(()->connectInstrument(id,spec),true);return;}
        editable();Objects.requireNonNull(id);Objects.requireNonNull(spec);
        Island island=null;IElectricNode a=null,b=null,clampNode=null;AbstractElectricWire clamp=null;
        if(spec.mode().probes){
            island=effectIsland(spec.red());
            if(effectIsland(spec.black())!=island)throw new IllegalArgumentException("cross-island probe unsupported");
            a=island.nodes.get(spec.red());b=island.nodes.get(spec.black());
        }
        if(spec.mode().clamp){
            var c=cables.get(spec.clamp());if(c==null)throw new IllegalArgumentException("unknown clamp cable");
            var owner=byDevice.get(c.a().device());if(island!=null&&owner!=island)throw new IllegalArgumentException("clamp and probes in different islands");
            island=owner;clamp=owner.branches.get(c.id());clampNode=owner.nodes.get(c.a());
        }
        var existing=island.instruments.get(id);if(existing!=null&&existing.spec.equals(spec))return;
        int count=0;boolean found=false;for(var i:islands){count+=i.instruments.size();found|=i.instruments.containsKey(id);}
        if(!found&&count>=128)throw new IllegalStateException("instrument capacity");
        var next=new EmbeddedDM300Session(spec,island.network,a,b,clamp,clampNode);
        disconnectInstrument(id);island.instruments.put(id,next);island.sampled=false;
    }
    void disconnectInstrument(UUID id){
        if(dispatchFromCoordinator()){ownerCommand(()->disconnectInstrument(id),true);return;}
        editable();for(var island:islands){var old=island.instruments.remove(id);if(old!=null){old.close();island.sampled=false;}}
    }
    void stageInstrument(UUID id,EmbeddedDM300Session.Spec spec){
        Runnable apply=()->{
            try{
                setWorldInstrument(id,spec.mode().probes?List.of(spec.red(),spec.black()):List.of());
                connectInstrument(id,spec);
            }catch(IllegalArgumentException|NoSuchElementException ex){
                disconnectInstrument(id);setWorldInstrument(id,List.of());
            }
        };
        if(dispatchFromCoordinator())authorityWorker.stage(apply);else apply.run();
    }
    void stageInstrumentRelease(UUID id){
        Runnable apply=()->{disconnectInstrument(id);setWorldInstrument(id,List.of());};
        if(dispatchFromCoordinator())authorityWorker.stage(apply);else apply.run();
    }
    Optional<CompoundTag> readInstrument(UUID id){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return Optional.ofNullable(p.instrumentReadings().get(id)).map(CompoundTag::copy);return ownerRead(()->readInstrument(id));}
        check();if(faulted)return Optional.empty();
        for(var i:islands){var s=i.instruments.get(id);if(s!=null)return Optional.of(s.read(lastTick));}
        return Optional.empty();
    }
    void monitorCable(UUID id){
        if(dispatchFromCoordinator()){if(cableSpec(id).isEmpty())throw new IllegalArgumentException("unknown cable");authorityWorker.stage(()->{if(cables.containsKey(id)&&(meters.size()<32||meters.containsKey(id)))monitorCable(id);});return;}
        editable();if(!cables.containsKey(id))throw new IllegalArgumentException("unknown cable");
        if(meters.size()>=32&&!meters.containsKey(id))throw new IllegalStateException("maximum 32 meters");
        meters.computeIfAbsent(id,k->new CableMeter());
    }
    void stopMonitor(UUID id){
        if(dispatchFromCoordinator()){authorityWorker.stage(()->stopMonitor(id));return;}check();meters.remove(id);}
    Optional<CableReading> meterReading(UUID id){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return Optional.ofNullable(p.meterReadings().get(id));return ownerRead(()->meterReading(id));}
        check();var m=meters.get(id);
        return faulted||m==null?Optional.empty():Optional.ofNullable(m.reading);
    }
    private record MeterBinding(CableMeter meter,ElectricWire wire){}
    private static final class MeterSamples {
        final ElectricWire wire;
        final double[] samples;
        MeterSamples(ElectricWire wire,int steps){this.wire=wire;samples=new double[steps*3];}
        void take(int step,ElectricalNetwork n){
            if(!n.isConverged())return;
            int k=step*3;
            samples[k]=wire.potentialDifference();samples[k+1]=wire.current();samples[k+2]=n.getDeltaTime();
        }
        void accept(CableMeter meter,long tick){
            for(int k=0;k<samples.length;k+=3){
                double v=samples[k],i=samples[k+1],dt=samples[k+2];
                if(!Double.isFinite(v*v)||!Double.isFinite(i*i)||!Double.isFinite(v*i)||!Double.isFinite(dt)||dt<=0){
                    meter.reset();continue;
                }
                var reading=meter.sampler.add(v,i,dt);
                if(reading!=null)meter.reading=new CableReading(reading.reading(),reading.frequency(),tick);
            }
        }
    }
    private final Set<UUID> resident=new HashSet<>();
    private long lastTick=Long.MIN_VALUE,solvedTicks;
    private volatile ElectricalTimeline timeline;
    boolean timelineActive(){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return p.timelineActive();return timeline!=null&&ownerRead(()->timelineActive());}check();return timeline!=null&&!timeline.closed();}
    void startTimeline(ElectricalTimeline recorder){
        if(dispatchFromCoordinator()){ownerCommand(()->startTimeline(recorder),false);return;}
        check();if(timelineActive())throw new IllegalStateException("Timeline already active");
        timeline=recorder;
    }
    private void traceLine(String line){if(timelineActive())timeline.line(line);}
    void traceMechanical(String line){
        if(dispatchFromCoordinator()){authorityWorker.stage(()->traceMechanical(line));return;}traceLine("MECHANICAL "+line);}
    private static void traceStep(Island island,List<UUID> ids,long tick,int attempt,int sub,TraceBuffer log){
        try{
            var n=island.network;
            String prefix="S "+tick+" "+island.specs.keySet().iterator().next()+" "+attempt+" "+sub+" "+n.getDeltaTime()+" "+n.lastSolveValid()+" "+n.isConverged()+" "+n.lastSolveResidual()+" "+n.lastSolveIterations();
            if(!n.lastSolveValid()||!n.isConverged()){log.add(prefix+" INVALID_OR_WARMUP");return;}
            var branches=new StringBuilder();
            for(var cable:island.cables.values()){
                var wire=island.branches.get(cable.id());if(wire==null)continue;
                branches.append(" cable={id=").append(cable.id()).append(",a=").append(cable.a()).append(",b=").append(cable.b())
                    .append(",R_ohm=").append(cable.resistance()).append(",I_A=").append(wire.current());
                var line=island.reactiveCables.get(cable.id());if(line!=null)branches.append(line.diagnostic());branches.append("}");
            }
            if(!island.effects.empty())branches.append(island.effects.timelineDiagnostic());
            if(!branches.isEmpty())log.add("BRANCHES "+prefix.substring(2)+" |"+branches);
            for(var id:ids){
                var m=island.models.get(id);var d=island.specs.get(id);
                if(m==null||d==null)continue;
                String sample=m instanceof EmbeddedAcGenerator ac?ac.timelineSample():m instanceof EmbeddedSupervisorDevice supervisor?supervisor.timelineSample():null;
                if(sample!=null)log.add(prefix+" "+id+" "+d.type()+" "+net.minecraft.core.BlockPos.of(d.position()).toShortString()+" | "+sample);
            }
        }catch(RuntimeException ex){log.error="PARTIAL: observer exception "+ex;}
    }
    private static final class TraceBuffer {
        final List<String> lines=new ArrayList<>();
        int remaining=1<<20;
        String error;
        void add(String line){
            if(error!=null)return;
            if(line.length()>remaining){error="PARTIAL: island trace buffer limit";return;}
            remaining-=line.length();lines.add(line);
        }
    }
    private void publishTrace(TraceBuffer trace){
        if(trace==null||!timelineActive())return;
        for(var line:trace.lines)traceLine(line);
        if(trace.error!=null&&timelineActive())timeline.finish(trace.error);
    }
    private List<UUID> traceDevices(Island island){
        if(!timelineActive()||island.cables.isEmpty())return List.of();
        return island.models.entrySet().stream().filter(e->e.getValue() instanceof EmbeddedAcGenerator||e.getValue() instanceof EmbeddedSupervisorDevice).map(Map.Entry::getKey).toList();
    }

    record DeviceEffect(UUID device,int terminal,double arcJ,double coronaJ,boolean flash,int solvedMotion){}
    private List<DeviceEffect> deviceEffects=List.of();
    private final Set<Terminal> effectMonitors=new LinkedHashSet<>();
    private boolean closed,faulted;
    private int convergedIslandsLastTick,validIslandsLastTick,evaluatedIslandPopulationLastTick;
    private boolean activeIslandsValidatedLastTick;
    // Session-local counters for diagnostics; never persisted or used to
    // change the numerical model, limits, or simulation clock.
    record TickWorkload(long tick,long nanos,int islands,int attemptedIslands,long attemptedSubsteps,int meters,int watched,
                        long solves,long factorizations,long cacheHits,long residualEvaluations,long activeRescues,long refinedDirections,long stationaryReuses,long linearResponseReuses,
                        int parallelIslands,long workerNanos,long idleMicrosteps){}
    private record SolverWork(long solves,long factorizations,long cacheHits,long residuals,long rescues,long refinements,long stationaryReuses,long linearResponseReuses){
        static SolverWork capture(Island island){
            var n=island.network;var m=n.matrixWork();var r=n.nonlinearWork();var f=n.refinementWork();
            return new SolverWork(m==null?0:m.solves(),m==null?0:m.factorizations(),m==null?0:m.cacheHits(),
                r==null?0:r.residualEvaluations(),r==null?0:r.attempts(),f==null?0:f.accepted(),n.stationaryReuses(),n.linearResponseReuses());
        }
        SolverWork minus(SolverWork start){return new SolverWork(solves-start.solves,factorizations-start.factorizations,
            cacheHits-start.cacheHits,residuals-start.residuals,rescues-start.rescues,refinements-start.refinements,stationaryReuses-start.stationaryReuses,linearResponseReuses-start.linearResponseReuses);}
        SolverWork plus(SolverWork other){return new SolverWork(solves+other.solves,factorizations+other.factorizations,
            cacheHits+other.cacheHits,residuals+other.residuals,rescues+other.rescues,refinements+other.refinements,stationaryReuses+other.stationaryReuses,linearResponseReuses+other.linearResponseReuses);}
        static final SolverWork ZERO=new SolverWork(0,0,0,0,0,0,0,0);
    }
    private TickWorkload lastWorkload;
    TickWorkload lastWorkload(){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return p.workload();return ownerRead(()->lastWorkload());}check();return lastWorkload;}
    // Numerical suspension is distinct from world-integrity quarantine.
    // Device identities, not ephemeral island indices, survive graph rebuilds.
    private final Set<UUID> suspendedDevices=new LinkedHashSet<>();
    // Historical diagnostics travel with the durable suspension, never live samples.
    private final Map<UUID,Double> committedGeneratorReactions=new HashMap<>();
    private final Map<UUID,io.github.jvfl2006.industrialelectrodynamics.api.DeviceReadAccess.NumericalDiagnostic> numericalDiagnostics=new HashMap<>();
    Optional<io.github.jvfl2006.industrialelectrodynamics.api.DeviceReadAccess.NumericalDiagnostic> numericalDiagnostic(UUID device){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return Optional.ofNullable(p.diagnostics().get(device));return ownerRead(()->numericalDiagnostic(device));}
        check();if(!suspended(device))return Optional.empty();
        var i=byDevice.get(device);var known=numericalDiagnostics.get(device);
        if(known!=null)return Optional.of(known);
        for(var member:i.specs.keySet()){
            known=numericalDiagnostics.get(member);if(known!=null)return Optional.of(known);
        }
        return Optional.of(new io.github.jvfl2006.industrialelectrodynamics.api.DeviceReadAccess.NumericalDiagnostic(
            device,"restored_or_manual_suspension",-1,-1,-1,-1,OptionalDouble.empty(),diagnosticEquipment(i),"automatic_retry"));
    }
    private List<String> diagnosticEquipment(Island i){
        return i.specs.values().stream().limit(8)
            .map(d->d.type()+"@"+net.minecraft.core.BlockPos.of(d.position()).toShortString()).toList();
    }
    boolean suspended(UUID device){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return p.suspended().contains(device);return ownerRead(()->suspended(device));}check();var i=byDevice.get(device);return i!=null&&i.specs.keySet().stream().anyMatch(suspendedDevices::contains);}
    int suspendedIslandCount(){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return p.suspendedIslands();return ownerRead(()->suspendedIslandCount());}check();return (int)islands.stream().filter(i->i.specs.keySet().stream().anyMatch(suspendedDevices::contains)).count();}
    /** Validation concerns the islands actually evaluated this tick. Protection may
     * split the topology afterwards; new islands remain unsampled until next tick. */
    boolean activeIslandsConvergedLastTick(){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return p.activeConverged();return ownerRead(()->activeIslandsConvergedLastTick());}check();return solvedTicks>0&&!faulted&&activeIslandsValidatedLastTick;}
    void suspendIsland(UUID device){
        if(dispatchFromCoordinator()){ownerCommand(()->suspendIsland(device),true);return;}
        editable();var i=byDevice.get(device);if(i==null)throw new IllegalArgumentException("unknown device");
        suspendedDevices.addAll(i.specs.keySet());
        i.sampled=false;i.voltageSweep.clear();i.closeInstruments();i.effects.close();i.clearLightning();
        for(var id:i.cables.keySet()){lastCableSamples.remove(id);var meter=meters.get(id);if(meter!=null)meter.reset();}
    }
    int resumeSuspended(){
        if(dispatchFromCoordinator()){return ownerMutation(()->resumeSuspended());}
        editable();int count=suspendedIslandCount();
        if(count==0)return 0;
        for(var i:islands)if(i.specs.keySet().stream().anyMatch(suspendedDevices::contains)){i.network.warmUp(1);i.sampled=false;}
        suspendedDevices.clear();numericalDiagnostics.clear();return count;
    }
    String unconvergedIslands(){
        if(dispatchFromCoordinator()){return ownerRead(()->unconvergedIslands());}
        check();return islands.stream().filter(i->!i.sampled).limit(3).map(i->{
            var devices=i.specs.values().stream().filter(s->!NativeCableJunction.TYPE.equals(s.type())).limit(8)
                .map(s->s.type()+"@"+net.minecraft.core.BlockPos.of(s.position()).toShortString()).toList();
            return "devices="+i.specs.size()+", cables="+i.cables.size()+" "+devices;
        }).collect(java.util.stream.Collectors.joining("; "));
    }
    /** Strict result for the evaluated population, not the graph after protection edits. */
    boolean allIslandsConvergedLastTick(){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return p.allConverged();return ownerRead(()->allIslandsConvergedLastTick());}check();return activeIslandsConvergedLastTick()&&convergedIslandsLastTick==evaluatedIslandPopulationLastTick;}
    private EmbeddedTransientEffects.Frame effectFrame=new EmbeddedTransientEffects.Frame(List.of(),List.of());

    private void check(){
        if(Thread.currentThread()!=owner)throw new IllegalStateException("wrong grid thread");
        if(closed)throw new IllegalStateException("grid closed");
    }
    private void editable(){check();if(faulted)throw new IllegalStateException("grid faulted; restore from a verified checkpoint");}
    Status status(){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return p.status();return ownerRead(()->status());}check();return new Status(devices.size(),cables.size(),islands.size(),resident.size(),solvedTicks,faulted);}
    /** Read-only full diagnostic of the authoritative graph; no solve, reset or chunk load. */
    String diagnosticReport(){
        if(dispatchFromCoordinator()){return ownerRead(()->diagnosticReport());}
        check();
        var out=new StringBuilder();
        out.append("GRID ").append(status()).append("\nWORKLOAD ").append(lastWorkload)
            .append("\nSUSPENDED ISLANDS ").append(suspendedIslandCount()).append("\n");
        int index=0;
        for(var island:islands){
            out.append("\nISLAND ").append(++index).append(" devices=").append(island.specs.size())
                .append(" cables=").append(island.cables.size()).append(" sampled=").append(island.sampled)
                .append(" grounded=").append(physicallyGrounded(island))
                .append(" dt=").append(island.network.getDeltaTime())
                .append(" converged=").append(island.network.isConverged())
                .append(" residual=").append(island.network.lastSolveResidual())
                .append(" iterations=").append(island.network.lastSolveIterations()).append("\n");
            out.append("EARTH MESH CONTACTS ").append(island.meshContacts).append("\nMETAL CONTACTS ").append(island.metalContacts).append("\n");
            for(var d:island.specs.values()){
                boolean suspended=suspended(d.id());
                out.append("DEVICE ").append(d.type()).append(" @ ").append(net.minecraft.core.BlockPos.of(d.position()).toShortString())
                    .append(" id=").append(d.id()).append(" resident=").append(resident.contains(d.id()))
                    .append(" suspended=").append(suspended).append("\n");
                try{
                    if(suspended)out.append("NUMERICAL ").append(numericalDiagnostic(d.id())).append("\n");
                    if(!faulted&&!suspended){
                        var model=island.models.get(d.id());
                        var panel=model instanceof EmbeddedPersistentGridSeriesDevice series?series.livePanel():model.apiPanel();
                        out.append("PANEL ").append(panel==null?"unavailable":panel.toString()).append("\n");
                        out.append("OBSERVATION ").append(observeDevice(d.id())).append("\n");
                    }else out.append("LIVE MEASUREMENTS unavailable (suspended/faulted)\n");
                    out.append("CHECKPOINT ").append(d.state()).append("\n");
                }catch(RuntimeException e){out.append("DEVICE DIAGNOSTIC ERROR ").append(e).append("\n");}
            }
            for(var cable:island.cables.values()){
                out.append("CABLE ").append(cable.id()).append(" ").append(cable.a()).append(" -> ").append(cable.b())
                    .append(" R_ohm=").append(cable.resistance());
                try{
                    if(!faulted&&!suspended(cable.a().device())){
                        var current=cableCurrent(cable.id());
                        out.append(" instant_A=").append(current);
                        if(current.isPresent())out.append(" drop_V=").append(current.getAsDouble()*cable.resistance());
                    }
                    cableThermal(cable.id()).ifPresent(h->out.append(" profile=").append(h.profile().id)
                        .append(" length_m=").append(h.length()).append(" temperature_C=").append(h.temperature())
                        .append(" insulationFailed=").append(h.insulationFailed()).append(" conductorFailed=").append(h.conductorFailed()));
                }catch(RuntimeException e){out.append(" diagnostic_error=").append(e);}
                var line=island.reactiveCables.get(cable.id());if(line!=null)out.append(line.diagnostic());
                out.append("\n");
            }
        }
        out.append("\nRETIRED CABLE REACTIVE ENERGY J ").append(retiredCableReactiveJ);
        out.append("\nLATEST CONTACTS ").append(effectFrame.contacts()).append("\nLATEST ARCS ").append(effectFrame.arcs())
            .append("\nLATEST DEVICE EFFECTS ").append(deviceEffects).append("\n");
        return out.toString();
    }

    void viewPresent(UUID device,boolean present){
        if(dispatchFromCoordinator()){authorityWorker.stage(()->viewPresent(device,present));return;}
        check();if(!devices.containsKey(device))throw new IllegalArgumentException("unknown device");
        if(present)resident.add(device);else resident.remove(device);
        // Deliberately no circuit operation, save mutation, or solve here.
    }
    /** Apply a complete topology transaction without rebuilding unaffected islands.
     * Removals are explicit; chunk residency never calls this method.
     * Validate the final graph before publishing it. */
    void editTopology(Collection<UUID> removeDevices, Collection<UUID> removeCables,
                      Collection<Device> addDevices, Collection<Cable> addCables){
        if(dispatchFromCoordinator()){var detached_removeDevices=List.copyOf(removeDevices);var detached_removeCables=List.copyOf(removeCables);var detached_addDevices=List.copyOf(addDevices);var detached_addCables=List.copyOf(addCables);ownerCommand(()->editTopology(detached_removeDevices,detached_removeCables,detached_addDevices,detached_addCables),true);return;}
        editable();
        var ds=new LinkedHashMap<>(devices);
        var cs=new LinkedHashMap<>(cables);
        for(var id:removeCables)
            if(cs.remove(id)==null)throw new IllegalArgumentException("unknown cable "+id);
        for(var id:removeDevices){
            if(ds.remove(id)==null)throw new IllegalArgumentException("unknown device "+id);
            cs.values().removeIf(c->c.a().device().equals(id)||c.b().device().equals(id));
        }
        for(var d:addDevices){
            Objects.requireNonNull(d);
            if(devices.containsKey(d.id())||ds.putIfAbsent(d.id(),d)!=null)
                throw new IllegalArgumentException("device identity reused "+d.id());
        }
        for(var c:addCables){
            Objects.requireNonNull(c);
            if(cables.containsKey(c.id())||cs.putIfAbsent(c.id(),c)!=null)
                throw new IllegalArgumentException("cable identity reused "+c.id());
        }
        invalidateRemovedWindings(ds,removeDevices);
        if(!ds.equals(devices)||!cs.equals(cables))replace(ds,cs);
    }
    Optional<UUID> deviceAt(long position){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return Optional.ofNullable(p.positions().get(position));return ownerRead(()->deviceAt(position));}
        check();
        return Optional.ofNullable(byPosition.get(position));
    }
    List<Cable> incidentCables(UUID device){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return p.adjacent().getOrDefault(device,List.of()).stream().map(p.cables()::get).filter(Objects::nonNull).toList();return ownerRead(()->incidentCables(device));}
        check();
        if(!devices.containsKey(device))throw new IllegalArgumentException("unknown device");
        return cableIdsByDevice.get(device).stream().map(cables::get).toList();
    }
    void putDevice(Device d){
        if(dispatchFromCoordinator()){ownerCommand(()->putDevice(d),true);return;}
        editable();Objects.requireNonNull(d);
        if(devices.containsKey(d.id()))throw new IllegalArgumentException("device identity already present");
        var next=new LinkedHashMap<>(devices);next.put(d.id(),d);replace(next,new LinkedHashMap<>(cables));
    }
    void connect(Cable c){
        if(dispatchFromCoordinator()){ownerCommand(()->connect(c),true);return;}
        editable();Objects.requireNonNull(c);
        if(cables.containsKey(c.id()))throw new IllegalArgumentException("cable identity already present");
        var next=new LinkedHashMap<>(cables);next.put(c.id(),c);replace(new LinkedHashMap<>(devices),next);
    }
    void disconnect(UUID id){
        if(dispatchFromCoordinator()){ownerCommand(()->disconnect(id),true);return;}
        editable();var next=new LinkedHashMap<>(cables);
        if(next.remove(id)==null)throw new IllegalArgumentException("unknown cable");
        replace(new LinkedHashMap<>(devices),next);
    }
    void removeDevice(UUID id){
        if(dispatchFromCoordinator()){ownerCommand(()->removeDevice(id),true);return;}
        editable();var next=new LinkedHashMap<>(devices);
        if(next.remove(id)==null)throw new IllegalArgumentException("unknown device");
        var lines=new LinkedHashMap<>(cables);
        lines.values().removeIf(c->c.a().device().equals(id)||c.b().device().equals(id));
        invalidateRemovedWindings(next,List.of(id));replace(next,lines);
    }
    /** Native placement commits the branch and its physical payload together.
     * The caller must already have validated world permissions and geometry. */
    void connectPhysical(Cable cable,PhysicalCableSnapshot physical){
        if(dispatchFromCoordinator()){ownerCommand(()->connectPhysical(cable,physical),true);return;}
        editable();Objects.requireNonNull(cable);Objects.requireNonNull(physical);
        if(!cable.id().equals(physical.id())||Double.compare(cable.resistance(),physical.resistance())!=0
            ||physical.thermal().conductorFailed()||physical.visual()==null)
            throw new IllegalArgumentException("invalid new physical cable");
        connect(cable);
        // The state was validated by the immutable record before any topology change.
        thermal.put(cable.id(),physical.thermal());
        geometry.put(cable.id(),physical.visual());
    }
    void attachPhysical(PhysicalCableSnapshot physical){
        if(dispatchFromCoordinator()){ownerCommand(()->attachPhysical(physical),true);return;}
        editable();Objects.requireNonNull(physical);var id=physical.id();
        var cable=cables.get(id);
        if(cable==null||Double.compare(cable.resistance(),physical.resistance())!=0)
            throw new IllegalArgumentException("physical state does not match branch");
        attachThermal(id,physical.thermal());
        if(physical.visual()!=null)geometry.put(id,physical.visual());
    }
    List<UUID> physicalCableIds(){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return List.copyOf(p.physical().keySet());return ownerRead(()->physicalCableIds());}check();return List.copyOf(thermal.keySet());}
    List<Device> deviceSpecs(){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return List.copyOf(p.specs().values());return ownerRead(()->deviceSpecs());}check();return List.copyOf(devices.values());}
    Optional<Device> deviceSpec(UUID id){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return Optional.ofNullable(p.specs().get(id));return ownerRead(()->deviceSpec(id));}check();return Optional.ofNullable(devices.get(id));}
    int terminalCount(){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return p.terminals();return ownerRead(()->terminalCount());}check();return devices.values().stream().mapToInt(d->EmbeddedPersistentGridDevice.terminals(d.type())).sum();}
    Object cableLifetime(UUID id){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return p.lifetimes().get(id);return ownerRead(()->cableLifetime(id));}check();return cableLifetimes.get(id);}
    Terminal resolveCableEndpoint(CableSavedState.Endpoint endpoint){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return resolveCableEndpoint(endpoint,p.positions(),p.specs());return ownerRead(()->resolveCableEndpoint(endpoint));}
        check();return resolveCableEndpoint(endpoint,byPosition,devices);
    }
    private static Terminal resolveCableEndpoint(CableSavedState.Endpoint endpoint,Map<Long,UUID> positions,Map<UUID,Device> devices){
        UUID id=endpoint.junction()==null?positions.get(endpoint.pos().asLong()):endpoint.junction();
        var d=devices.get(id);if(d==null)throw new IllegalArgumentException("unknown cable endpoint");
        if(endpoint.junction()!=null&&(!d.type().equals(NativeCableJunction.TYPE)||!NativeCableJunction.endpoint(d).equals(endpoint)))throw new IllegalArgumentException("junction identity mismatch");
        var terminal=new Terminal(id,endpoint.terminal());validateTerminal(devices,terminal);return terminal;
    }
    void splitPhysical(NativeCableSplit plan){
        if(dispatchFromCoordinator()){ownerCommand(()->splitPhysical(plan),true);return;}
        editable();var old=cableView(plan.original.id()).orElseThrow();
        if(!old.equals(plan.original))throw new IllegalArgumentException("stale cable split");
        var edge=cables.get(old.id());var j=plan.junction;NativeCableJunction.point(j);
        if(devices.containsKey(j.id())||cables.containsKey(plan.left.id())||cables.containsKey(plan.right.id())||plan.left.id().equals(plan.right.id()))throw new IllegalArgumentException("split identity reused");
        var middle=new Terminal(j.id(),0);
        var ds=new LinkedHashMap<>(devices);ds.put(j.id(),j);
        var cs=new LinkedHashMap<>(cables);cs.remove(edge.id());
        cs.put(plan.left.id(),new Cable(plan.left.id(),edge.a(),middle,plan.left.physical().resistance()));
        cs.put(plan.right.id(),new Cable(plan.right.id(),middle,edge.b(),plan.right.physical().resistance()));
        // All immutable physical payloads and IDs validated before replace.
        replace(ds,cs);
        for(var view:List.of(plan.left,plan.right)){
            thermal.put(view.id(),view.physical().thermal());geometry.put(view.id(),view.visual());installations.put(view.id(),view.installation());
        }
    }
    /** Replace exactly two series edges at a degree-two ideal junction.
     * Never collapse a branch or disturb another path between the endpoints. */
    void mergePhysical(NativeCableSplit.Merge plan){
        if(dispatchFromCoordinator()){ownerCommand(()->mergePhysical(plan),true);return;}
        editable();
        var first=cableView(plan.first().id()).orElseThrow();var second=cableView(plan.second().id()).orElseThrow();
        if(!first.equals(plan.first())||!second.equals(plan.second()))throw new IllegalArgumentException("stale cable merge");
        var middle=resolveCableEndpoint(plan.junction());
        var incident=incidentCables(middle.device());
        if(incident.size()!=2||incident.stream().anyMatch(c->!c.id().equals(first.id())&&!c.id().equals(second.id())))throw new IllegalArgumentException("merge requires degree-two junction");
        var view=plan.merged();if(cables.containsKey(view.id()))throw new IllegalArgumentException("merge identity reused");
        var a=resolveCableEndpoint(view.installation().a());var b=resolveCableEndpoint(view.installation().b());
        for(var c:incidentCables(a.device()))if(!c.id().equals(first.id())&&!c.id().equals(second.id())&&(c.a().equals(a)&&c.b().equals(b)||c.a().equals(b)&&c.b().equals(a)))throw new IllegalArgumentException("duplicate merged path");
        var ds=new LinkedHashMap<>(devices);var cs=new LinkedHashMap<>(cables);
        cs.remove(first.id());cs.remove(second.id());ds.remove(middle.device());
        cs.put(view.id(),new Cable(view.id(),a,b,view.physical().resistance()));
        replace(ds,cs);
        thermal.put(view.id(),view.physical().thermal());geometry.put(view.id(),view.visual());installations.put(view.id(),view.installation());
    }
    void cutPhysical(NativeCableSplit.SegmentCut plan){
        if(dispatchFromCoordinator()){ownerCommand(()->cutPhysical(plan),true);return;}
        editable();var old=cableView(plan.original().id()).orElseThrow();
        if(!old.equals(plan.original()))throw new IllegalArgumentException("stale cable cut");
        var edge=cables.get(old.id());var ja=plan.leftEnd();var jb=plan.rightEnd();NativeCableJunction.point(ja);NativeCableJunction.point(jb);
        if(ja.id().equals(jb.id())||devices.containsKey(ja.id())||devices.containsKey(jb.id())||cables.containsKey(plan.left().id())||cables.containsKey(plan.right().id())||plan.left().id().equals(plan.right().id()))throw new IllegalArgumentException("cut identity reused");
        if(plan.recovered()<0||plan.left().installation().count()+plan.right().installation().count()+plan.recovered()!=old.installation().count())throw new IllegalArgumentException("cut stock mismatch");
        var ds=new LinkedHashMap<>(devices);ds.put(ja.id(),ja);ds.put(jb.id(),jb);
        var cs=new LinkedHashMap<>(cables);cs.remove(edge.id());
        cs.put(plan.left().id(),new Cable(plan.left().id(),edge.a(),new Terminal(ja.id(),0),plan.left().physical().resistance()));
        cs.put(plan.right().id(),new Cable(plan.right().id(),new Terminal(jb.id(),0),edge.b(),plan.right().physical().resistance()));
        replace(ds,cs);
        for(var view:List.of(plan.left(),plan.right())){
            thermal.put(view.id(),view.physical().thermal());geometry.put(view.id(),view.visual());installations.put(view.id(),view.installation());
        }
    }
    void attachInstallation(NativeCableViewState state){
        if(dispatchFromCoordinator()){ownerCommand(()->attachInstallation(state),true);return;}
        editable();var id=state.id();var c=cables.get(id);var install=state.installation();
        if(c==null||!resolveCableEndpoint(install.a()).equals(c.a())||!resolveCableEndpoint(install.b()).equals(c.b())||!physicalCable(id).orElseThrow().equals(state.physical()))throw new IllegalArgumentException("installation does not match native edge");
        if(installations.putIfAbsent(id,install)!=null)throw new IllegalArgumentException("duplicate cable installation");
    }
    void recolorCable(UUID id,int color){
        if(dispatchFromCoordinator()){ownerCommand(()->recolorCable(id,color),true);return;}
        editable();var v=cableView(id).orElseThrow();var old=v.installation();var heat=v.physical().thermal();
        if(!heat.profile().insulated||heat.insulationFailed()||heat.conductorFailed())throw new IllegalArgumentException("cable is not dyeable");
        var visual=v.visual();geometry.put(id,new CableVisual(id,visual.a(),visual.b(),visual.horizontal(),visual.vertical(),visual.thickness(),visual.texture(),color,visual.route()));
        installations.put(id,new CableSavedState(old.a(),old.b(),old.item(),old.count(),color,old.temperature(),old.overheatTicks(),old.insulationFailed(),old.conductorFailed(),old.lastPosition(),old.pointA(),old.pointB()));
    }
    Optional<NativeCableViewState> cableView(UUID id){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return Optional.ofNullable(p.views().get(id));return ownerRead(()->cableView(id));}
        check();var install=installations.get(id);if(install==null)return Optional.empty();
        var physical=physicalCable(id).orElseThrow();return Optional.of(new NativeCableViewState(id,install,physical).withPhysical(physical));
    }
    Optional<Cable> cableSpec(UUID id){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return Optional.ofNullable(p.cables().get(id));return ownerRead(()->cableSpec(id));}check();return Optional.ofNullable(cables.get(id));}
    Optional<PhysicalCableSnapshot> physicalCable(UUID id){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return Optional.ofNullable(p.physical().get(id));return ownerRead(()->physicalCable(id));}
        check();var cable=cables.get(id);if(cable==null)throw new IllegalArgumentException("unknown cable");
        var state=thermal.get(id);
        return state==null?Optional.empty():Optional.of(new PhysicalCableSnapshot(id,cable.resistance(),state,geometry.get(id)));
    }
    void attachThermal(UUID id,RemoteCableThermal.State state){
        if(dispatchFromCoordinator()){ownerCommand(()->attachThermal(id,state),true);return;}
        editable();Objects.requireNonNull(state);
        if(!cables.containsKey(id)||thermal.containsKey(id))throw new IllegalArgumentException("unknown or duplicate thermal cable");
        if(state.conductorFailed())resistance(id,RemoteCableThermal.OPEN_R);
        thermal.put(id,state);
    }
    Optional<RemoteCableThermal.State> cableThermal(UUID id){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return Optional.ofNullable(p.heat().get(id));return ownerRead(()->cableThermal(id));}
        check();if(!cables.containsKey(id))throw new IllegalArgumentException("unknown cable");
        return Optional.ofNullable(thermal.get(id));
    }
    /** Heat uses accepted microstep I²t, with passive cooling for suspended
     * islands. A published thermal sample is the tick-equivalent RMS current. */
    private void advanceThermal(boolean enabled,Map<UUID,Double> transientI2t){
        var next=new LinkedHashMap<UUID,RemoteCableThermal.State>();
        for(var e:thermal.entrySet()){
            boolean blocked=suspended(cables.get(e.getKey()).a().device());
            var sample=blocked?OptionalDouble.empty():cableCurrent(e.getKey());
            double current=sample.isPresent()?Math.sqrt(transientI2t.getOrDefault(e.getKey(),0d)/.05):0;
            if(sample.isPresent())lastCableSamples.put(e.getKey(),new CableSample(current,cables.get(e.getKey()).resistance(),lastTick));
            else lastCableSamples.remove(e.getKey());
            next.put(e.getKey(),RemoteCableThermal.advance(e.getValue(),current,.05,enabled));
        }
        for(var e:next.entrySet()){
            var state=e.getValue();var c=cables.get(e.getKey());
            double target=state.resistance();
            if((enabled&&!state.conductorFailed()&&EmbeddedCableThermal.needsResistanceUpdate(c.resistance(),target))
                ||(state.conductorFailed()&&c.resistance()!=RemoteCableThermal.OPEN_R))
                resistance(e.getKey(),target);
            thermal.put(e.getKey(),state);
            if(state.insulationFailed()&&geometry.containsKey(e.getKey())&&state.profile().insulated)geometry.put(e.getKey(),geometry.get(e.getKey()).exposed());
        }
    }
    Optional<CableSample> lastThermalSample(UUID id){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return Optional.ofNullable(p.samples().get(id));return ownerRead(()->lastThermalSample(id));}
        check();if(!cables.containsKey(id))throw new IllegalArgumentException("unknown cable");
        return faulted?Optional.empty():Optional.ofNullable(lastCableSamples.get(id));
    }
    // Explicit resistance edit; thermal state is owned separately.
    void resistance(UUID id,double ohms){
        if(dispatchFromCoordinator()){ownerCommand(()->resistance(id,ohms),true);return;}
        editable();var c=cables.get(id);if(c==null)throw new IllegalArgumentException("unknown cable");
        var next=new Cable(id,c.a(),c.b(),ohms);
        if(c.resistance()==ohms)return;
        var island=byDevice.get(c.a().device());
        island.branches.get(id).setResistance(ohms);
        island.cables.put(id,next);cables.put(id,next);cableRevision++;island.sampled=false;
    }
    /** Bulk import is all-or-nothing, with no partially attached live graph. */
    void importAll(Collection<Device> ds,Collection<Cable> cs){
        if(dispatchFromCoordinator()){var detached_ds=List.copyOf(ds);var detached_cs=List.copyOf(cs);ownerCommand(()->importAll(detached_ds,detached_cs),true);return;}
        editable();if(!devices.isEmpty()||!cables.isEmpty())throw new IllegalStateException("import requires empty grid");
        var d=new LinkedHashMap<UUID,Device>();var c=new LinkedHashMap<UUID,Cable>();
        for(var spec:ds)if(d.putIfAbsent(spec.id(),spec)!=null)throw new IllegalArgumentException("duplicate device");
        for(var spec:cs)if(c.putIfAbsent(spec.id(),spec)!=null)throw new IllegalArgumentException("duplicate cable");
        replace(d,c);
    }
    private static void validateTerminal(Map<UUID,Device> ds,Terminal t){
        var d=ds.get(t.device());
        if(d==null||t.index()>=EmbeddedPersistentGridDevice.terminals(d.type()))throw new IllegalArgumentException("unknown terminal "+t);
    }
    private static UUID find(Map<UUID,UUID> parent,UUID id){
        UUID root=id;while(!parent.get(root).equals(root))root=parent.get(root);
        while(!id.equals(root)){UUID next=parent.get(id);parent.put(id,root);id=next;}
        return root;
    }
    private void replace(LinkedHashMap<UUID,Device> ds,LinkedHashMap<UUID,Cable> cs){replace(ds,cs,null);}
    private void replace(LinkedHashMap<UUID,Device> ds,LinkedHashMap<UUID,Cable> cs,UUID forceRebuild){replace(ds,cs,forceRebuild,false);}
    private void replace(LinkedHashMap<UUID,Device> ds,LinkedHashMap<UUID,Cable> cs,UUID forceRebuild,boolean worldOnly){
        replaceMany(ds,cs,forceRebuild==null?Set.of():Set.of(forceRebuild),worldOnly);
    }
    private Map<UUID,EmbeddedCableDynamics.State> cableCheckpoint(Island i){
        var out=new HashMap<UUID,EmbeddedCableDynamics.State>();i.reactiveCables.forEach((id,model)->out.put(id,model.state()));return out;
    }
    private boolean dynamicCable(UUID id){var h=thermal.get(id);return h!=null&&!h.profile().legacy()&&geometry.containsKey(id);}
    private void addCableBranch(Island i,Cable c,EmbeddedCableDynamics.State history){
        var a=i.nodes.get(c.a());var b=i.nodes.get(c.b());
        if(dynamicCable(c.id())){
            var h=thermal.get(c.id());
            var p=io.github.jvfl2006.industrialelectrodynamics.physics.CableLinePhysics.forCable(h.profile(),h.length());
            var line=new EmbeddedCableDynamics(p,c.resistance(),a,b,history==null?EmbeddedCableDynamics.State.ZERO:history);
            line.bind(i.network);i.reactiveCables.put(c.id(),line);i.branches.put(c.id(),line.series);
        }else{var w=new ElectricWire(c.resistance(),a,b);i.network.addWire(w);i.branches.put(c.id(),w);}
    }
    private void installCableDynamics(Map<UUID,EmbeddedCableDynamics.State> saved,boolean existingOnly){
        for(var i:islands)for(var c:i.cables.values())if(dynamicCable(c.id())&&!i.reactiveCables.containsKey(c.id())&&(!existingOnly||saved.containsKey(c.id()))){
            i.closeInstruments();i.branches.get(c.id()).remove();addCableBranch(i,c,saved.get(c.id()));
            i.network.setDirty();i.sampled=false;lastCableSamples.remove(c.id());var meter=meters.get(c.id());if(meter!=null)meter.reset();
        }
    }
    private void replaceMany(LinkedHashMap<UUID,Device> ds,LinkedHashMap<UUID,Cable> cs,Set<UUID> forceRebuild,boolean worldOnly){
        var lineHistories=new HashMap<UUID,EmbeddedCableDynamics.State>();
        double retired=0;
        for(var old:islands)for(var e:old.reactiveCables.entrySet()){
            if(cs.containsKey(e.getKey()))lineHistories.put(e.getKey(),e.getValue().state());
            else retired+=e.getValue().energy();
        }
        // A multi-terminal device is a single scheduling unit, even when its poles
        // are open. Real conduction remains solely the responsibility of MNA.
        // No orphan virtual junctions after physical removal. A degree-one
        // junction represents a real open cable end and remains electrical.
        var connected=new HashSet<UUID>();for(var c:cs.values()){connected.add(c.a().device());connected.add(c.b().device());}
        ds.values().removeIf(d->d.type().equals(NativeCableJunction.TYPE)&&!connected.contains(d.id()));
        var parent=new HashMap<UUID,UUID>();
        var positions=new HashMap<Long,UUID>();
        var adjacency=new HashMap<UUID,List<UUID>>();
        for(var d:ds.values()){
            if(d.type().equals(NativeCableJunction.TYPE))NativeCableJunction.point(d);
            else if(positions.putIfAbsent(d.position(),d.id())!=null)throw new IllegalArgumentException("duplicate device position");
            adjacency.put(d.id(),new ArrayList<>());
            int count=EmbeddedPersistentGridDevice.terminals(d.type());
            if(count<1||count>32)throw new IllegalArgumentException("terminal count");
            parent.put(d.id(),d.id());
        }
        for(var c:cs.values()){
            validateTerminal(ds,c.a());validateTerminal(ds,c.b());
            adjacency.get(c.a().device()).add(c.id());
            if(!c.a().device().equals(c.b().device()))adjacency.get(c.b().device()).add(c.id());
            var a=find(parent,c.a().device());var b=find(parent,c.b().device());if(!a.equals(b))parent.put(b,a);
        }
        // Soil is a fixed zero-potential MNA reference, not an unknown
        // shared impedance. Each circuit retains its finite electrode/source
        // resistance to that reference. Joining otherwise uncoupled circuits
        // would spread numerical faults without changing their equations.
        // Actual conductive, magnetic and transient contacts still join below.
        var meshes=new ArrayList<NativeEarthTopology.Mesh>();
        for(var d:ds.values())
            if(d.type().equals("grid:MESH"))meshes.add(NativeEarthTopology.mesh(d.id(),d.position(),d.state()));
        var contacts=new ArrayList<>(NativeEarthTopology.contacts(meshes));contacts.addAll(NativeEarthTopology.busContacts(ds.values()));contacts.addAll(NativeEarthTopology.conductorContacts(ds.values()));contacts.addAll(NativeWindingTopology.contacts(ds));contacts.addAll(NativeGeneratorTopology.contacts(ds.values()));
        for(var link:contacts)parent.put(find(parent,link.a().device()),find(parent,link.b().device()));
        var validMetal=worldMetal.stream().filter(c->validTransient(ds,c.a())&&validTransient(ds,c.b())).toList();
        var contactGroups=validGroups(ds,worldContacts);var instrumentGroups=validGroups(ds,worldInstruments);
        for(var link:validMetal)parent.put(find(parent,link.a().device()),find(parent,link.b().device()));
        // These joins schedule a common MNA solve; only the actual body/probe
        // branch added by the world adapter conducts. No synthetic earth bond.
        for(var groups:List.of(contactGroups,instrumentGroups))for(var terms:groups.values()){
            var first=terms.get(0).device();
            for(var term:terms)parent.put(find(parent,term.device()),find(parent,first));
        }
        var metalByRoot=new HashMap<UUID,List<NativeEarthTopology.Contact>>();
        for(var link:validMetal)metalByRoot.computeIfAbsent(find(parent,link.a().device()),k->new ArrayList<>()).add(link);
        var contactsByRoot=new HashMap<UUID,List<NativeEarthTopology.Contact>>();
        for(var link:contacts)contactsByRoot.computeIfAbsent(find(parent,link.a().device()),k->new ArrayList<>()).add(link);
        var groups=new LinkedHashMap<UUID,LinkedHashMap<UUID,Device>>();
        for(var d:ds.values())groups.computeIfAbsent(find(parent,d.id()),k->new LinkedHashMap<>()).put(d.id(),d);
        var lines=new HashMap<UUID,LinkedHashMap<UUID,Cable>>();
        for(var c:cs.values())lines.computeIfAbsent(find(parent,c.a().device()),k->new LinkedHashMap<>()).put(c.id(),c);
        var next=new ArrayList<Island>();var created=new ArrayList<Island>();
        var index=new HashMap<UUID,Island>();
        try{
            for(var entry:groups.entrySet()){
                var specs=entry.getValue();var links=lines.getOrDefault(entry.getKey(),new LinkedHashMap<>());
                var first=specs.keySet().iterator().next();var prior=byDevice.get(first);
                var meshLinks=List.copyOf(contactsByRoot.getOrDefault(entry.getKey(),List.of()));
                var metalLinks=List.copyOf(metalByRoot.getOrDefault(entry.getKey(),List.of()));
                Island island;
                if(prior!=null&&Collections.disjoint(specs.keySet(),forceRebuild)&&prior.specs.equals(specs)&&prior.cables.equals(links)&&prior.meshContacts.equals(meshLinks)&&prior.metalContacts.equals(metalLinks)){
                    island=prior; // Preserve exact model and solver identity for unaffected islands.
                }else{
                    island=new Island();created.add(island);
                    island.specs.putAll(specs);island.cables.putAll(links);island.meshContacts=meshLinks;island.metalContacts=metalLinks;
                    for(var d:specs.values()){
                        int count=EmbeddedPersistentGridDevice.terminals(d.type());
                        for(int i=0;i<count;i++){
                            var node=new FloatingNode();island.network.addNode(node);island.nodes.put(new Terminal(d.id(),i),node);
                        }
                    }
                    for(var d:specs.values()){
                        var old=byDevice.get(d.id());
                        // State is copied, never advanced in two networks simultaneously.
                        var state=old!=null&&!forceRebuild.contains(d.id())&&devices.get(d.id()).equals(d)?old.models.get(d.id()).snapshot():d.state();
                        var model=EmbeddedPersistentGridDevice.create(d.type(),state);
                        var terminals=new IElectricNode[EmbeddedPersistentGridDevice.terminals(d.type())];
                        for(int i=0;i<terminals.length;i++)terminals[i]=island.nodes.get(new Terminal(d.id(),i));
                        model.bind(island.network,terminals);island.models.put(d.id(),model);
                    }
                    for(var c:links.values()){
                        addCableBranch(island,c,lineHistories.get(c.id()));
                    }
                    for(var link:meshLinks)island.network.addWire(new ElectricWire(NativeEarthTopology.MESH_CONTACT_OHMS,island.nodes.get(link.a()),island.nodes.get(link.b())));
                    for(var link:metalLinks)island.network.addWire(new ElectricWire(.02f,island.nodes.get(link.a()),island.nodes.get(link.b())));
                    markInstrumentPrecision(island);
                    island.network.setDirty();
                }
                next.add(island);for(var id:specs.keySet())index.put(id,island);
            }
        }catch(RuntimeException|LinkageError ex){for(var i:created)i.close();throw ex;}
        var keep=Collections.newSetFromMap(new IdentityHashMap<Island,Boolean>());keep.addAll(next);
        // Any topology transaction invalidates transient world contact identity.
        for(var old:islands){if(!keep.contains(old))old.close();else if(!worldOnly){old.effects.close();old.closeInstruments();}}
        boolean rebuilt=!created.isEmpty()||keep.size()!=islands.size();
        if(!worldOnly||rebuilt){deviceEffects=List.of();effectFrame=new EmbeddedTransientEffects.Frame(List.of(),List.of());}
        worldMetal=validMetal;worldContacts=contactGroups;worldInstruments=instrumentGroups;
        devices=ds;cables=cs;islands=List.copyOf(next);byDevice=Map.copyOf(index);retiredCableReactiveJ+=retired;
        byPosition=Map.copyOf(positions);
        adjacency.replaceAll((id,links)->List.copyOf(links));
        cableIdsByDevice=Map.copyOf(adjacency);
        effectMonitors.removeIf(t->!devices.containsKey(t.device()));
        if(!worldOnly)for(var island:islands){island.voltageSweep.clear();for(var model:island.models.values())if(model instanceof EmbeddedTeslaDevice tesla)tesla.model.cancelRF();}
        if(!worldOnly){suspendedDevices.clear();numericalDiagnostics.clear();}
        suspendedDevices.retainAll(devices.keySet());numericalDiagnostics.keySet().retainAll(suspendedDevices);driveSamples.keySet().retainAll(devices.keySet());
        resident.retainAll(devices.keySet());thermal.keySet().retainAll(cables.keySet());geometry.keySet().retainAll(cables.keySet());
        installations.keySet().retainAll(cables.keySet());cableLifetimes.keySet().retainAll(cables.keySet());
        for(var id:cables.keySet())cableLifetimes.computeIfAbsent(id,k->new Object());
        if(!worldOnly||rebuilt){lastCableSamples.clear();meters.keySet().retainAll(cables.keySet());for(var meter:meters.values())meter.reset();}
    }
    /** Bound retries to detached devices whose physical histories are captured by snapshot().
     * Passive probes are reconstructed privately; active tests and live arcs
     * require their own transactional contracts. */
    private boolean canRetry(Island i){
        if(!i.lightning.isEmpty()||!i.effects.empty())return false;
        for(var session:i.instruments.values())
            if(session.spec.mode().activeTest()||session.spec.mode().shunt()||(session.probe!=null&&session.probe.failed()))return false;
        boolean generator=false,supervisor=false,converter=false;
        for(var d:i.specs.values()){
            String k=d.type();var model=i.models.get(d.id());
            if(EmbeddedGeneratorDevices.acOutput(k)){
                generator=true;if(!driveSamples.containsKey(d.id()))return false;
            }else if(k.equals("supervisor"))supervisor=true;
            else if(k.startsWith("converter:"))converter=true;
            else if(model instanceof EmbeddedPersistentGridDevice.Battery
                    ||model instanceof EmbeddedPersistentGridDevice.Reactive
                    ||model instanceof EmbeddedPersistentGridDevice.Resistor
                    ||k.startsWith("coil:")||k.startsWith("transformer:")
                    ||k.startsWith("conductor:")||k.equals("source")
                    ||k.equals(NativeCableJunction.TYPE)||k.equals(EmbeddedGeneratorDevices.WINDING)
                    ||k.equals(EmbeddedGeneratorDevices.CONNECTOR)||k.equals(EmbeddedGeneratorDevices.HOUSING))continue;
            else if(model instanceof EmbeddedPersistentGridSeriesDevice series){
                var kind=series.kind;
                if(!(kind.bus()||kind.junction()||kind.compactConnector()||kind.extendedLab()
                    ||kind.family==GridKind.ANCHOR||kind.family==GridKind.POST||kind.family==GridKind.SUSPENSION
                    ||kind.family==GridKind.BUSHING||kind.switching||kind==GridKind.FUSE))return false;
            }else return false;
        }
        return !generator||supervisor;
    }
    /** The passive divider tap carries microamperes. Tighten KCL only on the
     * output conductor and all its wired continuations, not on the power circuit.
     * This is reconstructed from topology on load, split, merge and retry. */
    private static void markInstrumentPrecision(Island island){
        var pending=new ArrayDeque<Terminal>();var marked=new HashSet<Terminal>();
        for(var d:island.specs.values())if(d.type().equals("grid:UHV_DIVIDER"))pending.add(new Terminal(d.id(),2));
        if(pending.isEmpty())return;
        // In a dedicated metering island all equations are small-signal equations.
        // Avoid applying the instrument tolerance to unrelated power equipment.
        boolean dedicated=island.specs.values().stream().allMatch(d->d.type().equals("grid:UHV_DIVIDER")||d.type().equals("source")||d.type().equals("EXPERIMENTAL_RECORDER")||d.type().equals("MULTIMETER"));
        if(dedicated){for(var n:island.nodes.values())if(n instanceof FloatingNode f)f.requireInstrumentPrecision();return;}
        while(!pending.isEmpty()){
            var t=pending.removeFirst();if(!marked.add(t))continue;
            if(island.nodes.get(t) instanceof FloatingNode f)f.requireInstrumentPrecision();
            for(var c:island.cables.values()){
                if(c.a().equals(t))pending.add(c.b());else if(c.b().equals(t))pending.add(c.a());
            }
            var d=island.specs.get(t.device());
            if(d!=null&&d.type().startsWith("grid:")&&GridKind.valueOf(d.type().substring(5)).junction()){
                for(int k=0;k<EmbeddedPersistentGridDevice.terminals(d.type());k++)pending.add(new Terminal(d.id(),k));
            }
        }
    }
    private Island retryCandidate(Island original,Map<UUID,Device> checkpoint,Map<UUID,EmbeddedCableDynamics.State> lineHistory){
        return retryCandidate(original,checkpoint,lineHistory,true);
    }
    // Only stable topology and pre-interval snapshots may be used after revocation.
    private Island retryCandidate(Island original,Map<UUID,Device> checkpoint,Map<UUID,EmbeddedCableDynamics.State> lineHistory,boolean includeInstruments){
        var next=new Island();
        try{
            next.specs.putAll(original.specs);next.cables.putAll(original.cables);
            next.meshContacts=original.meshContacts;next.metalContacts=original.metalContacts;
            for(var d:next.specs.values())for(int n=0;n<EmbeddedPersistentGridDevice.terminals(d.type());n++){
                var node=new FloatingNode();next.network.addNode(node);next.nodes.put(new Terminal(d.id(),n),node);
            }
            for(var d:checkpoint.values()){
                var model=EmbeddedPersistentGridDevice.create(d.type(),d.state());
                var terminals=new IElectricNode[EmbeddedPersistentGridDevice.terminals(d.type())];
                for(int n=0;n<terminals.length;n++)terminals[n]=next.nodes.get(new Terminal(d.id(),n));
                model.bind(next.network,terminals);next.models.put(d.id(),model);
                if(model instanceof EmbeddedAcGenerator ac){
                    var drive=driveSamples.get(d.id());if(drive!=null)ac.mechanicalSample(drive.rpm(),drive.inertia(),drive.field(),drive.resistance());
                }
            }
            for(var c:next.cables.values()){
                addCableBranch(next,c,lineHistory.get(c.id()));
            }
            for(var link:next.meshContacts)next.network.addWire(new ElectricWire(NativeEarthTopology.MESH_CONTACT_OHMS,next.nodes.get(link.a()),next.nodes.get(link.b())));
            for(var link:next.metalContacts)next.network.addWire(new ElectricWire(.02f,next.nodes.get(link.a()),next.nodes.get(link.b())));
            markInstrumentPrecision(next);
            if(includeInstruments)for(var e:original.instruments.entrySet()){
                var spec=e.getValue().spec;
                var red=spec.mode().probes?next.nodes.get(spec.red()):null;
                var black=spec.mode().probes?next.nodes.get(spec.black()):null;
                var clamp=spec.mode().clamp?next.branches.get(spec.clamp()):null;
                var clampNode=spec.mode().clamp?next.nodes.get(next.cables.get(spec.clamp()).a()):null;
                next.instruments.put(e.getKey(),new EmbeddedDM300Session(spec,next.network,red,black,clamp,clampNode));
            }
            next.network.setDirty();return next;
        }catch(RuntimeException|LinkageError ex){next.close();throw ex;}
    }
    private void publishRetry(Island old,Island next){publishRetry(old,next,true);}
    private void publishRetry(Island old,Island next,boolean closeOld){
        var list=new ArrayList<>(islands);int index=list.indexOf(old);
        if(index<0)throw new IllegalStateException("retry island not found");
        list.set(index,next);var owners=new HashMap<>(byDevice);for(var id:next.specs.keySet())owners.put(id,next);
        islands=List.copyOf(list);byDevice=Map.copyOf(owners);if(closeOld)old.close();
    }
    private static void applySubstepExcitation(Island island,int sub,int steps,Map<UUID,DriveSample> driveSamples,Map<UUID,double[]> acceptedFieldWaveforms){
        for(var entry:island.models.entrySet()){
            if(!(entry.getValue() instanceof EmbeddedAcGenerator ac))continue;
            var drive=driveSamples.get(entry.getKey());
            if(drive==null||drive.excitation().isEmpty())continue;
            double field=0;
            for(var e:drive.excitation().entrySet()){
                double value=0;
                if(island.models.get(e.getKey()) instanceof EmbeddedGeneratorDevices.Winding w)value=w.solvedField();
                else{
                    var waveform=acceptedFieldWaveforms.get(e.getKey());
                    if(waveform!=null){
                        double p=(double)sub/steps*(waveform.length-1);
                        int a=(int)p;value=Math.fma(p-a,waveform[Math.min(a+1,waveform.length-1)]-waveform[a],waveform[a]);
                    }
                }
                field+=e.getValue()*value;
            }
            ac.substepExcitation(field);
        }
    }
    private Map<UUID,double[]> beginFieldWaveforms(Island island,Set<UUID> tracked,int steps){
        var traces=new LinkedHashMap<UUID,double[]>();
        for(var id:tracked)if(island.models.get(id) instanceof EmbeddedGeneratorDevices.Winding w){
            var values=new double[steps+1];values[0]=w.solvedField();traces.put(id,values);
        }
        return traces;
    }
    private static void sampleFieldWaveforms(Island island,Map<UUID,double[]> traces,int sub){
        for(var e:traces.entrySet())e.getValue()[sub+1]=((EmbeddedGeneratorDevices.Winding)island.models.get(e.getKey())).solvedField();
    }
    // Only immutable drive samples and prior accepted waveform arrays cross island boundaries.
    // Workers own their networks exclusively. Meter history and trace output stay on the owner.
    private record Interval(long tick,Map<UUID,DriveSample> drives,Map<UUID,double[]> waves,Set<UUID> fields,boolean tracing){}
    private record NumericalResult(int attempts,long idleSteps,long nanos,double[] i2t,
            Throwable failure,SolverWork work){}
    private static final class NumericalInput {
        private final ArrayList<DeviceEffect> effects=new ArrayList<>();
        private final Interval frame;
        private final Map<UUID,double[]> fieldTraces;
        private final List<MeterSamples> meterSamples;
        private final TraceBuffer trace;
        private final List<UUID> traceIds;
        private final boolean trial,allowIdle;
        private final Map<UUID,EmbeddedDM300Session.Spec> probes=new HashMap<>();
        private final Island island;
        private final int steps;
        private final Map<UUID,Device> before;
        private final Map<UUID,EmbeddedCableDynamics.State> lines;
        private final List<Map.Entry<UUID,ElectricWire>> thermalBranches;
        private final SolverWork original;
        private final List<Terminal> watched;
        private final CompletableFuture<NumericalResult> result=new CompletableFuture<>();
        // queued -> running -> completed OR revoked; cleanup only on old task.
        private volatile long queuedAt,startedAt;
        private volatile boolean revoked;
        private boolean finished,detached;
        private Runnable task;
        private final long budget;
        NumericalInput(Island island,int steps,Map<UUID,Device> before,
                Map<UUID,EmbeddedCableDynamics.State> lines,List<Map.Entry<UUID,ElectricWire>> thermalBranches,SolverWork original,List<Terminal> watched,
                Interval frame,Map<UUID,double[]> fieldTraces,List<MeterSamples> samples,List<UUID> traceIds,boolean trial,boolean allowIdle){
            this.frame=frame;this.fieldTraces=fieldTraces;this.meterSamples=samples;this.traceIds=traceIds;
            this.trial=trial;this.allowIdle=allowIdle;
            trace=frame.tracing()&&!island.cables.isEmpty()?new TraceBuffer():null;
            island.instruments.forEach((id,session)->probes.put(id,session.spec));
            this.island=island;this.steps=steps;this.before=before;this.lines=lines;this.thermalBranches=thermalBranches;this.original=original;this.watched=List.copyOf(watched);
            this.budget=Math.max(NUMERICAL_TIMEOUT,Math.min(TimeUnit.SECONDS.toNanos(2),Math.max(Math.max(0,island.numericalNanos)*8,(long)island.network.size()*steps*1000L)));
        }
        Island island(){return island;} int steps(){return steps;} Map<UUID,Device> before(){return before;}
        Map<UUID,EmbeddedCableDynamics.State> lines(){return lines;}
        List<Map.Entry<UUID,ElectricWire>> thermalBranches(){return thermalBranches;}
        SolverWork original(){return original;} CompletableFuture<NumericalResult> result(){return result;}
        boolean expired(long now){long start=startedAt;return start==0?now-queuedAt>=NUMERICAL_TIMEOUT:now-start>=budget;}
        private Thread runner;
        synchronized void requestExit(){if(detached&&!finished&&runner!=null)runner.interrupt();}
        synchronized boolean begin(){if(revoked)return false;runner=Thread.currentThread();startedAt=System.nanoTime();return true;}
        synchronized boolean revoke(NumericalBudget ledger){
            if(finished||revoked)return false;
            revoked=true;
            if(startedAt!=0){
                detached=true;island.retiredNumerical=true;ledger.held.add(this);ledger.retired.incrementAndGet();
            }
            result.complete(null);return true;
        }
        void run(NumericalBudget ledger,Semaphore notification){
            if(!begin()){notification.release();return;}
            NumericalResult value=null;Throwable failure=null;
            try{value=solveIsolated(this);}catch(Throwable ex){failure=ex;}
            finally{
                boolean clean;
                synchronized(this){
                    finished=true;runner=null;clean=detached;
                    if(!revoked){if(failure==null)result.complete(value);else result.completeExceptionally(failure);}
                }
                try{if(clean)island.closeResources();}
                finally{if(clean){ledger.held.remove(this);ledger.retired.decrementAndGet();}notification.release();}
            }
        }
    }
    private NumericalInput captureIsolated(Island i,int multiTicks,boolean heat,List<Terminal> watched,
            List<MeterBinding> bindings,Interval frame,boolean trial){
        var before=new LinkedHashMap<UUID,Device>();
        for(var d:i.specs.values())before.put(d.id(),new Device(d.id(),d.position(),d.type(),i.models.get(d.id()).snapshot()));
        i.effects.expire(solvedTicks);
        int steps=trial?multiTicks:Math.max(i.retrySteps,i.lightning.isEmpty()?multiTicks:Math.max(128,multiTicks));
        boolean idle=!trial&&!frame.tracing()&&i.effects.empty()&&i.lightning.isEmpty()&&i.instruments.isEmpty()
                &&bindings.isEmpty()&&watched.isEmpty()&&Collections.disjoint(i.specs.keySet(),frame.fields());
        for(var model:i.models.values()){
            if(model instanceof EmbeddedTeslaDevice tesla)tesla.model.beginTick();
            if(!trial)steps=Math.max(steps,model.requiredSubsteps());
            idle&=model instanceof EmbeddedPersistentGridDevice.Source||model instanceof EmbeddedPersistentGridDevice.Resistor
                ||model instanceof EmbeddedPersistentGridDevice.Reactive||model instanceof EmbeddedPersistentGridDevice.Battery
                ||model instanceof EmbeddedCellPackDevice;
        }
        var branches=heat?i.branches.entrySet().stream().filter(e->thermal.containsKey(e.getKey())).toList():List.<Map.Entry<UUID,ElectricWire>>of();
        var samples=new ArrayList<MeterSamples>();
        for(var binding:bindings)samples.add(new MeterSamples(binding.wire(),steps));
        return new NumericalInput(i,steps,before,cableCheckpoint(i),branches,SolverWork.capture(i),watched,
            frame,beginFieldWaveforms(i,frame.fields(),steps),samples,traceDevices(i),trial,idle);
    }
    // Runs with exclusive ownership of this island. No grid or world callback.
    private static NumericalResult solveIsolated(NumericalInput input){
        var network=input.island().network;
        int attempts=0;long idle=0,began=System.nanoTime();
        var branches=input.thermalBranches();var i2t=new double[branches.size()];
        Throwable failure=null;
        try{
            input.island().voltageSweep.begin(input.watched,input.steps());
            network.prepare(input.steps());
            if(branches.isEmpty()&&input.allowIdle&&network.skipIdleMicrosteps(input.steps()))idle=input.steps();
            else for(int sub=0;sub<input.steps();sub++){
                attempts++;
                if(input.revoked)break;
                if(!input.frame.drives().isEmpty())applySubstepExcitation(input.island,sub,input.steps,input.frame.drives(),input.frame.waves());
                network.singleTick();
                if(network.isConverged())sampleFieldWaveforms(input.island,input.fieldTraces,sub);
                if(input.trace!=null&&input.trace.error==null)traceStep(input.island,input.traceIds,input.frame.tick(),input.trial?1:0,sub,input.trace);
                if(!network.lastSolveValid())break;
                if(network.isConverged())for(int k=0;k<branches.size();k++){
                    double amps=branches.get(k).getValue().current();
                    i2t[k]+=amps*amps*network.getDeltaTime();
                    if(!Double.isFinite(i2t[k]))throw new ArithmeticException("nonfinite cable I2t");
                }
                for(var instrument:input.island.instruments.values())instrument.sample(input.frame.tick());
                for(var sample:input.meterSamples)sample.take(sub,network);
                if(!input.watched.isEmpty())input.island().voltageSweep.sample(input.island().nodes,network.isConverged());
            }
            if(!input.revoked&&network.lastSolveValid()){
                for(var entry:input.island.models.entrySet()){
                    if(entry.getValue() instanceof EmbeddedPersistentGridSeriesDevice g)
                        input.effects.addAll(g.drainEffects(entry.getKey()));
                    entry.getValue().endTick(input.frame.tick());
                }
            }
        }catch(RuntimeException|LinkageError ex){failure=ex;}
        return new NumericalResult(attempts,idle,System.nanoTime()-began,i2t,failure,
                SolverWork.capture(input.island()).minus(input.original()));
    }
    private void restoreRevokedNumerical(NumericalInput input,long tick){
        if(input.trial)return; // Unpublished retry workspaces are disposable.
        var old=input.island();var current=old;
        if(input.detached){
            current=retryCandidate(old,input.before(),input.lines(),false);
            // Use only observed successful cost, never a hung interval as a cost estimate.
            current.numericalNanos=old.numericalNanos;
            publishRetry(old,current,false);
        }
        var representative=current.specs.keySet().iterator().next();
        suspendIsland(representative);
        for(var entry:input.probes.entrySet()){
            var spec=entry.getValue();
            current.instruments.put(entry.getKey(),new EmbeddedDM300Session(spec,current.network,
                spec.mode().probes?current.nodes.get(spec.red()):null,spec.mode().probes?current.nodes.get(spec.black()):null,
                spec.mode().clamp?current.branches.get(spec.clamp()):null,
                spec.mode().clamp?current.nodes.get(current.cables.get(spec.clamp()).a()):null));
        }
        var diagnostic=new io.github.jvfl2006.industrialelectrodynamics.api.DeviceReadAccess.NumericalDiagnostic(
            representative,input.detached?"numerical_worker_deadline":"numerical_capacity_pending",tick,input.steps(),0,-1,
            OptionalDouble.empty(),diagnosticEquipment(current),"rollback_then_automatic_retry");
        for(var id:current.specs.keySet())numericalDiagnostics.put(id,diagnostic);
        com.mojang.logging.LogUtils.getLogger().warn("IED local numerical interval rejected: {}",diagnostic);
    }
    private void dispatchNumericalBatches(List<NumericalInput> inputs,long tick){
        if(inputs.isEmpty())return;
        // Never put several islands into a single runnable that can hold the
        // queued healthy islands hostage. Spares are bounded, not unbounded.
        inputs.sort(Comparator.comparingLong((NumericalInput v)->numericalCost(v)).reversed());
        var waiting=new ArrayDeque<>(inputs);
        var active=new ArrayList<NumericalInput>();
        var notification=new Semaphore(0);
        var ledger=numericalBudget;
        ledger.relievePressure();
        var pool=numericalWorkers();
        int capacity=workerLimit+NUMERICAL_RETIRE_RESERVE;
        try{
            while(!waiting.isEmpty()||!active.isEmpty()){
                int slots=Math.max(0,Math.min(workerLimit,capacity-ledger.retired.get()));
                boolean changed=false;
                while(active.size()<slots&&!waiting.isEmpty()){
                    var input=waiting.removeFirst();input.queuedAt=System.nanoTime();
                    if(ledger.overlaps(input)){
                        input.revoke(ledger);restoreRevokedNumerical(input,tick);changed=true;continue;
                    }
                    input.task=()->input.run(ledger,notification);
                    try{pool.execute(input.task);active.add(input);}
                    catch(RejectedExecutionException ex){input.revoke(ledger);restoreRevokedNumerical(input,tick);}
                    changed=true;
                }
                for(var it=active.iterator();it.hasNext();){
                    var input=it.next();
                    if(input.result().isDone()){it.remove();changed=true;continue;}
                    if(input.expired(System.nanoTime())&&input.revoke(ledger)){
                        pool.remove(input.task);it.remove();changed=true;restoreRevokedNumerical(input,tick);
                    }
                }
                if(active.isEmpty()&&!waiting.isEmpty()&&slots==0){
                    while(!waiting.isEmpty()){
                        var input=waiting.removeFirst();input.revoke(ledger);restoreRevokedNumerical(input,tick);
                    }
                }
                if(!changed&&!active.isEmpty()){
                    try{notification.tryAcquire(1,TimeUnit.MILLISECONDS);}
                    catch(InterruptedException ex){Thread.currentThread().interrupt();throw new IllegalStateException("numerical dispatcher interrupted",ex);}
                }
            }
        }catch(RuntimeException|Error ex){
            // Fence every live workspace before the graph can be discarded.
            for(var input:active)if(input.revoke(ledger))pool.remove(input.task);
            throw ex;
        }
    }
    private static long numericalCost(NumericalInput i){
        long last=i.island().numericalNanos;
        return last>0?last:Math.max(1L,i.island().network.size())*i.steps()*100L;
    }
    /** One logical world tick, regardless of which physical views are loaded. */
    void tick(long gameTick,int multiTicks){
        if(dispatchFromCoordinator()){ownerCommand(()->tick(gameTick,multiTicks),true);return;}tick(gameTick,multiTicks,true);}
    void tick(long gameTick,int multiTicks,boolean heatEnabled){
        if(dispatchFromCoordinator()){ownerCommand(()->tick(gameTick,multiTicks,heatEnabled),true);return;}
        editable();
        if(gameTick<=lastTick)throw new IllegalArgumentException("duplicate or out-of-order grid tick");
        if(multiTicks<1||multiTicks>10000)throw new IllegalArgumentException("invalid substeps");
        // A rejected interval is rolled back to its pre-tick state. Retry on
        // the next interval, including suspensions read from older saves.
        // No protection settings or stored device histories are changed.
        if(!suspendedDevices.isEmpty()){suspendedDevices.clear();numericalDiagnostics.clear();}
        installCableDynamics(Map.of(),false);
        lastTick=gameTick;convergedIslandsLastTick=0;validIslandsLastTick=0;activeIslandsValidatedLastTick=false;
        committedGeneratorReactions.clear();
        evaluatedIslandPopulationLastTick=islands.size();
        effectFrame=new EmbeddedTransientEffects.Frame(List.of(),List.of());
        var deviceSamples=new ArrayList<DeviceEffect>();
        var contactSamples=new ArrayList<EmbeddedTransientEffects.ContactSample>();var arcSamples=new ArrayList<EmbeddedTransientEffects.ArcSample>();
        var transientI2t=new HashMap<UUID,Double>();
        var rollback=new LinkedHashMap<UUID,Device>();
        var trackedFields=new LinkedHashSet<UUID>();for(var drive:driveSamples.values())trackedFields.addAll(drive.excitation().keySet());
        var nextFieldWaveforms=new HashMap<UUID,double[]>();
        long began=System.nanoTime(),attemptedSubsteps=0;int attemptedIslands=0;
        SolverWork solverWork=SolverWork.ZERO;
        // Group once per synchronous tick rather than searching every
        // meter and watched terminal for every island and microstep.
        var watchesByIsland=new IdentityHashMap<Island,List<Terminal>>();
        for(var t:effectMonitors){
            var island=byDevice.get(t.device());if(island!=null)watchesByIsland.computeIfAbsent(island,k->new ArrayList<>()).add(t);
        }
        var metersByIsland=new IdentityHashMap<Island,List<MeterBinding>>();
        for(var e:meters.entrySet()){
            var cable=cables.get(e.getKey());if(cable==null)continue;
            var island=byDevice.get(cable.a().device());if(island==null)continue;
            var wire=island.branches.get(e.getKey());
            if(wire!=null)metersByIsland.computeIfAbsent(island,k->new ArrayList<>()).add(new MeterBinding(e.getValue(),wire));
        }
        var isolated=new IdentityHashMap<Island,NumericalInput>();
        var submitted=new ArrayList<NumericalInput>();
        long workerNanos=0,idleMicrosteps=0;int parallelIslands=0;
        try{
            var frame=new Interval(gameTick,Map.copyOf(driveSamples),acceptedFieldWaveforms,Set.copyOf(trackedFields),timelineActive());
            for(var i:islands){
                var input=captureIsolated(i,multiTicks,heatEnabled,watchesByIsland.getOrDefault(i,List.of()),
                    metersByIsland.getOrDefault(i,List.of()),frame,false);
                isolated.put(i,input);submitted.add(input);
            }
            boolean parallel=workerLimit>0&&(permanentlyOwned()||submitted.size()>=2);
            if(parallel)dispatchNumericalBatches(submitted,gameTick);
            for(var i:islands){
                var input=isolated.get(i);
                if(input==null||input.revoked)continue;
                NumericalResult completed=parallel?input.result().join():solveIsolated(input);
                if(completed!=null){
                    i.numericalNanos=completed.nanos();
                    idleMicrosteps+=completed.idleSteps();
                    if(parallel){parallelIslands++;workerNanos+=completed.nanos();}
                }
                i.sampled=false;
                var traceIds=traceDevices(i);boolean traceIsland=timelineActive()&&(!traceIds.isEmpty()||!i.cables.isEmpty());
                var before=input.before();var beforeLines=input.lines();
                var watched=watchesByIsland.getOrDefault(i,List.of());
                var meterBindings=metersByIsland.getOrDefault(i,List.of());
                attemptedIslands++;
                int steps=input.steps();
                var fieldTraces=input.fieldTraces;
                var thermalBranches=input.thermalBranches();
                double[] i2t=completed.i2t();
                Throwable numericalFailure=completed.failure();
                int islandAttempts=completed.attempts();
                attemptedSubsteps+=islandAttempts;
                solverWork=solverWork.plus(completed.work());
                publishTrace(input.trace);
                // Re-run the entire game interval from its pre-tick checkpoint.
                // No rejected substep contributes energy, effects or thermal samples.
                // Keep the original diagnostic if every bounded trial fails.
                boolean retried=false;
                if((numericalFailure!=null||!i.network.lastSolveValid())&&steps<1024&&canRetry(i)){
                    for(int finer=Math.min(1024,steps*2);;finer=Math.min(1024,finer*2)){
                    Island candidate=null;boolean accepted=false;
                    try{
                        candidate=retryCandidate(i,before,beforeLines);
                        var trialMeters=new ArrayList<MeterBinding>();
                        for(var e:meters.entrySet()){
                            var wire=candidate.branches.get(e.getKey());
                            if(wire!=null)trialMeters.add(new MeterBinding(e.getValue(),wire));
                        }
                        var trial=captureIsolated(candidate,finer,heatEnabled,watched,trialMeters,frame,true);
                        if(parallel)dispatchNumericalBatches(new ArrayList<>(List.of(trial)),gameTick);
                        var result=parallel?trial.result().join():solveIsolated(trial);
                        if(result==null)break;
                        publishTrace(trial.trace);
                        attemptedSubsteps+=result.attempts();islandAttempts+=result.attempts();
                        solverWork=solverWork.plus(result.work());
                        if(result.failure()==null&&candidate.network.lastSolveValid()){
                            if(traceIsland)traceLine("RETRY_ACCEPTED "+gameTick+" "+i.specs.keySet().iterator().next());
                            candidate.retrySteps=finer;
                            publishRetry(i,candidate);i=candidate;input=trial;meterBindings=trialMeters;
                            thermalBranches=trial.thermalBranches();i2t=result.i2t();fieldTraces=trial.fieldTraces;
                            accepted=true;retried=true;numericalFailure=null;
                        }
                    }catch(RuntimeException|LinkageError ex){if(traceIsland)traceLine("RETRY_EXCEPTION "+gameTick+" "+i.specs.keySet().iterator().next()+" "+ex);}
                    finally{if(candidate!=null&&!accepted)candidate.close();}
                    if(accepted||finer>=1024)break;
                    }
                }
                if(numericalFailure!=null||!i.network.lastSolveValid()){
                    var representative=i.specs.keySet().iterator().next();
                    double residual=numericalFailure==null?i.network.lastSolveResidual():Double.NaN;
                    var diagnostic=new io.github.jvfl2006.industrialelectrodynamics.api.DeviceReadAccess.NumericalDiagnostic(
                        representative,numericalFailure==null?"invalid_residual":"numerical_exception: "+numericalFailure.getMessage(),gameTick,steps,islandAttempts,
                        numericalFailure==null?i.network.lastSolveIterations():-1,
                        Double.isFinite(residual)?OptionalDouble.of(residual):OptionalDouble.empty(),
                        diagnosticEquipment(i),"rollback_then_automatic_retry");
                    if(traceIsland)traceLine("OUTCOME "+gameTick+" "+representative+" ROLLED_BACK "+diagnostic);
                    for(var entry:beforeLines.entrySet())i.reactiveCables.get(entry.getKey()).restore(entry.getValue());
                    rollback.putAll(before);suspendIsland(representative);
                    for(var id:i.specs.keySet())numericalDiagnostics.put(id,diagnostic);
                    com.mojang.logging.LogUtils.getLogger().warn("IED numerical diagnostic: {}",diagnostic);
                    for(var id:i.cables.keySet())transientI2t.remove(id);
                    if(numericalFailure!=null)
                        com.mojang.logging.LogUtils.getLogger().warn("IED suspended island after numerical exception: {} devices, {} cables",i.specs.size(),i.cables.size(),numericalFailure);
                    else
                        com.mojang.logging.LogUtils.getLogger().warn("IED suspended nonconvergent island: {} devices, {} cables",i.specs.size(),i.cables.size());
                    continue;
                }
                deviceSamples.addAll(input.effects);
                for(int k=0;k<meterBindings.size();k++)input.meterSamples.get(k).accept(meterBindings.get(k).meter(),gameTick);
                if(!retried&&i.retrySteps>0&&++i.stableTicks>=40){
                    i.retrySteps/=2;i.stableTicks=0;
                    if(i.retrySteps<=multiTicks)i.retrySteps=0;
                }
                for(int k=0;k<thermalBranches.size();k++)transientI2t.put(thermalBranches.get(k).getKey(),i2t[k]);
                for(var entry:i.models.entrySet()){
                    var model=entry.getValue();
                    if(model instanceof EmbeddedAcGenerator ac)committedGeneratorReactions.put(entry.getKey(),ac.reactionTorque());
                    else if(model instanceof EmbeddedGeneratorDevices.Commutator dc)committedGeneratorReactions.put(entry.getKey(),dc.reactionTorque());
                }
                if(traceIsland)traceLine("OUTCOME "+gameTick+" "+i.specs.keySet().iterator().next()+" ACCEPTED");
                if(i.network.isConverged())nextFieldWaveforms.putAll(fieldTraces);
                validIslandsLastTick++;i.sampled=i.network.isConverged();if(i.sampled)convergedIslandsLastTick++;
                var effects=i.effects.drain();contactSamples.addAll(effects.contacts());arcSamples.addAll(effects.arcs());
            }
            // Validate the solve population BEFORE rollback/protection rebuilds it.
            // Newly separated islands must not be counted as failed microsteps.
            if(islands.size()!=evaluatedIslandPopulationLastTick||validIslandsLastTick+suspendedIslandCount()!=evaluatedIslandPopulationLastTick)
                throw new IllegalStateException("native island did not converge: "+unconvergedIslands());
            if(!rollback.isEmpty()){
                var restored=new LinkedHashMap<>(devices);restored.putAll(rollback);
                replaceMany(restored,new LinkedHashMap<>(cables),rollback.keySet(),true);
            }
            acceptedFieldWaveforms=Map.copyOf(nextFieldWaveforms);
            if(timelineActive())for(var e:acceptedFieldWaveforms.entrySet()){double min=Double.POSITIVE_INFINITY,max=Double.NEGATIVE_INFINITY,sum=0,sq=0;for(double v:e.getValue()){min=Math.min(min,v);max=Math.max(max,v);sum+=v;sq+=v*v;}int count=e.getValue().length;if(count>0)traceLine("FIELD "+gameTick+" "+e.getKey()+" samples="+count+" min="+min+" max="+max+" mean="+(sum/count)+" rms="+Math.sqrt(sq/count));}
            tripLinkedPilots();
            advanceThermal(heatEnabled,transientI2t);
            // Clear after thermal sampling so the last converged sample remains usable.
            for(var island:islands)island.clearLightning();
            tripSupervisorInsulation();
            effectFrame=new EmbeddedTransientEffects.Frame(contactSamples,arcSamples);deviceEffects=List.copyOf(deviceSamples);
            solvedTicks++;
            activeIslandsValidatedLastTick=true;
            lastWorkload=new TickWorkload(gameTick,System.nanoTime()-began,islands.size(),attemptedIslands,attemptedSubsteps,meters.size(),effectMonitors.size(),
                solverWork.solves(),solverWork.factorizations(),solverWork.cacheHits(),solverWork.residuals(),solverWork.rescues(),solverWork.refinements(),solverWork.stationaryReuses(),solverWork.linearResponseReuses(),parallelIslands,workerNanos,idleMicrosteps);
            if(timelineActive()){
                traceLine("EFFECTS "+gameTick+" "+effectFrame+" device_effects="+deviceEffects);
                if(timeline.lastTick()){
                    traceLine("FINAL SNAPSHOT BEGIN");traceLine(diagnosticReport());traceLine("FINAL SNAPSHOT END");
                }
                timeline.tickEnd(gameTick,"suspended="+suspendedIslandCount()+" work="+lastWorkload);
            }
        }catch(RuntimeException|LinkageError ex){
            if(timelineActive())timeline.finish("PARTIAL: grid fault "+ex);
            lastWorkload=null;faulted=true;for(var i:islands){i.sampled=false;i.clearLightning();}throw ex;
        }
    }
    // World adapter must prove loaded target/path and renew/remove transient loads.
    // Cross-island merging is deliberately not implemented here; reject rather
    // than silently short floating networks through a common reference.
    private Island effectIsland(Terminal t){validateTerminal(devices,t);return byDevice.get(t.device());}
    private boolean physicallyGrounded(Island i){
        for(var model:i.models.values()){
            if(model instanceof EmbeddedPersistentGridDevice.Source source&&source.earthResistance<io.github.jvfl2006.industrialelectrodynamics.physics.GridProtection.OPEN_R*.5)return true;
            if(model instanceof EmbeddedPersistentGridSeriesDevice g&&g.kind==GridKind.GROUND&&g.electrode.valid())return true;
        }
        return false;
    }
    /** Build a conservative continuity graph once per lightning event, not per tick.
     * Uses only closed metallic paths and verified ground electrodes. */
    LightningEarthPath lightningEarthPath(){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return p.lightningPath();return ownerRead(()->lightningEarthPath());}
        check();var edges=new ArrayList<LightningEarthPath.Edge>();var ground=new HashMap<Terminal,Double>();
        for(var e:cables.values()){
            var h=thermal.get(e.id());if(h!=null&&h.conductorFailed())continue;
            edges.add(new LightningEarthPath.Edge(e.a(),e.b(),e.resistance()));
        }
        for(var island:islands){
            for(var e:island.meshContacts)edges.add(new LightningEarthPath.Edge(e.a(),e.b(),NativeEarthTopology.MESH_CONTACT_OHMS));
            for(var e:island.metalContacts)edges.add(new LightningEarthPath.Edge(e.a(),e.b(),.02));
            for(var e:island.models.entrySet()){
                if(e.getValue() instanceof EmbeddedPersistentGridSeriesDevice g&&!g.state.failed()){
                    var id=e.getKey();
                    if(g.kind==GridKind.GROUND&&g.electrode.valid())ground.put(new Terminal(id,0),g.electrode.resistance());
                    else if(LightningEarthPath.passive(g.kind))
                        for(int j=1;j<g.kind.terminals;j++)edges.add(new LightningEarthPath.Edge(new Terminal(id,0),new Terminal(id,j),g.kind.resistance));
                }else if(island.specs.get(e.getKey()).type().startsWith("conductor:"))
                    edges.add(new LightningEarthPath.Edge(new Terminal(e.getKey(),0),new Terminal(e.getKey(),1),.0004));
            }
        }
        return new LightningEarthPath(edges,ground);
    }
    /** One finite game disturbance attached to the existing island. A null
     * return is accepted only where an explicit physical earth return exists. */
    boolean lightning(Terminal a,Terminal b,boolean direct){
        if(dispatchFromCoordinator()){return ownerMutation(()->lightning(a,b,direct));}
        editable();var island=effectIsland(a);
        if(suspended(a.device())||island.lightning.size()>=4)return false;
        if(b==null&&!physicallyGrounded(island)||b!=null&&(a.equals(b)||effectIsland(b)!=island))return false;
        var profile=direct?io.github.jvfl2006.industrialelectrodynamics.physics.LightningGamePulse.DIRECT:
            io.github.jvfl2006.industrialelectrodynamics.physics.LightningGamePulse.NEARBY;
        var w=new EmbeddedLightningPulseWire(island.nodes.get(a),b==null?null:island.nodes.get(b),profile);
        island.network.addWire(w);island.network.setDirty();island.lightning.add(w);island.sampled=false;return true;
    }
    void stageLightning(Terminal a,Terminal b,boolean direct){
        Runnable apply=()->{if(validTransient(devices,a)&&(b==null||validTransient(devices,b)))lightning(a,b,direct);};
        if(dispatchFromCoordinator())authorityWorker.stage(apply);else apply.run();
    }
    boolean effectConnected(Terminal a,Terminal b){
        if(dispatchFromCoordinator()){
            var p=readProjection;if(p!=null){var island=p.effectIslands().get(a.device());return !p.status().faulted()&&island!=null&&island.equals(p.effectIslands().get(b.device()));}
            return ownerRead(()->effectConnected(a,b));}
        check();return !faulted&&byDevice.containsKey(a.device())&&byDevice.get(a.device())==byDevice.get(b.device());
    }
    boolean effectGrounded(Terminal a){
        if(dispatchFromCoordinator()){
            var p=readProjection;if(p!=null){var island=p.effectIslands().get(a.device());return !p.status().faulted()&&island!=null&&p.earthIslands().contains(island);}
            return ownerRead(()->effectGrounded(a));}
        check();var i=byDevice.get(a.device());return !faulted&&i!=null&&physicallyGrounded(i);
    }
    void monitorEffectTerminals(Collection<Terminal> terminals){
        if(dispatchFromCoordinator()){var detached_terminals=List.copyOf(terminals);authorityWorker.stage(()->monitorEffectTerminals(detached_terminals));return;}
        editable();var next=new LinkedHashSet<Terminal>(terminals);
        if(next.size()>4096)throw new IllegalArgumentException("effect terminal capacity");
        for(var t:next)validateTerminal(devices,t);
        effectMonitors.clear();effectMonitors.addAll(next);
        for(var i:islands)i.voltageSweep.clear();
    }
    OptionalDouble effectPeak(Terminal a,Terminal b){
        if(dispatchFromCoordinator()){return acceptedEffectPeak(a,b);}
        check();var i=effectIsland(a);
        if(faulted||!i.sampled||b==null&&!physicallyGrounded(i)||b!=null&&effectIsland(b)!=i)return OptionalDouble.empty();
        double v=i.nodes.get(a).getVoltage()-(b==null?0:i.nodes.get(b).getVoltage());
        double peak=i.voltageSweep.peak(a,b,v);
        return Double.isFinite(peak)?OptionalDouble.of(peak):OptionalDouble.empty();
    }
    OptionalDouble acceptedEffectPeak(Terminal a,Terminal b){
        if(!dispatchFromCoordinator())return effectPeak(a,b);
        var p=readProjection;if(p==null||p.status().faulted())return OptionalDouble.empty();
        var island=p.effectIslands().get(a.device());
        if(island==null||b==null&&!p.earthIslands().contains(island)||b!=null&&!island.equals(p.effectIslands().get(b.device())))return OptionalDouble.empty();
        var x=p.voltages().get(a);var y=b==null?Double.valueOf(0):p.voltages().get(b);
        if(x==null||y==null)return OptionalDouble.empty();
        var sweep=p.peaks().get(island);double value=sweep==null?x-y:sweep.peak(a,b,x-y);
        return Double.isFinite(value)?OptionalDouble.of(value):OptionalDouble.empty();
    }
    boolean acceptedArc(UUID id){
        if(!dispatchFromCoordinator())return hasArcEffect(id);
        var p=readProjection;return p!=null&&p.arcIds().contains(id);
    }
    void stageWorldArc(EmbeddedTransientEffects.ArcSpec spec){
        Runnable apply=()->{
            if(!validTransient(devices,spec.a())||spec.b()!=null&&!validTransient(devices,spec.b()))return;
            var island=effectIsland(spec.a());
            if(suspended(spec.a().device())||spec.b()!=null&&effectIsland(spec.b())!=island||spec.b()==null&&!physicallyGrounded(island))return;
            if(!island.effects.hasArc(spec.id())&&!island.sampled)return;
            try{arcEffect(spec);}catch(IllegalArgumentException ex){removeArcEffect(spec.id());}
        };
        if(dispatchFromCoordinator())authorityWorker.stage(apply);else apply.run();
    }
    void contactEffect(EmbeddedTransientEffects.ContactSpec spec){
        if(dispatchFromCoordinator()){authorityWorker.stage(()->contactEffect(spec));return;}
        editable();if(suspended(spec.ports().get(0).device()))return;var island=effectIsland(spec.ports().get(0));var nodes=new ArrayList<IElectricNode>();
        for(var t:spec.ports()){if(effectIsland(t)!=island)throw new IllegalArgumentException("cross-island contact unsupported");nodes.add(island.nodes.get(t));}
        if(spec.soil()>0&&!physicallyGrounded(island))throw new IllegalArgumentException("no verified earth return");
        for(var other:islands)if(other!=island&&other.effects.hasContact(spec.entity()))throw new IllegalArgumentException("contact identity in another island");
        if(island.effects.contact(spec,nodes,solvedTicks))island.sampled=false;
    }
    void arcEffect(EmbeddedTransientEffects.ArcSpec spec){
        if(dispatchFromCoordinator()){ownerCommand(()->arcEffect(spec),false);return;}
        editable();if(suspended(spec.a().device()))return;var i=effectIsland(spec.a());
        if(spec.b()!=null&&effectIsland(spec.b())!=i)throw new IllegalArgumentException("cross-island arc unsupported");
        if(spec.b()==null&&!physicallyGrounded(i))throw new IllegalArgumentException("no verified earth return");
        for(var other:islands)if(other!=i&&other.effects.hasArc(spec.id()))throw new IllegalArgumentException("arc identity in another island");
        var a=i.nodes.get(spec.a());var b=spec.b()==null?null:i.nodes.get(spec.b());
        if(!i.effects.hasArc(spec.id())&&!i.sampled)throw new IllegalStateException("arc needs converged voltage");
        double instant=a.getVoltage()-(b==null?0:b.getVoltage());
        if(i.effects.arc(spec,a,b,i.voltageSweep.peak(spec.a(),spec.b(),instant),solvedTicks))i.sampled=false;
    }
    boolean hasContactEffect(UUID id){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return p.contactIds().contains(id);return ownerRead(()->hasContactEffect(id));}check();return islands.stream().anyMatch(i->i.effects.hasContact(id));}
    boolean hasArcEffect(UUID id){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return p.arcIds().contains(id);return ownerRead(()->hasArcEffect(id));}check();return islands.stream().anyMatch(i->i.effects.hasArc(id));}
    void removeContactEffect(UUID id){
        if(dispatchFromCoordinator()){authorityWorker.stage(()->removeContactEffect(id));return;}editable();for(var i:islands)if(i.effects.hasContact(id)){i.effects.removeContact(id);i.sampled=false;}}
    void removeArcEffect(UUID id){
        if(dispatchFromCoordinator()){authorityWorker.stage(()->removeArcEffect(id));return;}editable();for(var i:islands)if(i.effects.hasArc(id)){i.effects.removeArc(id);i.sampled=false;}}
    List<DeviceEffect> drainDeviceEffects(){
        if(dispatchFromCoordinator()){return ownerRead(()->drainDeviceEffects());}check();var e=deviceEffects;deviceEffects=List.of();return e;}
    EmbeddedTransientEffects.Frame drainEffects(){
        if(dispatchFromCoordinator()){return ownerRead(()->drainEffects());}check();var f=effectFrame;effectFrame=new EmbeddedTransientEffects.Frame(List.of(),List.of());return f;}
    OptionalDouble voltage(Terminal a,Terminal b){
        if(dispatchFromCoordinator()){
            var p=readProjection;if(p!=null){
                validateTerminal(p.specs(),a);validateTerminal(p.specs(),b);
                var ia=p.effectIslands().get(a.device());var ib=p.effectIslands().get(b.device());
                var va=p.voltages().get(a);var vb=p.voltages().get(b);
                if(p.status().faulted()||ia==null||!ia.equals(ib)||va==null||vb==null)return OptionalDouble.empty();
                double v=va-vb;return Double.isFinite(v)?OptionalDouble.of(v):OptionalDouble.empty();
            }
            return ownerRead(()->voltage(a,b));
        }
        check();validateTerminal(devices,a);validateTerminal(devices,b);
        var i=byDevice.get(a.device());
        if(faulted||i!=byDevice.get(b.device())||!i.sampled)return OptionalDouble.empty();
        double v=i.nodes.get(a).getVoltage()-i.nodes.get(b).getVoltage();
        return Double.isFinite(v)?OptionalDouble.of(v):OptionalDouble.empty();
    }
    OptionalDouble cableCurrent(UUID id){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return p.currents().containsKey(id)?OptionalDouble.of(p.currents().get(id)):OptionalDouble.empty();return ownerRead(()->cableCurrent(id));}
        check();var c=cables.get(id);if(c==null)throw new IllegalArgumentException("unknown cable");
        var i=byDevice.get(c.a().device());
        if(faulted||!i.sampled)return OptionalDouble.empty();
        double v=i.branches.get(id).current();return Double.isFinite(v)?OptionalDouble.of(v):OptionalDouble.empty();
    }
    // Controls mutate the authoritative native model in place, retaining
    // accumulated energy, thermal damage and other unaffected model identities.
    private EmbeddedPersistentGridDevice model(UUID id){
        check();var island=byDevice.get(id);
        if(island==null)throw new IllegalArgumentException("unknown device "+id);
        return island.models.get(id);
    }
    record EnergyView(boolean enabled,boolean importMode,boolean fault,double stored,long exchangeTick,int used){
        int preview(int requested,boolean receive,long tick){
            if(!enabled||fault||receive!=importMode||requested<=0)return 0;
            int budget=UrbanEnergyBridge.MAX_FE_TICK-(exchangeTick==tick?used:0);
            int available=receive?(int)Math.floor(Math.max(0,UrbanEnergyBridge.CAPACITY-stored)/UrbanEnergyBridge.EFF):(int)Math.floor(Math.max(0,stored));
            return Math.max(0,Math.min(requested,Math.min(budget,available)));
        }
    }
    EnergyView energyView(UUID id){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null){var e=p.energy().get(id);if(e==null)throw new IllegalArgumentException("unknown energy bridge");return e;}return ownerRead(()->energyView(id));}
        var m=energyBridge(id);
        return new EnergyView(m.enabled,m.importMode,m.fault,m.stored,m.exchangeTick,m.used);
    }
    int exchangeEnergy(UUID id,int requested,boolean receive,boolean simulate,long tick){
        if(dispatchFromCoordinator()){return simulate?energyView(id).preview(requested,receive,tick):ownerMutation(()->exchangeEnergy(id,requested,receive,false,tick));}
        if(suspended(id))return 0;
        return energyBridge(id).exchange(requested,receive,simulate,tick);
    }
    // The coordinator reserves against its accepted ledger before staging this
    // command. Replay is ordered before any subsequent solve or owner mutation.
    void stageForgeEnergy(UUID id,int amount,boolean receive,long tick,EnergyView before,EnergyView after){
        Runnable apply=()->{
            if(!energyView(id).equals(before)||exchangeEnergy(id,amount,receive,false,tick)!=amount||!energyView(id).equals(after))
                throw new IllegalStateException("FE reservation replay mismatch "+id);
        };
        if(dispatchFromCoordinator())authorityWorker.stage(apply);
        else apply.run();
    }
    void stageLateForgeEnergy(UUID id,int amount,EnergyView before,EnergyView receipt,EnergyView after){
        Runnable apply=()->{
            if(!energyView(id).equals(before))throw new IllegalStateException("late FE replay base mismatch "+id);
            energyBridge(id).applyLateReceipt(amount,receipt);
            if(!energyView(id).equals(after))throw new IllegalStateException("late FE replay mismatch "+id);
        };
        if(dispatchFromCoordinator())authorityWorker.stage(apply);else apply.run();
    }
    record ForgeWindow(int limit,int traded,EnergyView before,EnergyView after){
        ForgeWindow trade(int count,EnergyView next){return new ForgeWindow(limit,traded+count,before,next);}
    }
    void openForgeWindows(Map<UUID,ForgeWindow> windows){
        check();for(var entry:windows.entrySet()){var w=entry.getValue();energyBridge(entry.getKey()).openWindow(w.limit(),w.before());}
    }
    void closeForgeWindows(Map<UUID,ForgeWindow> windows){
        if(dispatchFromCoordinator()){var detached=Map.copyOf(windows);ownerCommand(()->closeForgeWindows(detached),true);return;}
        check();for(var entry:windows.entrySet()){var w=entry.getValue();energyBridge(entry.getKey()).closeWindow(w.limit(),w.traded(),w.after());}
    }
    private record ReadProjection(Status status,Map<UUID,Device> specs,Map<UUID,Device> states,
            Map<Long,UUID> positions,Map<UUID,Cable> cables,Map<UUID,List<UUID>> adjacent,
            Map<UUID,PhysicalCableSnapshot> physical,Map<UUID,NativeCableViewState> views,
            Map<UUID,RemoteCableThermal.State> heat,Map<UUID,CableSample> samples,
            Map<UUID,Double> currents,Set<UUID> suspended,int suspendedIslands,int terminals,
            Map<UUID,EnergyView> energy,TickWorkload workload,Map<UUID,Object> lifetimes,
            Map<UUID,CompoundTag> panels,Map<UUID,Double> reactions,Set<UUID> phaseRedstone,
            Map<UUID,Integer> effectIslands,Set<Integer> earthIslands,List<NativeEarthTopology.Contact> metal,
            Map<UUID,List<Terminal>> contacts,Map<Terminal,Double> voltages,Map<Integer,NativeVoltageSweep.Snapshot> peaks,Set<UUID> arcIds,
            Map<UUID,io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess.SourceObservation> sources,
            Map<UUID,io.github.jvfl2006.industrialelectrodynamics.api.DeviceReadAccess.DeviceObservation> observations,
            Map<UUID,io.github.jvfl2006.industrialelectrodynamics.api.DeviceReadAccess.NumericalDiagnostic> diagnostics,LightningEarthPath lightningPath,Map<UUID,CompoundTag> instrumentReadings,Map<UUID,CableReading> meterReadings,Map<UUID,Double> fields,
            Map<UUID,Integer> generatorGroups,Map<UUID,Integer> windingTurns,Set<UUID> contactIds,
            int metalCount,int meshCount,boolean activeConverged,boolean allConverged,boolean timelineActive){}
    private volatile ReadProjection readProjection;
    private volatile ReadProjection lastAcceptedRead;
    void restoreAcceptedReadBeforeSubmit(){
        if(Thread.currentThread()!=coordinator)throw new IllegalStateException("grid coordinator required");
        if(readProjection==null)readProjection=lastAcceptedRead;
    }
    private ReadProjection buildReadProjection(List<Device> states,List<CapturedCable> captured){
        if(authorityWorker==null)return null;
        var stateMap=new LinkedHashMap<UUID,Device>();for(var d:states)stateMap.put(d.id(),d);
        var blocked=new HashSet<UUID>();var effectIslands=new HashMap<UUID,Integer>();var earthIslands=new HashSet<Integer>();
        int index=0;var voltages=new HashMap<Terminal,Double>();var peaks=new HashMap<Integer,NativeVoltageSweep.Snapshot>();var arcIds=new HashSet<UUID>();var contactIds=new HashSet<UUID>();int metalCount=0,meshCount=0;
        for(var i:islands){
            int key=index++;
            for(var id:i.specs.keySet())effectIslands.put(id,key);
            if(physicallyGrounded(i))earthIslands.add(key);
            arcIds.addAll(i.effects.arcIds());contactIds.addAll(i.effects.contactIds());metalCount+=i.metalContacts.size();meshCount+=i.meshContacts.size();if(i.sampled)peaks.put(key,i.voltageSweep.freeze());
            if(i.sampled)for(var entry:i.nodes.entrySet()){double v=entry.getValue().getVoltage();if(Double.isFinite(v))voltages.put(entry.getKey(),v);}
            if(i.specs.keySet().stream().anyMatch(suspendedDevices::contains))blocked.addAll(i.specs.keySet());
        }
        var pc=new LinkedHashMap<UUID,PhysicalCableSnapshot>();var views=new LinkedHashMap<UUID,NativeCableViewState>();
        var currents=new HashMap<UUID,Double>();
        for(var entry:captured){
            var id=entry.spec().id();
            if(entry.thermal()!=null){
                var physical=new PhysicalCableSnapshot(id,entry.spec().resistance(),entry.thermal(),entry.visual());
                pc.put(id,physical);
                if(entry.installation()!=null)views.put(id,new NativeCableViewState(id,entry.installation(),physical));
            }
            var current=cableCurrent(id);if(current.isPresent())currents.put(id,current.getAsDouble());
        }
        var energy=new LinkedHashMap<UUID,EnergyView>();
        for(var d:devices.values())if(d.type().equals(UrbanEnergyBridge.TYPE))energy.put(d.id(),energyView(d.id()));
        var sources=new HashMap<UUID,io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess.SourceObservation>();
        var observations=new HashMap<UUID,io.github.jvfl2006.industrialelectrodynamics.api.DeviceReadAccess.DeviceObservation>();
        var diagnostics=new HashMap<UUID,io.github.jvfl2006.industrialelectrodynamics.api.DeviceReadAccess.NumericalDiagnostic>();
        var instrumentReadings=new HashMap<UUID,CompoundTag>();for(var island:islands)for(var entry:island.instruments.entrySet())instrumentReadings.put(entry.getKey(),entry.getValue().read(lastTick).copy());
        var meterReadings=new HashMap<UUID,CableReading>();meters.forEach((id,m)->{if(m.reading!=null)meterReadings.put(id,m.reading);});
        var fields=new HashMap<UUID,Double>();
        if(publishedGroupSource!=devices){
            var groups=new HashMap<UUID,Integer>();NativeGeneratorTopology.groups(devices.values()).forEach((id,group)->groups.put(id,group.windings().size()));
            publishedGroups=Map.copyOf(groups);publishedTurns=NativeWindingTopology.visualTurns(devices.values());publishedGroupSource=devices;
        }
        var panels=new HashMap<UUID,CompoundTag>();var reactions=new HashMap<UUID,Double>();var phaseRedstone=new HashSet<UUID>();
        for(var d:devices.values()){
            var id=d.id();var type=d.type();
            if(!type.equals(NativeCableJunction.TYPE)){
                if(type.equals("source")){var source=observeSource(id);sources.put(id,source);observations.put(id,DeviceObservationMapper.source(source));}
                else observations.put(id,observeDevice(id));
                if(blocked.contains(id))numericalDiagnostic(id).ifPresent(value->diagnostics.put(id,value));
            }
            if(type.equals("phase:SOURCE")&&phaseRedstoneStart(id))phaseRedstone.add(id);
            if(EmbeddedGeneratorDevices.output(type))reactions.put(id,generatorReaction(id));
            if(model(id) instanceof EmbeddedGeneratorDevices.Winding)fields.put(id,generatorField(id));
            if(!blocked.contains(id)&&supportsLivePanel(id,type))panels.put(id,livePanel(id).copy());
        }
        return new ReadProjection(status(),stableSpecs(),
            Collections.unmodifiableMap(stateMap),byPosition,stableCables(),cableIdsByDevice,
            Map.copyOf(pc),Map.copyOf(views),Map.copyOf(thermal),Map.copyOf(lastCableSamples),
            Map.copyOf(currents),Set.copyOf(blocked),suspendedIslandCount(),terminalCount(),
            Map.copyOf(energy),lastWorkload,Map.copyOf(cableLifetimes),Map.copyOf(panels),Map.copyOf(reactions),Set.copyOf(phaseRedstone),Map.copyOf(effectIslands),Set.copyOf(earthIslands),List.copyOf(worldMetal),Map.copyOf(worldContacts),Map.copyOf(voltages),Map.copyOf(peaks),Set.copyOf(arcIds),Map.copyOf(sources),Map.copyOf(observations),Map.copyOf(diagnostics),lightningEarthPath(),Map.copyOf(instrumentReadings),Map.copyOf(meterReadings),Map.copyOf(fields),publishedGroups,publishedTurns,Set.copyOf(contactIds),metalCount,meshCount,activeIslandsConvergedLastTick(),allIslandsConvergedLastTick(),timelineActive());
    }
    UrbanEnergyBridge.Model energyBridge(UUID id){var m=model(id);if(!(m instanceof UrbanEnergyBridge.Model bridge))throw new IllegalArgumentException("not energy bridge");return bridge;}
    int generatorGroupSize(UUID id){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return p.generatorGroups().getOrDefault(id,1);return ownerRead(()->generatorGroupSize(id));}check();var g=NativeGeneratorTopology.groups(devices.values()).get(id);return g==null?1:g.windings().size();}
    int generatorConnectorGroupSize(UUID id){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null){var d=p.specs().get(id);if(d==null)return 0;var target=p.positions().get(d.state().getCompound("IEDGenerator").getLong("target"));return target==null?0:p.generatorGroups().getOrDefault(target,0);}return ownerRead(()->generatorConnectorGroupSize(id));}check();var d=devices.get(id);if(d==null)return 0;var target=byPosition.get(d.state().getCompound("IEDGenerator").getLong("target"));if(target==null)return 0;var group=NativeGeneratorTopology.groups(devices.values()).get(target);return group==null?0:group.windings().size();}
    void clearGeneratorSamples(){
        if(dispatchFromCoordinator()){ownerCommand(()->clearGeneratorSamples(),false);return;}editable();driveSamples.clear();committedGeneratorReactions.clear();for(var d:devices.values())if(EmbeddedGeneratorDevices.output(d.type())){var m=model(d.id());if(m instanceof EmbeddedAcGenerator ac)ac.clearMechanicalSample();else ((EmbeddedGeneratorDevices.Commutator)m).clearMechanicalSample();}}
    void applyGeneratorInputs(Collection<NativeOwnedGrid.GeneratorInput> drives,
            Collection<NativeOwnedGrid.GeneratorAux> auxiliary){
        if(dispatchFromCoordinator()){
            var detachedDrives=List.copyOf(drives);var detachedAux=List.copyOf(auxiliary);
            authorityWorker.stage(()->applyGeneratorInputs(detachedDrives,detachedAux));return;
        }
        editable();clearGeneratorSamples();
        for(var a:auxiliary){
            if(a.rheostat()){double arm=livePanel(a.id()).getDouble("arm");generatorArm(a.id(),Math.max(0,Math.min(1,arm+a.value())));}
            else generatorStack(a.id(),a.value());
        }
        for(var d:drives){
            generatorDriveExcited(d.id(),d.rpm(),d.inertia(),d.field(),d.resistance(),d.excitation());
            if(d.thermal()!=null)generatorThermal(d.id(),d.thermal());
        }
    }
    void generatorDrive(UUID id,double rpm,double inertia,double field,double r){
        if(dispatchFromCoordinator()){ownerCommand(()->generatorDrive(id,rpm,inertia,field,r),false);return;}generatorDriveExcited(id,rpm,inertia,field,r,Map.of());}
    void generatorDriveExcited(UUID id,double rpm,double inertia,double field,double r,Map<UUID,Double> excitation){
        if(dispatchFromCoordinator()){var detached_excitation=Map.copyOf(excitation);ownerCommand(()->generatorDriveExcited(id,rpm,inertia,field,r,detached_excitation),false);return;}
        editable();var m=model(id);
        if(m instanceof EmbeddedAcGenerator ac)ac.mechanicalSample(rpm,inertia,field,r);
        else ((EmbeddedGeneratorDevices.Commutator)m).mechanicalSample(rpm,inertia,field,r);
        driveSamples.put(id,new DriveSample(rpm,inertia,field,r,Map.copyOf(excitation)));
    }
    void generatorThermal(UUID id,io.github.jvfl2006.industrialelectrodynamics.physics.IndustrialCollectorThermal thermal){
        if(dispatchFromCoordinator()){ownerCommand(()->generatorThermal(id,thermal),false);return;}editable();if(model(id) instanceof EmbeddedAcGenerator ac)ac.configureThermal(thermal);}
    double generatorReaction(UUID id){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return p.reactions().getOrDefault(id,0d);return ownerRead(()->generatorReaction(id));}var m=model(id);if(suspended(id))return 0;var savedReaction=committedGeneratorReactions.get(id);return savedReaction!=null?savedReaction:m instanceof EmbeddedAcGenerator ac?ac.reactionTorque():((EmbeddedGeneratorDevices.Commutator)m).reactionTorque();}
    double generatorField(UUID id){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return p.fields().getOrDefault(id,0d);return ownerRead(()->generatorField(id));}return suspended(id)?0:((EmbeddedGeneratorDevices.Winding)model(id)).solvedField();}
    void generatorArm(UUID id,double arm){
        if(dispatchFromCoordinator()){ownerCommand(()->generatorArm(id,arm),true);return;}editable();((EmbeddedGeneratorDevices.Rheostat)model(id)).setArm(arm);}
    void generatorStack(UUID id,double base){
        if(dispatchFromCoordinator()){ownerCommand(()->generatorStack(id,base),true);return;}editable();((EmbeddedGeneratorDevices.CarbonPile)model(id)).setBase(base);}
    void generatorTrim(UUID id,double trim){
        if(dispatchFromCoordinator()){ownerCommand(()->generatorTrim(id,trim),true);return;}editable();((EmbeddedGeneratorDevices.CarbonPile)model(id)).setTrim(trim);}
    void armTeslaRF(UUID id,double demandW){
        if(dispatchFromCoordinator()){authorityWorker.stage(()->armTeslaRF(id,demandW));return;}editable();if(!(model(id) instanceof EmbeddedTeslaDevice tesla))throw new IllegalArgumentException("not a Tesla controller");tesla.model.armRF(demandW);invalidateSamples(id);}
    Map<UUID,Double> settleTeslaRF(Map<UUID,Boolean> validated){
        if(dispatchFromCoordinator()){var detached=Map.copyOf(validated);return ownerMutation(()->settleTeslaRF(detached));}
        var result=new LinkedHashMap<UUID,Double>();
        validated.forEach((id,valid)->result.put(id,settleTeslaRF(id,valid)));
        return Map.copyOf(result);
    }
    double settleTeslaRF(UUID id,boolean targetStillValid){
        if(dispatchFromCoordinator()){return ownerMutation(()->settleTeslaRF(id,targetStillValid));}editable();if(!(model(id) instanceof EmbeddedTeslaDevice tesla))throw new IllegalArgumentException("not a Tesla controller");return tesla.model.settleRF(targetStillValid);}
    void commandTesla(UUID id,boolean enable){
        if(dispatchFromCoordinator()){ownerCommand(()->commandTesla(id,enable),true);return;}
        editable();if(!(model(id) instanceof EmbeddedTeslaDevice device))throw new IllegalArgumentException("not a Tesla controller");
        device.model.command(enable);invalidateSamples(id);
    }
    void commandSwitch(UUID id,boolean close,boolean reset,double amps){
        if(dispatchFromCoordinator()){ownerCommand(()->commandSwitch(id,close,reset,amps),true);return;}
        editable();if(!(model(id) instanceof EmbeddedPersistentGridSeriesDevice device))throw new IllegalArgumentException("not a switch");
        device.command(close,reset,amps);invalidateSamples(id);
    }
    void linkPilot(UUID id,UUID target){
        if(dispatchFromCoordinator()){ownerCommand(()->linkPilot(id,target),true);return;}
        editable();
        if(!(model(id) instanceof EmbeddedPersistentGridSeriesDevice p)||!p.kind.pilot()||!(model(target) instanceof EmbeddedPersistentGridSeriesDevice b)||!b.kind.breaker())
            throw new IllegalArgumentException("Expected pilot and breaker");
        var a=devices.get(id);var z=devices.get(target);
        if(net.minecraft.core.BlockPos.of(a.position()).distSqr(net.minecraft.core.BlockPos.of(z.position()))>4096)throw new IllegalArgumentException("Pilot link too distant");
        p.pilotLink().putLong("pilotTarget",z.position());p.pilotLink().putUUID("IEDPilotTargetId",target);
    }
    private EmbeddedPersistentGridSeriesDevice pilotTarget(EmbeddedPersistentGridSeriesDevice p,boolean bindLegacy){
        var n=p.pilotLink();if(!n.contains("pilotTarget",4))return null;
        var id=byPosition.get(n.getLong("pilotTarget"));if(id==null)return null;
        if(n.hasUUID("IEDPilotTargetId")&&!id.equals(n.getUUID("IEDPilotTargetId")))return null;
        if(!(model(id) instanceof EmbeddedPersistentGridSeriesDevice b)||!b.kind.breaker())return null;
        if(bindLegacy&&!n.hasUUID("IEDPilotTargetId"))n.putUUID("IEDPilotTargetId",id);
        return b;
    }
    /** Commit the virtual equipment trip after successful microsteps, never
     * during matrix evaluation. Unrelated islands retain their solver state. */
    private void tripSupervisorInsulation(){
        var next=new LinkedHashMap<UUID,Device>();var affected=new LinkedHashSet<UUID>();
        for(var entry:devices.values()){
            if(!entry.type().equals("supervisor")||suspended(entry.id()))continue;
            var device=(EmbeddedSupervisorDevice)model(entry.id());
            if(!device.insulationTripPending())continue;
            next.put(entry.id(),new Device(entry.id(),entry.position(),entry.type(),device.tripInsulation()));
            affected.add(entry.id());
        }
        if(!affected.isEmpty()){
            var all=new LinkedHashMap<>(devices);all.putAll(next);
            replaceMany(all,new LinkedHashMap<>(cables),affected,false);
        }
    }
    private void tripLinkedPilots(){
        for(var entry:devices.values())if(entry.type().equals("grid:PILOT")&&!suspended(entry.id())){
            var p=(EmbeddedPersistentGridSeriesDevice)model(entry.id());var b=pilotTarget(p,true);
            if(b!=null&&p.pilotTripped()&&!b.apiPanel().getBoolean("tripped")){var target=byPosition.get(p.pilotLink().getLong("pilotTarget"));if(!suspended(target)){b.trip();invalidateSamples(target);}}
        }
    }
    void configureSourceEarth(UUID id,boolean grounded,double quality){
        if(dispatchFromCoordinator()){ownerCommand(()->configureSourceEarth(id,grounded,quality),true);return;}
        editable();if(!Double.isFinite(quality)||quality<0||quality>1)throw new IllegalArgumentException("invalid source earth quality");
        if(!(model(id) instanceof EmbeddedPersistentGridDevice.Source source))throw new IllegalArgumentException("not a programmable source");
        var spec=devices.get(id);var current=source.saved.getCompound("IEDSource");
        boolean was=!current.contains("EarthReference")||current.getBoolean("EarthReference");
        if(was==grounded){
            if(Double.compare(SourceEarthReference.quality(current),quality)==0)return;
            source.earthSample(quality);if(!physicallyGrounded(byDevice.get(id)))byDevice.get(id).effects.close();invalidateSamples(id);return;
        }
        var state=source.snapshot();var n=state.getCompound("IEDSource");n.putBoolean("EarthReference",grounded);n.putDouble("EarthQuality",quality);
        var next=new LinkedHashMap<>(devices);next.put(id,new Device(id,spec.position(),spec.type(),state));replace(next,new LinkedHashMap<>(cables),id);
    }
    void stageEnvironment(Runnable input){
        Runnable guarded=()->{
            try{input.run();}
            catch(IllegalArgumentException|NoSuchElementException ex){
                com.mojang.logging.LogUtils.getLogger().warn("IED rejected stale environmental sample",ex);
            }
        };
        if(dispatchFromCoordinator())authorityWorker.stage(guarded);else guarded.run();
    }
    void updateSwitchWeather(UUID id,boolean wet){
        if(dispatchFromCoordinator()){ownerCommand(()->updateSwitchWeather(id,wet),true);return;}
        editable();if(!(model(id) instanceof EmbeddedPersistentGridSeriesDevice device)||!device.kind.airSwitch)throw new IllegalArgumentException("not an air switch");
        device.weather(wet);invalidateSamples(id);
    }
    void updateGround(UUID id,GroundElectrodeState sample){
        if(dispatchFromCoordinator()){ownerCommand(()->updateGround(id,sample),true);return;}
        editable();Objects.requireNonNull(sample);
        if(!(model(id) instanceof EmbeddedPersistentGridSeriesDevice electrode)||electrode.kind!=GridKind.GROUND)
            throw new IllegalArgumentException("not a ground electrode");
        electrode.electrode=sample;
        if(!physicallyGrounded(byDevice.get(id)))byDevice.get(id).effects.close();
        invalidateSamples(id);
    }
    int meshContactCount(){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return p.meshCount();return ownerRead(()->meshContactCount());}check();return islands.stream().mapToInt(i->i.meshContacts.size()).sum();}
    void configureSource(UUID id,io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings settings){
        if(dispatchFromCoordinator()){ownerCommand(()->configureSource(id,settings),true);return;}
        editable();
        if(!(model(id) instanceof EmbeddedPersistentGridDevice.Source source))
            throw new IllegalArgumentException("not a programmable source");
        source.model.configure(settings);
        invalidateSamples(id);
    }
    void configureResistor(UUID id,double resistance){
        if(dispatchFromCoordinator()){ownerCommand(()->configureResistor(id,resistance),true);return;}
        editable();
        if(!(model(id) instanceof EmbeddedPersistentGridDevice.Resistor resistor))
            throw new IllegalArgumentException("not a configurable resistor");
        resistor.model.configure(resistance);
        invalidateSamples(id);
    }
    void configureReactive(UUID id,double value,double resistance){
        if(dispatchFromCoordinator()){ownerCommand(()->configureReactive(id,value,resistance),true);return;}
        editable();if(!(model(id) instanceof EmbeddedPersistentGridDevice.Reactive reactive))throw new IllegalArgumentException("not a reactive component");
        reactive.configure(value,resistance);invalidateSamples(id);
    }
    void sampleSupervisorServices(UUID id,int units){
        if(dispatchFromCoordinator()){authorityWorker.stage(()->sampleSupervisorServices(id,units));return;}
        editable();if(model(id) instanceof EmbeddedSupervisorDevice supervisor)supervisor.sampleServices(units);
    }
    boolean phaseRedstoneStart(UUID id){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return p.phaseRedstone().contains(id);return ownerRead(()->phaseRedstoneStart(id));}return model(id) instanceof EmbeddedPersistentGridDevice.Phase phase&&phase.model.redstoneStart();}
    void samplePhaseRedstone(UUID id,boolean powered){
        if(dispatchFromCoordinator()){authorityWorker.stage(()->samplePhaseRedstone(id,powered));return;}
        editable();if(model(id) instanceof EmbeddedPersistentGridDevice.Phase phase)phase.model.sampleRedstone(powered);
    }
    void sampleCellAmbient(UUID id,double celsius){
        if(dispatchFromCoordinator()){authorityWorker.stage(()->sampleCellAmbient(id,celsius));return;}
        editable();if(model(id) instanceof EmbeddedCellPackDevice cell)cell.setAmbient(celsius);
    }
    static boolean batteryType(String type){try{return LabKind.valueOf(type).battery();}catch(IllegalArgumentException ex){return false;}}
    void configureBattery(UUID id,CompoundTag config,boolean creative,boolean operator){
        if(dispatchFromCoordinator()){var detached_config=config.copy();ownerCommand(()->configureBattery(id,detached_config,creative,operator),true);return;}
        editable();var m=model(id);
        if(m instanceof EmbeddedCellPackDevice cell)cell.configure(config.copy(),creative,operator,!incidentCables(id).isEmpty());
        else if(m instanceof EmbeddedPersistentGridDevice.Battery b)b.configureBattery(config.copy(),creative,operator,!incidentCables(id).isEmpty());
        else throw new IllegalArgumentException("not a battery");invalidateSamples(id);
    }
    void batteryStock(UUID id,int[] stock,boolean depositing){
        if(dispatchFromCoordinator()){var detached_stock=stock.clone();ownerCommand(()->batteryStock(id,detached_stock,depositing),true);return;}
        editable();var m=model(id);
        if(m instanceof EmbeddedCellPackDevice cell)cell.stock(stock,depositing);
        else if(m instanceof EmbeddedPersistentGridDevice.Battery b)b.stock(stock,depositing);
        else throw new IllegalArgumentException("not a battery");
    }
    static boolean supportsFamilyPanel(String type){
        return type.startsWith("urban_transformer:")||type.equals(UrbanEnergyBridge.TYPE)||type.equals(UrbanDistributionBoard.TYPE)||type.equals("MULTIMETER")||type.startsWith("hvdc:")||EmbeddedGeneratorDevices.acOutput(type)||type.equals("supervisor")||type.equals("tesla")||type.equals("lead_charger")||type.startsWith("cell_charger:")||type.startsWith("phase:")||type.startsWith("converter:")||type.startsWith("protection:")||type.startsWith("transformer:");
    }
    private Device unformedSupervisor(Device spec){
        var m=(EmbeddedSupervisorDevice)model(spec.id());var root=m.snapshot();var n=root.getCompound("IEDSupervisor");
        double loss=m.energy();if(!Double.isFinite(loss))throw new IllegalStateException("invalid magnetic energy");
        n.putDouble("structureLossJ",n.getDouble("structureLossJ")+loss);
        SupervisorSettings.remember(n);
        for(var key:List.of("coils","path","reinforcements","root","history","effectiveSegments","minimumLanes","solidCoreCells","reinforcementCount","activeOuterCells","volumeCells","supportCells","magneticCycles","branchedReluctance","fluxAreaLanes","independentPaths","coupledModes","windingExtensions","IEDFootprint"))n.remove(key);
        n.putBoolean("formed",false);n.putBoolean("bound",false);n.putInt("segments",0);
        if(root.contains("IEDFootprint",9))root.put("IEDFootprint",PersistentGridFootprint.read(root).masterOnly().write());
        return new Device(spec.id(),spec.position(),spec.type(),root);
    }
    private void invalidateRemovedWindings(LinkedHashMap<UUID,Device> next,Collection<UUID> removed){
        if(removed.isEmpty())return;
        for(var d:List.copyOf(next.values()))if(d.type().equals("supervisor")&&!Collections.disjoint(NativeWindingTopology.members(d.state()),removed))next.put(d.id(),unformedSupervisor(d));
    }
    boolean supervisorWired(UUID id){
        if(dispatchFromCoordinator()){
            var p=readProjection;if(p!=null){var d=p.specs().get(id);if(d==null)return false;
                if(!p.adjacent().getOrDefault(id,List.of()).isEmpty())return true;
                return NativeWindingTopology.members(d.state()).stream().anyMatch(member->!p.adjacent().getOrDefault(member,List.of()).isEmpty());
            }return ownerRead(()->supervisorWired(id));}
        if(!incidentCables(id).isEmpty())return true;
        for(var member:NativeWindingTopology.members(devices.get(id).state()))if(!incidentCables(member).isEmpty())return true;return false;
    }
    int windingVisual(UUID id){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return p.windingTurns().getOrDefault(id,100);return ownerRead(()->windingVisual(id));}return NativeWindingTopology.turns(this,id);}
    void updateSupervisorStructure(UUID id,NativeSupervisorStructure.Candidate candidate){
        if(dispatchFromCoordinator()){ownerCommand(()->updateSupervisorStructure(id,candidate),true);return;}
        editable();var spec=devices.get(id);if(spec==null||!spec.type().equals("supervisor"))throw new IllegalArgumentException("not supervisor");
        var root=deviceState(id);var n=root.getCompound("IEDSupervisor");
        if(candidate==null&&!n.getBoolean("formed"))return;
        Device nextSpec;
        if(candidate==null)nextSpec=unformedSupervisor(spec);
        else{
            if(n.getBoolean("formed")||candidate.footprint().master()!=spec.position()||!NativeSupervisorStructure.fits(candidate,n))throw new IllegalArgumentException("invalid supervisor formation");
            for(var other:devices.values())if(!other.id().equals(id)&&other.type().equals("supervisor")&&other.state().getCompound("IEDSupervisor").getBoolean("formed")&&other.state().contains("IEDFootprint",9)&&candidate.footprint().overlaps(PersistentGridFootprint.read(other.state())))throw new IllegalArgumentException("magnetic structure already owned");
            n.merge(SupervisorSettings.restore(n,candidate.layout()));n.remove(SupervisorSettings.KEY);n.put("IEDFootprint",candidate.footprint().write());root.put("IEDFootprint",candidate.footprint().write());
            nextSpec=new Device(id,spec.position(),spec.type(),root);
        }
        var next=new LinkedHashMap<>(devices);next.put(id,nextSpec);replace(next,new LinkedHashMap<>(cables),id);
    }
    boolean hvdcCanClaim(UUID id,PersistentGridFootprint layout){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return p.specs().values().stream().noneMatch(other->!other.id().equals(id)&&!other.type().equals(NativeCableJunction.TYPE)&&layout.overlaps(PersistentGridFootprint.read(other.state())));return ownerRead(()->hvdcCanClaim(id,layout));}for(var other:devices.values())if(!other.id().equals(id)&&!other.type().equals(NativeCableJunction.TYPE)&&layout.overlaps(PersistentGridFootprint.read(other.state())))return false;return true;}
    void updateHvdcStructure(UUID id,PersistentGridFootprint layout){
        if(dispatchFromCoordinator()){ownerCommand(()->updateHvdcStructure(id,layout),true);return;}
        editable();var spec=devices.get(id);if(spec==null||!spec.type().startsWith("hvdc:"))throw new IllegalArgumentException("not HVDC");
        var root=deviceState(id);var n=root.getCompound("IEDHvdc");var previous=PersistentGridFootprint.read(root);
        if(layout==null&&!n.getBoolean("formed"))return;
        if(layout!=null&&(n.getBoolean("formed")||n.getDouble("storedJ")>1||!incidentCables(id).isEmpty()))throw new IllegalArgumentException("Disconnect and discharge before forming station");
        var fp=layout==null?previous.masterOnly():layout;
        if(fp.master()!=spec.position())throw new IllegalArgumentException("HVDC footprint identity");
        if(layout!=null&&!hvdcCanClaim(id,layout))throw new IllegalArgumentException("Module already owned");
        n.putBoolean("formed",layout!=null);n.putBoolean("enabled",false);
        if(layout==null){n.remove("IEDFootprint");n.putString("fault","STRUCTURE LOST");}else n.put("IEDFootprint",fp.write());
        root.put("IEDHvdc",n);if(layout==null)EmbeddedHvdcConverter.retireInterfaces(HvdcRating.valueOf(spec.type().substring(5)),root);
        root.put("IEDFootprint",fp.write());
        var next=new LinkedHashMap<>(devices);next.put(id,new Device(id,spec.position(),spec.type(),root));replace(next,new LinkedHashMap<>(cables),id);
    }
    void updateTeslaStructure(UUID id,TeslaStructure.Layout layout,PersistentGridFootprint footprint){
        if(dispatchFromCoordinator()){ownerCommand(()->updateTeslaStructure(id,layout,footprint),true);return;}
        editable();var spec=devices.get(id);if(spec==null||!spec.type().equals("tesla"))throw new IllegalArgumentException("not Tesla");
        var device=(EmbeddedTeslaDevice)model(id);var root=device.snapshot();var n=root.getCompound("IEDTesla");
        if(layout==null&&!n.getBoolean("formed"))return;
        if(layout!=null&&(n.getBoolean("formed")||device.model.controller.enabled()||device.model.controller.snapshot().storedJ()>1e-3))throw new IllegalArgumentException("Tesla must discharge before forming");
        var fp=layout==null?PersistentGridFootprint.read(root).masterOnly():Objects.requireNonNull(footprint);
        if(fp.master()!=spec.position())throw new IllegalArgumentException("Tesla footprint identity");
        // Settle any reserved RF energy before discarding a model. Preserve the
        // old configuration and stored energy on break, so it decays normally.
        var candidate=new TeslaGridModel(root,true);candidate.command(false);root=candidate.snapshot(root);n=root.getCompound("IEDTesla");
        if(layout!=null){
            var design=new io.github.jvfl2006.industrialelectrodynamics.physics.TeslaDesign(layout.radius(),layout.secondary(),n.getInt("p"),n.getInt("s"),n.getDouble("trim"));
            if(!candidate.controller.reconfigure(design.config(n.getDouble("power"))))throw new IllegalStateException("Tesla reconfiguration");
            TeslaGridModel.writeElectrical(n,candidate.controller,candidate.input);
            n.putLong("center",layout.center().asLong());n.putInt("radius",layout.radius());n.putInt("sections",layout.secondary());n.put("IEDFootprint",fp.write());
        }else for(var key:List.of("center","radius","sections","IEDFootprint"))n.remove(key);
        n.putBoolean("formed",layout!=null);n.putBoolean("enabled",false);root.put("IEDFootprint",fp.write());
        var next=new LinkedHashMap<>(devices);next.put(id,new Device(id,spec.position(),spec.type(),root));replace(next,new LinkedHashMap<>(cables),id);
    }
    void updateTransformerStructure(UUID id,NativeTransformerStructure.Layout layout){
        if(dispatchFromCoordinator()){ownerCommand(()->updateTransformerStructure(id,layout),true);return;}
        editable();var spec=devices.get(id);if(spec==null||!spec.type().equals("transformer:modular"))throw new IllegalArgumentException("not a modular transformer");
        var root=deviceState(id);var n=root.getCompound("IEDTransformer");var previous=PersistentGridFootprint.read(root);
        if(layout==null&&!n.getBoolean("formed"))return;
        if(layout!=null&&(!incidentCables(id).isEmpty()||n.getBoolean("formed")))throw new IllegalArgumentException("Disconnect before forming a different core");
        if(layout!=null&&layout.footprint().master()!=spec.position())throw new IllegalArgumentException("transformer footprint identity");
        var oldDesign=EmbeddedPersistentGridDevice.transformerDesign(root,true);
        if(oldDesign!=null){var history=n.getCompound("dynamics");double loss=.5*(oldDesign.primaryLeakage()*Math.pow(history.getDouble("pI"),2)+oldDesign.secondaryLeakage()*Math.pow(history.getDouble("sI"),2)+oldDesign.magnetizing()*Math.pow(history.getDouble("mI"),2));if(!Double.isFinite(loss))throw new IllegalStateException("invalid core energy");n.putDouble("structureLossJ",n.getDouble("structureLossJ")+loss);}
        n.put("dynamics",new CompoundTag());n.putBoolean("formed",layout!=null);
        var fp=layout==null?previous.masterOnly():layout.footprint();root.put("IEDFootprint",fp.write());
        if(layout==null){for(var key:List.of("w","h","pc","sc","IEDFootprint"))n.remove(key);}
        else {n.putInt("w",layout.width());n.putInt("h",layout.height());n.putInt("pc",layout.primary());n.putInt("sc",layout.secondary());n.put("IEDFootprint",fp.write());}
        var next=new LinkedHashMap<>(devices);next.put(id,new Device(id,spec.position(),spec.type(),root));replace(next,new LinkedHashMap<>(cables),id);
    }
    void configureFamily(UUID id,CompoundTag config){
        if(dispatchFromCoordinator()){var detached_config=config.copy();ownerCommand(()->configureFamily(id,detached_config),true);return;}
        editable();Objects.requireNonNull(config);
        var spec=devices.get(id);
        if(spec==null||!supportsFamilyPanel(spec.type()))throw new IllegalArgumentException("unsupported native family");
        var m=model(id);var type=spec.type();
        // Pi-model changes rebuild only a disconnected line, transactionally.
        // Do not mutate the live model until the replacement circuit binds.
        if(type.equals("supervisor")){
            if(supervisorWired(id)||((EmbeddedSupervisorDevice)m).energy()>1e-4)throw new IllegalArgumentException("Disconnect and discharge before changing windings");
            var root=m.snapshot();var n=root.getCompound("IEDSupervisor");
            if(config.getBoolean("resetInsulation")){
                if(!n.getBoolean("insulationTripped"))throw new IllegalArgumentException("No virtual insulation trip");
                n.remove("insulationTripped");n.remove("insulationPeak");n.remove("insulationTripWinding");n.remove("history");
            }else if(config.getBoolean("select")){
                root=unformedSupervisor(spec).state();n=root.getCompound("IEDSupervisor");n.remove(SupervisorSettings.KEY);
                if(config.getBoolean("auto"))n.remove("selected");else n.putLong("selected",config.getLong("root"));
            }else if(config.contains("windingIndex")){
                if(!n.getBoolean("formed")||!config.contains("windingIndex",3)||!config.contains("windingPos",4)||!config.contains("windingSections",3)||(!config.contains("windingTurns",3)&&!config.contains("insulationClass",8)&&!config.contains("conductorMm2",99)))
                    throw new IllegalArgumentException("Incomplete winding edit");
                var coils=n.getList("coils",10);int index=config.getInt("windingIndex");
                if(index<0||index>=coils.size())throw new IllegalArgumentException("Unknown winding");
                var coil=coils.getCompound(index);int turns=config.getInt("windingTurns");
                if(coil.getLong("pos")!=config.getLong("windingPos")||coil.getInt("sections")!=config.getInt("windingSections"))
                    throw new IllegalArgumentException("Winding changed; reopen supervisor");
                if(config.contains("windingTurns",3)){
                    if(turns<10||turns>NativeWindingTopology.capacity(coil))throw new IllegalArgumentException("Winding turns exceed assembled capacity");
                    coil.putInt("turnsOverride",turns);
                }
                if(config.contains("insulationClass",8))coil.putString("insulationClass",ElectricalClass.valueOf(config.getString("insulationClass")).name());
                if(config.contains("conductorMm2",99))coil.putDouble("conductorMm2",config.getDouble("conductorMm2"));
                n.putDouble("structureLossJ",n.getDouble("structureLossJ")+((EmbeddedSupervisorDevice)m).energy());n.remove("history");
            }else{
                double p=config.getDouble("p"),s=config.getDouble("s");
                if(!Double.isFinite(p)||!Double.isFinite(s)||p!=(int)p||s!=(int)s||p<10||s<10||p>WindingGeometry.MAX_TURNS||s>WindingGeometry.MAX_TURNS)throw new IllegalArgumentException("Invalid supervisor turns");
                n.putInt("p",(int)p);n.putInt("s",(int)s);n.remove(SupervisorSettings.KEY);
                for(var tag:n.getList("coils",10))((CompoundTag)tag).remove("turnsOverride");
                n.putDouble("structureLossJ",n.getDouble("structureLossJ")+((EmbeddedSupervisorDevice)m).energy());n.remove("history");
            }
            new EmbeddedSupervisorDevice(root); // validate candidate before publishing
            var next=new LinkedHashMap<>(devices);next.put(id,new Device(id,spec.position(),type,root));replace(next,new LinkedHashMap<>(cables),id);
        }else if(type.startsWith("urban_transformer:")&&config.getBoolean("configure")){
            if(config.getBoolean("reset")||!incidentCables(id).isEmpty())throw new IllegalArgumentException("Disconnect transformer before configuration");
            var root=((UrbanPoleTransformer.Model)m).reconfigured(config);
            EmbeddedPersistentGridDevice.create(type,root);
            var next=new LinkedHashMap<>(devices);next.put(id,new Device(id,spec.position(),type,root));replace(next,new LinkedHashMap<>(cables),id);
        }else if(type.startsWith("transformer:")){
            if(!incidentCables(id).isEmpty()||m.apiPanel().getDouble("energy")>1e-5)throw new IllegalArgumentException("Disconnect and discharge before changing turns");
            var nextState=m.snapshot();var t=nextState.getCompound("IEDTransformer");
            double p=config.getDouble("p"),s=config.getDouble("s");int limit=type.equals("transformer:modular")?200:800;
            if(!Double.isFinite(p)||!Double.isFinite(s)||p!=(int)p||s!=(int)s||p<10||s<10||p>limit||s>limit)throw new IllegalArgumentException("Invalid transformer turns");
            t.putInt("p",(int)p);t.putInt("s",(int)s);t.put("dynamics",new CompoundTag());
            var next=new LinkedHashMap<>(devices);next.put(id,new Device(id,spec.position(),type,nextState));
            replace(next,new LinkedHashMap<>(cables),id);
        }else if(type.equals("phase:LINE")){
            if(!incidentCables(id).isEmpty())throw new IllegalArgumentException("Disconnect line before modifying its pi model");
            var candidate=EmbeddedPersistentGridDevice.create(type,m.snapshot());
            candidate.configurePanel(config.copy());
            var next=new LinkedHashMap<>(devices);
            next.put(id,new Device(id,spec.position(),type,candidate.snapshot()));
            replace(next,new LinkedHashMap<>(cables),id);
        }else{
            m.configurePanel(config.copy());
            invalidateSamples(id);
        }
    }
    private void invalidateSamples(UUID id){
        var island=byDevice.get(id);island.sampled=false;island.voltageSweep.clear();island.closeInstruments();
        for(var cable:island.cables.keySet()){
            lastCableSamples.remove(cable);
            var meter=meters.get(cable);if(meter!=null)meter.reset();
        }
    }
    io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess.SourceObservation observeSource(UUID id){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return p.sources().getOrDefault(id,io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess.SourceObservation.unavailable());return ownerRead(()->observeSource(id));}
        var m=model(id);
        if(faulted||suspended(id)||!(m instanceof EmbeddedPersistentGridDevice.Source source))
            return io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess.SourceObservation.unavailable();
        return SourceObservationMapper.observe(source.model,residency(id));
    }
    private io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess.Residency residency(UUID id){
        return resident.contains(id)?io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess.Residency.LOADED:
            byDevice.get(id).sampled?io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess.Residency.DETACHED_CONNECTED:
            io.github.jvfl2006.industrialelectrodynamics.api.ElectricalReadAccess.Residency.DETACHED_PENDING;
    }
    io.github.jvfl2006.industrialelectrodynamics.api.DeviceReadAccess.DeviceObservation observeDevice(UUID id){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null)return p.observations().getOrDefault(id,io.github.jvfl2006.industrialelectrodynamics.api.DeviceReadAccess.DeviceObservation.unavailable());return ownerRead(()->observeDevice(id));}
        var m=model(id);
        if(faulted||suspended(id))return io.github.jvfl2006.industrialelectrodynamics.api.DeviceReadAccess.DeviceObservation.unavailable();
        if(m instanceof EmbeddedPersistentGridDevice.Source)return DeviceObservationMapper.source(observeSource(id));
        var spec=devices.get(id);
        return DeviceObservationMapper.panel(DeviceObservationMapper.kindId(spec.type()),
            EmbeddedPersistentGridDevice.terminals(spec.type()),residency(id),m.apiPanel());
    }
    private boolean supportsLivePanel(UUID id,String type){
        var m=model(id);
        return m instanceof EmbeddedPersistentGridDevice.Source||m instanceof EmbeddedPersistentGridDevice.Resistor||
            m instanceof EmbeddedPersistentGridSeriesDevice||m instanceof EmbeddedPersistentGridDevice.Reactive||
            EmbeddedGeneratorDevices.supports(type)||supportsFamilyPanel(type)||batteryType(type)||
            type.startsWith("conductor:")||type.startsWith("coil:")||type.equals("EXPERIMENTAL_RECORDER")||
            type.equals("QUALITY_RECORDER")||type.equals("MULTIMETER")||type.equals("AMMETER")||type.equals("OSCILLOSCOPE");
    }
    CompoundTag acceptedPanel(UUID id){
        if(dispatchFromCoordinator()){
            var p=readProjection;
            if(p!=null){
                var panel=p.panels().get(id);if(panel!=null)return panel.copy();
                if(p.suspended().contains(id)){var unavailable=new CompoundTag();unavailable.putBoolean("numericalSuspended",true);return unavailable;}
                throw new IllegalArgumentException("accepted panel unavailable");
            }
        }
        return livePanel(id);
    }
    CompoundTag livePanel(UUID id){
        if(dispatchFromCoordinator()){if(readProjection!=null)return acceptedPanel(id);return ownerRead(()->livePanel(id));}
        var m=model(id);
        if(faulted)throw new IllegalStateException("native grid unavailable");
        if(m instanceof EmbeddedPersistentGridDevice.Source source){var t=PanelData.source(source.model);var n=source.saved.getCompound("IEDSource");t.putBoolean("earthReference",!n.contains("EarthReference")||n.getBoolean("EarthReference"));t.putDouble("earthQuality",SourceEarthReference.quality(n));return t;}
        if(m instanceof EmbeddedPersistentGridDevice.Resistor resistor)return PanelData.resistor(LabKind.valueOf(devices.get(id).type()),resistor.model);
        var type=devices.get(id).type();
        if(m instanceof EmbeddedPersistentGridSeriesDevice series){
            var t=series.livePanel();
            if(series.kind.pilot()){
                var n=series.pilotLink();if(n.contains("pilotTarget",4))t.putString("pilotTarget",net.minecraft.core.BlockPos.of(n.getLong("pilotTarget")).toShortString());
                var b=pilotTarget(series,false);if(b!=null){var panel=b.apiPanel();t.putBoolean("pilotAvailable",true);t.putBoolean("pilotClosed",panel.getBoolean("closed"));t.putBoolean("pilotTripped",panel.getBoolean("tripped"));}
            }return t;
        }
        if(m instanceof EmbeddedPersistentGridDevice.Reactive){var t=m.apiPanel();t.putString("kind",LabKind.valueOf(type).id);return t;}
        if(type.startsWith("urban_transformer:")){var t=m.apiPanel();t.putBoolean("wired",!incidentCables(id).isEmpty());return t;}
        if(type.equals("supervisor"))return m.livePanel(supervisorWired(id));
        if(EmbeddedGeneratorDevices.supports(type)||supportsFamilyPanel(type)||batteryType(type)||type.startsWith("conductor:")||type.startsWith("coil:"))return m.livePanel(!incidentCables(id).isEmpty());
        if(type.equals("EXPERIMENTAL_RECORDER")||type.equals("QUALITY_RECORDER")||type.equals("MULTIMETER")||type.equals("AMMETER")||type.equals("OSCILLOSCOPE"))return m.apiPanel();
        throw new IllegalStateException("native live panel not implemented for "+devices.get(id).type());
    }
    CompoundTag deviceState(UUID id){
        if(dispatchFromCoordinator()){var p=readProjection;if(p!=null){var d=p.states().get(id);if(d==null)throw new IllegalArgumentException("unknown device");return d.state();}return ownerRead(()->deviceState(id));}
        check();var i=byDevice.get(id);if(i==null)throw new IllegalArgumentException("unknown device");
        if(faulted)throw new IllegalStateException("faulted grid cannot checkpoint");
        return i.models.get(id).snapshot().copy();
    }
    /** Accepted persistent projection. Device NBT remains defensive until its
     * families expose typed snapshots; cable/geometry/history records are
     * detached immutable values. Never retain a model, island or world reference. */
    private record CapturedCable(Cable spec,RemoteCableThermal.State thermal,
                                 CableVisual visual,CableSavedState installation,
                                 EmbeddedCableDynamics.State reactive){
        CompoundTag write(){
            var c=spec;var t=new CompoundTag();t.putUUID("Id",c.id());t.putUUID("A",c.a().device());t.putInt("ATerm",c.a().index());
            t.putUUID("B",c.b().device());t.putInt("BTerm",c.b().index());t.putDouble("R",c.resistance());
            if(thermal!=null)t.put("Thermal",EmbeddedCableThermal.save(thermal));
            if(visual!=null)t.put("Visual",visual.write());
            if(installation!=null)t.put("Installation",installation.write());
            if(reactive!=null)t.put("Reactive",reactive.save());
            return t;
        }
    }
    static final class CheckpointFrame {
        private final List<Device> devices;
        private final List<CapturedCable> cables;
        private final List<Device> forgeDevices;
        private final Map<Long,Device> projection;
        private final CompoundTag metadata;
        private final Set<UUID> blockedFe;
        private ReadProjection read;
        private CheckpointFrame(List<Device> devices,List<CapturedCable> cables,CompoundTag metadata,Set<UUID> blockedFe){
            this.devices=List.copyOf(devices);this.cables=List.copyOf(cables);this.metadata=metadata;this.blockedFe=Set.copyOf(blockedFe);
            var positions=new HashMap<Long,Device>();var forge=new ArrayList<Device>();
            for(var d:devices){
                if(d.type().equals(UrbanEnergyBridge.TYPE))forge.add(d);
                if(NativeCableJunction.TYPE.equals(d.type()))continue;
                if(positions.put(d.position(),d)!=null)throw new IllegalArgumentException("duplicate projected device position");
            }
            projection=Map.copyOf(positions);forgeDevices=List.copyOf(forge);
        }
        List<Device> forgeDevices(){return forgeDevices;}
        boolean forgeBlocked(UUID id){return blockedFe.contains(id);}
        Optional<CompoundTag> project(long position,UUID device,String kind){
            var d=projection.get(position);
            if(d==null)return Optional.empty();
            if(!d.id().equals(device)||!d.type().equals(kind))throw new IllegalStateException("stale native device projection");
            return Optional.of(d.state());
        }
        CompoundTag materialize(){
            var out=metadata.copy();var ds=new ListTag();
            for(var d:devices){var t=new CompoundTag();t.putUUID("Id",d.id());t.putLong("Pos",d.position());t.putString("Type",d.type());t.put("State",d.state());ds.add(t);}
            out.put("Devices",ds);var cs=new ListTag();
            for(var c:cables)cs.add(c.write());
            out.put("Cables",cs);return out;
        }
    }
    CheckpointFrame captureCheckpoint(){
        if(dispatchFromCoordinator()){return ownerRead(()->captureCheckpoint());}
        return captureCheckpoint(true);
    }
    CheckpointFrame captureDeferredCheckpoint(){return captureCheckpoint(false);}
    void acceptDeferredCheckpoint(CheckpointFrame frame){
        if(Thread.currentThread()!=coordinator)throw new IllegalStateException("grid coordinator required");
        readProjection=frame.read;lastAcceptedRead=frame.read;
    }
    private CheckpointFrame captureCheckpoint(boolean publish){
        check();if(faulted)throw new IllegalStateException("faulted grid cannot checkpoint");
        var ds=new ArrayList<Device>(devices.size());
        for(var d:devices.values()){
            var model=byDevice.get(d.id()).models.get(d.id());
            ds.add(new Device(d.id(),d.position(),d.type(),model.snapshot()));
        }
        var cs=new ArrayList<CapturedCable>(cables.size());
        for(var c:cables.values()){
            var id=c.id();var line=byDevice.get(c.a().device()).reactiveCables.get(id);
            cs.add(new CapturedCable(c,thermal.get(id),geometry.get(id),
                installations.containsKey(id)?cableView(id).orElseThrow().installation():null,
                line==null?null:line.state()));
        }
        var out=new CompoundTag();out.putInt("Schema",SCHEMA);out.putDouble("RetiredCableReactiveJ",retiredCableReactiveJ);
        if(!suspendedDevices.isEmpty()){
            var suspended=new ListTag();
            suspendedDevices.stream().sorted().forEach(id->suspended.add(net.minecraft.nbt.NbtUtils.createUUID(id)));
            out.put("NumericallySuspended",suspended);
        }
        if(!numericalDiagnostics.isEmpty()){
            var diagnostics=new ListTag();
            numericalDiagnostics.keySet().stream().sorted().forEach(id->{
                var d=numericalDiagnostics.get(id);var tag=new CompoundTag();
                tag.putUUID("Device",id);tag.putUUID("Representative",d.representative());tag.putString("Reason",d.reason());
                tag.putLong("Tick",d.gameTick());tag.putInt("Planned",d.plannedSubsteps());tag.putInt("Attempted",d.attemptedSubsteps());
                tag.putInt("Iterations",d.iterations());if(d.residual().isPresent())tag.putDouble("Residual",d.residual().getAsDouble());
                var equipment=new ListTag();for(var name:d.equipment())equipment.add(net.minecraft.nbt.StringTag.valueOf(name));
                tag.put("Equipment",equipment);tag.putString("Recovery",d.recovery());diagnostics.add(tag);
            });
            out.put("NumericalDiagnostics",diagnostics);
        }
        var blockedFe=new HashSet<UUID>();
        for(var d:ds)if(d.type().equals(UrbanEnergyBridge.TYPE)&&suspended(d.id()))blockedFe.add(d.id());
        var frame=new CheckpointFrame(ds,cs,out,blockedFe);
        frame.read=buildReadProjection(ds,cs);if(publish){readProjection=frame.read;lastAcceptedRead=frame.read;}
        return frame;
    }
    CompoundTag save(){
        if(dispatchFromCoordinator()){return ownerRead(()->save());}return captureCheckpoint().materialize();}
    static EmbeddedPermanentGrid restore(CompoundTag in){
        if(!in.contains("Schema",Tag.TAG_INT)||in.getInt("Schema")!=SCHEMA
            ||!(in.get("Devices") instanceof ListTag ds)||!(in.get("Cables") instanceof ListTag cs))
            throw new IllegalArgumentException("invalid grid checkpoint schema");
        var d=new ArrayList<Device>();var c=new ArrayList<Cable>();var heat=new HashMap<UUID,RemoteCableThermal.State>();var visuals=new HashMap<UUID,CableVisual>();var installs=new HashMap<UUID,CableSavedState>();var lineHistory=new HashMap<UUID,EmbeddedCableDynamics.State>();
        for(var elem:ds){
            if(!(elem instanceof CompoundTag t)||!t.hasUUID("Id")||!t.contains("Pos",Tag.TAG_LONG)||!t.contains("Type",Tag.TAG_STRING)||!t.contains("State",Tag.TAG_COMPOUND))
                throw new IllegalArgumentException("invalid device checkpoint");
            d.add(new Device(t.getUUID("Id"),t.getLong("Pos"),t.getString("Type"),t.getCompound("State")));
        }
        for(var elem:cs){
            if(!(elem instanceof CompoundTag t)||!t.hasUUID("Id")||!t.hasUUID("A")||!t.hasUUID("B")||!t.contains("ATerm",Tag.TAG_INT)||!t.contains("BTerm",Tag.TAG_INT)||!t.contains("R",Tag.TAG_DOUBLE))
                throw new IllegalArgumentException("invalid cable checkpoint");
            c.add(new Cable(t.getUUID("Id"),new Terminal(t.getUUID("A"),t.getInt("ATerm")),new Terminal(t.getUUID("B"),t.getInt("BTerm")),t.getDouble("R")));
            if(t.contains("Thermal")){if(!t.contains("Thermal",Tag.TAG_COMPOUND))throw new IllegalArgumentException("invalid thermal tag");heat.put(t.getUUID("Id"),EmbeddedCableThermal.load(t.getCompound("Thermal")));}
            if(t.contains("Visual")){if(!t.contains("Visual",Tag.TAG_COMPOUND)||!heat.containsKey(t.getUUID("Id")))throw new IllegalArgumentException("visual without thermal state");var v=CableVisual.read(t.getCompound("Visual"));if(!v.id().equals(t.getUUID("Id")))throw new IllegalArgumentException("visual identity");visuals.put(v.id(),v);}
            if(t.contains("Reactive")){if(!t.contains("Reactive",10)||!visuals.containsKey(t.getUUID("Id"))||heat.get(t.getUUID("Id")).profile().legacy())throw new IllegalArgumentException("invalid reactive cable state");lineHistory.put(t.getUUID("Id"),EmbeddedCableDynamics.State.load(t.getCompound("Reactive")));}
            if(t.contains("Installation")){if(!t.contains("Installation",Tag.TAG_COMPOUND)||!visuals.containsKey(t.getUUID("Id")))throw new IllegalArgumentException("installation without physical view");installs.put(t.getUUID("Id"),CableSavedState.read(t.getCompound("Installation")));}
        }
        var result=new EmbeddedPermanentGrid();
        try{result.importAll(d,c);for(var e:heat.entrySet())result.attachThermal(e.getKey(),e.getValue());result.geometry.putAll(visuals);for(var e:installs.entrySet())result.attachInstallation(new NativeCableViewState(e.getKey(),e.getValue(),result.physicalCable(e.getKey()).orElseThrow()));
            result.retiredCableReactiveJ=in.getDouble("RetiredCableReactiveJ");if(!Double.isFinite(result.retiredCableReactiveJ)||result.retiredCableReactiveJ<0)throw new IllegalArgumentException("invalid retired cable energy");
            result.installCableDynamics(lineHistory,true);
            if(in.contains("NumericallySuspended")){
                if(!(in.get("NumericallySuspended") instanceof ListTag suspended))throw new IllegalArgumentException("invalid suspension checkpoint");
                for(var elem:suspended){
                    UUID id=net.minecraft.nbt.NbtUtils.loadUUID(elem);
                    if(!result.devices.containsKey(id)||!result.suspendedDevices.add(id))throw new IllegalArgumentException("unknown or duplicate suspended device");
                }
            }
            if(in.contains("NumericalDiagnostics")){
                if(!(in.get("NumericalDiagnostics") instanceof ListTag entries))throw new IllegalArgumentException("invalid diagnostic checkpoint");
                for(var elem:entries){
                    if(!(elem instanceof CompoundTag tag)||!tag.hasUUID("Device")||!tag.hasUUID("Representative")
                       ||!tag.contains("Reason",8)||!tag.contains("Tick",4)||!tag.contains("Planned",3)||!tag.contains("Attempted",3)
                       ||!tag.contains("Iterations",3)||!tag.contains("Equipment",9)||!tag.contains("Recovery",8)
                       ||(tag.contains("Residual")&&!tag.contains("Residual",6)))throw new IllegalArgumentException("invalid diagnostic record");
                    UUID id=tag.getUUID("Device");if(!result.suspendedDevices.contains(id))throw new IllegalArgumentException("diagnostic without suspension");
                    var equipment=new ArrayList<String>();var names=tag.getList("Equipment",8);
                    if(names.size()!=((ListTag)tag.get("Equipment")).size()||names.size()>8)throw new IllegalArgumentException("invalid diagnostic equipment");
                    for(int j=0;j<names.size();j++)equipment.add(names.getString(j));
                    var diagnostic=new io.github.jvfl2006.industrialelectrodynamics.api.DeviceReadAccess.NumericalDiagnostic(
                      tag.getUUID("Representative"),tag.getString("Reason"),tag.getLong("Tick"),tag.getInt("Planned"),tag.getInt("Attempted"),
                      tag.getInt("Iterations"),tag.contains("Residual",6)?OptionalDouble.of(tag.getDouble("Residual")):OptionalDouble.empty(),equipment,tag.getString("Recovery"));
                    if(result.numericalDiagnostics.putIfAbsent(id,diagnostic)!=null)throw new IllegalArgumentException("duplicate diagnostic");
                }
            }
            return result;}catch(RuntimeException|LinkageError ex){result.close();throw ex;}
    }
    @Override public void close(){
        if(dispatchFromCoordinator()){ownerCommand(this::close,true);return;}
        check();if(numericalWorkers!=null)numericalWorkers.shutdown();if(timelineActive())timeline.finish("PARTIAL: grid closed");for(var i:islands)i.close();islands=List.of();byDevice=Map.of();byPosition=Map.of();cableIdsByDevice=Map.of();closed=true;
    }
}

