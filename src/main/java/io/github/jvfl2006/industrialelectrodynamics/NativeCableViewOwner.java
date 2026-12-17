package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;

/** Server-thread bridge from a vanilla entity to the independent saved graph.
 * Construct only after exclusive electrical authority is established.
 * No network ticking, no legacy owner, no implicit creation on attachment. */
final class NativeCableViewOwner {
    static final class Lease {
        private final UUID id;
        private final Object lifetime;
        private Lease(UUID id,Object lifetime){this.id=id;this.lifetime=lifetime;}
    }
    private final EmbeddedGridSavedData data;
    private final Runnable changed;
    private final java.util.function.Consumer<UUID> retired;
    private boolean closed;
    boolean available(){return !closed;}
    void close(){closed=true;leases.clear();}
    private void check(){if(closed)throw new IllegalStateException("native cable owner closed");}
    private final Map<UUID,Lease> leases=new HashMap<>();
    NativeCableViewOwner(EmbeddedGridSavedData data){this(data,()->{});}
    NativeCableViewOwner(EmbeddedGridSavedData data,Runnable changed){this(data,changed,id->{});}
    NativeCableViewOwner(EmbeddedGridSavedData data,Runnable changed,java.util.function.Consumer<UUID> retired){this.data=Objects.requireNonNull(data);this.changed=Objects.requireNonNull(changed);this.retired=Objects.requireNonNull(retired);}
    private EmbeddedPermanentGrid grid(){return data.grid();}
    private boolean matches(NativeCableViewState state){
        var g=grid();var spec=g.cableSpec(state.id());if(spec.isEmpty()||g.physicalCable(state.id()).isEmpty())return false;
        var install=state.installation();
        try{return spec.get().a().equals(g.resolveCableEndpoint(install.a()))&&spec.get().b().equals(g.resolveCableEndpoint(install.b()));}
        catch(IllegalArgumentException ex){return false;}
    }
    void install(NativeCableViewState view){
        install(view,()->true);
    }
    /** Publish the resident view before committing the graph checkpoint. On rejection,
     * remove the provisional edge and invalidate any lease obtained by the publisher. */
    boolean install(NativeCableViewState view,java.util.function.BooleanSupplier publish){grid().awaitEditBoundary();
        check();Objects.requireNonNull(publish);
        var g=grid();var old=view.installation();
        var a=g.resolveCableEndpoint(old.a());var b=g.resolveCableEndpoint(old.b());
        for(var c:g.incidentCables(a.device()))if(c.a().equals(a)&&c.b().equals(b)||c.a().equals(b)&&c.b().equals(a))throw new IllegalArgumentException("duplicate physical path");
        data.connectPhysical(new EmbeddedPermanentGrid.Cable(view.id(),a,b,view.physical().resistance()),view.physical());
        boolean accepted=false;
        try{
            data.attachInstallation(view);
            accepted=publish.getAsBoolean();
        }finally{
            if(!accepted){leases.remove(view.id());data.disconnectPhysical(view.id());}
        }
        if(accepted)changed.run();
        return accepted;
    }
    /** New player-created routed stub, with its open end and physical branch
     * admitted together. Roll back both if the projection cannot be spawned. */
    boolean installOpen(NativeCableViewState view,EmbeddedPermanentGrid.Device open,java.util.function.BooleanSupplier publish){grid().awaitEditBoundary();
        check();Objects.requireNonNull(publish);var g=grid();
        if(!NativeCableJunction.endpoint(open).equals(view.installation().b())||!view.visual().routed()||
            !NativeCableJunction.point(open).equals(view.visual().b())||g.deviceSpec(open.id()).isPresent()||
            g.cableSpec(view.id()).isPresent()||view.physical().thermal().conductorFailed())
            throw new IllegalArgumentException("invalid new open cable");
        var a=g.resolveCableEndpoint(view.installation().a());var b=new EmbeddedPermanentGrid.Terminal(open.id(),0);
        data.editTopology(List.of(),List.of(),List.of(open),List.of(new EmbeddedPermanentGrid.Cable(view.id(),a,b,view.physical().resistance())));
        boolean accepted=false;
        try{
            g.attachPhysical(view.physical());data.attachInstallation(view);
            accepted=publish.getAsBoolean();
        }finally{
            if(!accepted){leases.remove(view.id());data.editTopology(List.of(),List.of(view.id()),List.of(),List.of());}
        }
        if(accepted)changed.run();
        return accepted;
    }
    Lease attach(NativeCableViewState view){
        check();
        if(!matches(view))throw new IllegalArgumentException("cable view does not match persistent edge");
        var installed=grid().cableView(view.id()).orElseThrow(()->new IllegalArgumentException("unverified cable installation"));
        if(!installed.installation().a().equals(view.installation().a())||!installed.installation().b().equals(view.installation().b()))throw new IllegalArgumentException("installation identity mismatch");
        var old=leases.get(view.id());if(owns(old))throw new IllegalStateException("cable view already attached");
        var lease=new Lease(view.id(),grid().cableLifetime(view.id()));leases.put(view.id(),lease);return lease;
    }
    boolean owns(Lease lease){return !closed&&lease!=null&&leases.get(lease.id)==lease&&grid().cableLifetime(lease.id)==lease.lifetime;}
    void forgetRemoved(UUID id){
        check();if(grid().cableSpec(id).isPresent())throw new IllegalStateException("cannot forget live cable");leases.remove(id);
    }
    boolean detach(Lease lease){if(lease==null||leases.get(lease.id)!=lease)return false;leases.remove(lease.id);return true;}
    Optional<NativeCableViewState> snapshot(Lease lease){return owns(lease)?grid().cableView(lease.id):Optional.empty();}
    boolean recolor(Lease lease,int color){grid().awaitEditBoundary();if(!owns(lease))return false;data.recolorCable(lease.id,color);changed.run();return true;}
    OptionalDouble current(Lease lease){
        if(!owns(lease)||grid().cableSpec(lease.id).isEmpty())return OptionalDouble.empty();
        var current=grid().cableCurrent(lease.id);return current.isPresent()?current:grid().lastThermalSample(lease.id).map(s->OptionalDouble.of(s.amps())).orElseGet(OptionalDouble::empty);
    }
    record Cut(net.minecraft.resources.ResourceLocation item,io.github.jvfl2006.industrialelectrodynamics.physics.CableCut result){}
    Optional<Cut> cut(Lease lease,boolean properTool,float threshold){grid().awaitEditBoundary();
        var view=snapshot(lease);if(view.isEmpty()||view.get().physical().thermal().conductorFailed())return Optional.empty();
        var amps=current(lease);if(amps.isEmpty())return Optional.empty();
        var install=view.get().installation();var result=io.github.jvfl2006.industrialelectrodynamics.physics.CableCut.calculate(install.count(),amps.getAsDouble(),threshold,properTool);
        return destroy(lease)?Optional.of(new Cut(install.item(),result)):Optional.empty();
    }
    boolean split(Lease lease,NativeCableSplit plan){grid().awaitEditBoundary();
        if(!owns(lease)||!lease.id.equals(plan.original.id()))return false;
        grid().splitPhysical(plan);leases.remove(lease.id);retired.accept(lease.id);changed.run();return true;
    }
    boolean cutSegment(Lease lease,NativeCableSplit.SegmentCut plan){grid().awaitEditBoundary();
        if(!owns(lease)||!lease.id.equals(plan.original().id())||current(lease).isEmpty())return false;
        grid().cutPhysical(plan);leases.remove(lease.id);retired.accept(lease.id);changed.run();return true;
    }
    boolean merge(Lease first,Lease second,NativeCableSplit.Merge plan){grid().awaitEditBoundary();
        if(!owns(first)||!owns(second)||first==second||!first.id.equals(plan.first().id())||!second.id.equals(plan.second().id()))return false;
        grid().mergePhysical(plan);leases.remove(first.id);leases.remove(second.id);
        retired.accept(first.id);retired.accept(second.id);changed.run();return true;
    }
    private final Set<UUID> inFlight=new HashSet<>();
    boolean busy(Lease lease){return lease!=null&&inFlight.contains(lease.id);}
    private boolean submit(NativeAuthoritySavedData authority,Lease lease,java.util.function.Consumer<EmbeddedPermanentGrid> operation,
                           java.util.function.Consumer<RuntimeException> complete){
        if(!owns(lease)||!inFlight.add(lease.id))return false;
        boolean queued=authority.queueEdit(g->{
            if(g.cableLifetime(lease.id)!=lease.lifetime)throw new IllegalArgumentException("cable identity changed before edit");
            operation.accept(g);
        },error->{inFlight.remove(lease.id);complete.accept(error);});
        if(!queued)inFlight.remove(lease.id);
        return queued;
    }
    boolean queueReplace(NativeAuthoritySavedData authority,List<Lease> old,java.util.function.Consumer<EmbeddedPermanentGrid> operation,
                         java.util.function.Consumer<RuntimeException> complete){
        var selected=List.copyOf(old);
        if(selected.isEmpty()||selected.stream().anyMatch(l->!owns(l)||busy(l))||selected.stream().map(l->l.id).distinct().count()!=selected.size())return false;
        selected.forEach(l->inFlight.add(l.id));
        boolean queued=authority.queueEdit(g->{
            for(var l:selected)if(g.cableLifetime(l.id)!=l.lifetime)throw new IllegalArgumentException("cable identity changed before edit");
            operation.accept(g);
        },error->{
            for(var l:selected){inFlight.remove(l.id);if(error==null){leases.remove(l.id);retired.accept(l.id);}}
            complete.accept(error);
        });
        if(!queued)selected.forEach(l->inFlight.remove(l.id));return queued;
    }
    boolean queueInstall(NativeAuthoritySavedData authority,NativeCableViewState view,EmbeddedPermanentGrid.Device open,
                         java.util.function.Consumer<RuntimeException> complete){
        check();var install=view.installation();var current=grid();
        var a=current.resolveCableEndpoint(install.a());
        var b=open==null?current.resolveCableEndpoint(install.b()):new EmbeddedPermanentGrid.Terminal(open.id(),0);
        if(open!=null&&(!NativeCableJunction.endpoint(open).equals(install.b())||!view.visual().routed()||!NativeCableJunction.point(open).equals(view.visual().b())))return false;
        return authority.queueEdit(g->{
            if(!a.equals(g.resolveCableEndpoint(install.a()))||open==null&&!b.equals(g.resolveCableEndpoint(install.b())))throw new IllegalArgumentException("endpoint identity changed");
            if(g.cableSpec(view.id()).isPresent()||open!=null&&g.deviceSpec(open.id()).isPresent())throw new IllegalArgumentException("cable identity already used");
            for(var c:g.incidentCables(a.device()))if(c.a().equals(a)&&c.b().equals(b)||c.a().equals(b)&&c.b().equals(a))throw new IllegalArgumentException("duplicate physical path");
            var edge=new EmbeddedPermanentGrid.Cable(view.id(),a,b,view.physical().resistance());
            if(open==null)g.connectPhysical(edge,view.physical());
            else {g.editTopology(List.of(),List.of(),List.of(open),List.of(edge));g.attachPhysical(view.physical());}
            try{g.attachInstallation(view);}
            catch(RuntimeException ex){g.disconnect(view.id());throw ex;}
        },complete);
    }
    boolean queueRecolor(NativeAuthoritySavedData authority,Lease lease,int color,java.util.function.Consumer<RuntimeException> complete){
        return submit(authority,lease,g->g.recolorCable(lease.id,color),complete);
    }
    boolean queueCut(NativeAuthoritySavedData authority,Lease lease,boolean properTool,float threshold,
                     java.util.function.BiConsumer<Cut,RuntimeException> complete){
        var receipt=new java.util.concurrent.atomic.AtomicReference<Cut>();
        return submit(authority,lease,g->{
            var view=g.cableView(lease.id).orElseThrow();
            if(view.physical().thermal().conductorFailed())throw new IllegalArgumentException("failed cable");
            var amps=g.cableCurrent(lease.id);
            if(amps.isEmpty())amps=g.lastThermalSample(lease.id).map(s->OptionalDouble.of(s.amps())).orElseGet(OptionalDouble::empty);
            if(amps.isEmpty())throw new IllegalArgumentException("cable current not yet sampled");
            var install=view.installation();
            var cut=io.github.jvfl2006.industrialelectrodynamics.physics.CableCut.calculate(install.count(),amps.getAsDouble(),threshold,properTool);
            g.disconnect(lease.id);receipt.set(new Cut(install.item(),cut));
        },error->{
            if(error==null){leases.remove(lease.id);retired.accept(lease.id);}
            complete.accept(receipt.get(),error);
        });
    }
    boolean queueEntityRemoval(NativeAuthoritySavedData authority,Lease lease){
        if(!owns(lease))return false;
        // The entity is already being destroyed by vanilla. This cleanup is
        // ordered after any in-flight replacement but never waits for it.
        boolean queued=authority.queueEdit(g->{
            if(g.cableLifetime(lease.id)==lease.lifetime)g.disconnect(lease.id);
        },error->{if(error==null){leases.remove(lease.id,lease);if(grid().cableSpec(lease.id).isEmpty())retired.accept(lease.id);}});
        if(queued)detach(lease);return queued;
    }
    boolean queueDestroy(NativeAuthoritySavedData authority,Lease lease,java.util.function.Consumer<RuntimeException> complete){
        return submit(authority,lease,g->g.disconnect(lease.id),error->{
            if(error==null){leases.remove(lease.id);retired.accept(lease.id);}
            complete.accept(error);
        });
    }
    boolean destroy(Lease lease){grid().awaitEditBoundary();
        if(!owns(lease))return false;
        if(grid().cableSpec(lease.id).isEmpty()||grid().physicalCable(lease.id).isEmpty()){detach(lease);return false;}
        data.disconnectPhysical(lease.id);leases.remove(lease.id);retired.accept(lease.id);changed.run();return true;
    }
}

