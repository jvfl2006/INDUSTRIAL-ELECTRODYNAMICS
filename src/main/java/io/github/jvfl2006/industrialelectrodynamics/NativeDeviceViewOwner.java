package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;

/** Session-local resident view owner. A view is not a device: detaching it must
 * never delete a persistent circuit. Reconciliation accepts only a validated
 * snapshot of resident views, and never captures state from a legacy model. */
final class NativeDeviceViewOwner<V> implements AutoCloseable {
    record View<V>(UUID device,V identity){
        View{Objects.requireNonNull(device);Objects.requireNonNull(identity);}
    }
    private record Binding<V>(View<V> view,EmbeddedGridSavedData.ViewLease lease){}
    private final EmbeddedGridSavedData data;
    private final Map<Long,Binding<V>> bindings=new HashMap<>();
    private boolean closed;
    NativeDeviceViewOwner(EmbeddedGridSavedData data){this.data=Objects.requireNonNull(data);}
    void reconcile(Map<Long,View<V>> resident){
        if(closed)throw new IllegalStateException("device view owner closed");
        var next=Map.copyOf(resident);
        var grid=data.grid();
        // Validate every proposed binding before changing any lease.
        for(var e:next.entrySet()){
            if(!grid.deviceAt(e.getKey()).equals(Optional.of(e.getValue().device())))
                throw new IllegalArgumentException("resident view not in persistent graph");
        }
        for(var e:new ArrayList<>(bindings.entrySet())){
            var requested=next.get(e.getKey());var old=e.getValue();
            if(requested==null||!same(old.view(),requested)){
                data.detachView(old.lease());bindings.remove(e.getKey());
            }
        }
        for(var e:next.entrySet())if(!bindings.containsKey(e.getKey())){
            var v=e.getValue();bindings.put(e.getKey(),new Binding<>(v,data.attachView(e.getKey(),v.device())));
        }
    }
    void attach(long position,View<V> view){
        if(closed)throw new IllegalStateException("device view owner closed");
        var current=bindings.get(position);
        if(current!=null){if(same(current.view(),view))return;throw new IllegalStateException("different resident view already attached");}
        bindings.put(position,new Binding<>(view,data.attachView(position,view.device())));
    }
    /** The coordinator has verified that this is the current loaded block and
     * its persistent UUID/type/footprint match. Replace only the transient lease.
     * Validate the graph before detaching, so a rejected identity is harmless. */
    void rebind(long position,View<V> view){
        if(closed)throw new IllegalStateException("device view owner closed");
        if(!data.grid().deviceAt(position).equals(Optional.of(view.device())))
            throw new IllegalArgumentException("resident view not in persistent graph");
        var current=bindings.get(position);
        if(current!=null){
            if(same(current.view(),view))return;
            data.detachView(current.lease());bindings.remove(position);
        }
        attach(position,view);
    }
    boolean detach(long position,UUID device,V identity){
        if(!matches(position,device,identity))return false;
        var current=bindings.remove(position);return data.detachView(current.lease());
    }
    List<View<V>> residentViews(){if(closed)return List.of();return bindings.values().stream().map(Binding::view).toList();}
    private static boolean same(View<?> a,View<?> b){return a.device().equals(b.device())&&a.identity()==b.identity();}
    boolean matches(long position,UUID device,V identity){
        var b=bindings.get(position);
        return !closed&&b!=null&&b.view().device().equals(device)&&b.view().identity()==identity;
    }
    @Override public void close(){
        if(closed)return;
        closed=true;
        for(var b:bindings.values())data.detachView(b.lease());
        bindings.clear();
    }
}
