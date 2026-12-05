package io.github.jvfl2006.industrialelectrodynamics;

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
    // Future topology owner calls this only after a successful edit.
    void topologyChanged(){grid();setDirty();}
    @Override public CompoundTag save(CompoundTag ignored){
        return quarantined()?rejected.copy():grid.save();
    }
    @Override public void close(){if(grid!=null)grid.close();}
}
