package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Dedicated SavedData envelope for the independent topology. Intentionally not
 * registered with a ServerLevel yet: the existing PG runtime remains sole owner
 * of game circuits. An invalid checkpoint is retained verbatim, not replaced
 * with an empty network. The future owner must mark changes dirty and tick once.
 */
final class EmbeddedGridSavedData extends SavedData implements AutoCloseable {
    static final String ID="ied_embedded_grid_v1";
    private final EmbeddedPermanentGrid grid;
    private final CompoundTag rejected;
    private final String error;
    // Session-local handles: an old block view cannot detach a newer one.
    static final class ViewLease {
        private final long position;
        private final UUID device;
        private ViewLease(long position,UUID device){this.position=position;this.device=device;}
    }
    private final Map<Long,ViewLease> views=new HashMap<>();
    EmbeddedGridSavedData(){this(new EmbeddedPermanentGrid(),null,null);}
    private EmbeddedGridSavedData(EmbeddedPermanentGrid grid,CompoundTag rejected,String error){
        this.grid=grid;this.rejected=rejected;this.error=error;
    }
    static EmbeddedGridSavedData load(CompoundTag saved){
        try{return new EmbeddedGridSavedData(EmbeddedPermanentGrid.restore(saved),null,null);}
        catch(RuntimeException ex){return new EmbeddedGridSavedData(null,saved.copy(),ex.toString());}
    }
    boolean quarantined(){return rejected!=null;}
    String error(){return error;}
    EmbeddedPermanentGrid grid(){
        if(quarantined())throw new IllegalStateException("checkpoint quarantined: "+error);
        return grid;
    }
    void tick(long time,int substeps){grid().tick(time,substeps);setDirty();}
    // Future world owner routes structural changes through this persistence boundary.
    // A failed edit neither changes leases nor marks the checkpoint dirty.
    void editTopology(Collection<UUID> removeDevices,Collection<UUID> removeCables,
                      Collection<EmbeddedPermanentGrid.Device> addDevices,
                      Collection<EmbeddedPermanentGrid.Cable> addCables){
        var g=grid();
        g.editTopology(removeDevices,removeCables,addDevices,addCables);
        views.entrySet().removeIf(e->!g.deviceAt(e.getKey()).equals(Optional.of(e.getValue().device)));
        setDirty();
    }
    void configureBattery(UUID id,CompoundTag config,boolean creative,boolean operator){grid().configureBattery(id,config,creative,operator);setDirty();}
    void batteryStock(UUID id,int[] stock,boolean depositing){grid().batteryStock(id,stock,depositing);setDirty();}
    void updateSupervisorStructure(UUID id,NativeSupervisorStructure.Candidate candidate){grid().updateSupervisorStructure(id,candidate);setDirty();}
    void updateHvdcStructure(UUID id,PersistentGridFootprint fp){grid().updateHvdcStructure(id,fp);setDirty();}
    void updateTeslaStructure(UUID id,TeslaStructure.Layout layout,PersistentGridFootprint fp){grid().updateTeslaStructure(id,layout,fp);setDirty();}
    void updateTransformerStructure(UUID id,NativeTransformerStructure.Layout layout){grid().updateTransformerStructure(id,layout);setDirty();}
    void configureFamily(UUID id,CompoundTag config){grid().configureFamily(id,config);setDirty();}
    void commandTesla(UUID id,boolean enable){grid().commandTesla(id,enable);setDirty();}
    void linkPilot(UUID id,UUID target){grid().linkPilot(id,target);setDirty();}
    void configureSourceEarth(UUID id,boolean grounded,double quality){grid().configureSourceEarth(id,grounded,quality);setDirty();}
    void commandSwitch(UUID id,boolean close,boolean reset,double amps){grid().commandSwitch(id,close,reset,amps);setDirty();}
    void updateSwitchWeather(UUID id,boolean wet){grid().updateSwitchWeather(id,wet);setDirty();}
    void updateGround(UUID id,GroundElectrodeState sample){grid().updateGround(id,sample);setDirty();}
    void configureSource(UUID id,io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings settings){
        grid().configureSource(id,settings);setDirty();
    }
    void configureResistor(UUID id,double resistance){
        grid().configureResistor(id,resistance);setDirty();
    }
    void configureReactive(UUID id,double value,double resistance){grid().configureReactive(id,value,resistance);setDirty();}
    void connectPhysical(EmbeddedPermanentGrid.Cable cable,PhysicalCableSnapshot physical){
        grid().connectPhysical(cable,physical);setDirty();
    }
    void attachInstallation(NativeCableViewState state){grid().attachInstallation(state);setDirty();}
    void recolorCable(UUID id,int color){grid().recolorCable(id,color);setDirty();}
    void disconnectPhysical(UUID id){
        var g=grid();
        if(g.physicalCable(id).isEmpty())throw new IllegalArgumentException("not a physical cable");
        editTopology(List.of(),List.of(id),List.of(),List.of());
    }
    ViewLease attachView(long position,UUID device){
        var g=grid();
        if(!g.deviceAt(position).equals(Optional.of(Objects.requireNonNull(device))))
            throw new IllegalArgumentException("view identity does not match persistent topology");
        if(views.containsKey(position))throw new IllegalStateException("view already attached");
        var lease=new ViewLease(position,device);
        g.viewPresent(device,true);
        views.put(position,lease);
        return lease;
    }
    boolean detachView(ViewLease lease){
        var g=grid();Objects.requireNonNull(lease);
        if(views.get(lease.position)!=lease)return false;
        if(g.deviceSpec(lease.device).isPresent())g.viewPresent(lease.device,false);
        views.remove(lease.position);
        return true;
    }
    // Explicit destruction, not chunk unload. Identity check protects a replacement.
    boolean destroyView(ViewLease lease){
        grid();Objects.requireNonNull(lease);
        if(views.get(lease.position)!=lease)return false;
        editTopology(List.of(lease.device),List.of(),List.of(),List.of());
        return true;
    }
    // Legacy isolated tests still import directly; callers must mark changes dirty.
    void topologyChanged(){grid();setDirty();}
    @Override public CompoundTag save(CompoundTag ignored){
        return quarantined()?rejected.copy():grid.save();
    }
    @Override public void close(){if(grid!=null)grid.close();views.clear();}
}

