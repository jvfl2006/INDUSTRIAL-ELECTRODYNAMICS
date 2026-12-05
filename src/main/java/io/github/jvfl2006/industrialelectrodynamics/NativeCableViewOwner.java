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
    private final Map<UUID,Lease> leases=new HashMap<>();
    NativeCableViewOwner(EmbeddedGridSavedData data){this.data=Objects.requireNonNull(data);}
    private EmbeddedPermanentGrid grid(){return data.grid();}
    private boolean matches(NativeCableViewState state){
        var g=grid();var spec=g.cableSpec(state.id());if(spec.isEmpty()||g.physicalCable(state.id()).isEmpty())return false;
        var install=state.installation();
        var a=g.deviceAt(install.a().pos().asLong());var b=g.deviceAt(install.b().pos().asLong());
        if(a.isEmpty()||b.isEmpty())return false;
        var ta=new EmbeddedPermanentGrid.Terminal(a.get(),install.a().terminal());
        var tb=new EmbeddedPermanentGrid.Terminal(b.get(),install.b().terminal());
        return spec.get().a().equals(ta)&&spec.get().b().equals(tb);
    }
    Lease attach(NativeCableViewState view){
        if(!matches(view))throw new IllegalArgumentException("cable view does not match persistent edge");
        var old=leases.get(view.id());if(owns(old))throw new IllegalStateException("cable view already attached");
        var lease=new Lease(view.id(),grid().cableLifetime(view.id()));leases.put(view.id(),lease);return lease;
    }
    boolean owns(Lease lease){return lease!=null&&leases.get(lease.id)==lease&&grid().cableLifetime(lease.id)==lease.lifetime;}
    boolean detach(Lease lease){if(lease==null||leases.get(lease.id)!=lease)return false;leases.remove(lease.id);return true;}
    Optional<PhysicalCableSnapshot> snapshot(Lease lease){return owns(lease)&&grid().cableSpec(lease.id).isPresent()?grid().physicalCable(lease.id):Optional.empty();}
    OptionalDouble current(Lease lease){
        if(!owns(lease)||grid().cableSpec(lease.id).isEmpty())return OptionalDouble.empty();
        return grid().cableCurrent(lease.id);
    }
    boolean destroy(Lease lease){
        if(!owns(lease))return false;
        if(grid().cableSpec(lease.id).isEmpty()||grid().physicalCable(lease.id).isEmpty()){detach(lease);return false;}
        data.disconnectPhysical(lease.id);leases.remove(lease.id);return true;
    }
}
