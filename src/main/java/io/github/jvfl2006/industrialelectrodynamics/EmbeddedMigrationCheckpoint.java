package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Staged migration payload, distinct from the eventual active grid save ID.
 * A corrupt previous payload is retained rather than silently overwritten. */
final class EmbeddedMigrationCheckpoint extends SavedData {
    static final String ID="ied_native_migration_v1";
    private CompoundTag checkpoint;
    private CompoundTag rejected;
    static EmbeddedMigrationCheckpoint open(ServerLevel level){
        if(!level.getServer().isSameThread())throw new IllegalStateException("server thread required");
        return level.getDataStorage().computeIfAbsent(EmbeddedMigrationCheckpoint::load,EmbeddedMigrationCheckpoint::new,ID);
    }
    static EmbeddedMigrationCheckpoint load(CompoundTag tag){
        var result=new EmbeddedMigrationCheckpoint();
        if(tag.getInt("Schema")!=1||!tag.contains("Grid",Tag.TAG_COMPOUND)){result.rejected=tag.copy();return result;}
        try(var restored=EmbeddedGridSavedData.load(tag.getCompound("Grid"))){
            if(restored.quarantined())result.rejected=tag.copy();
            else result.checkpoint=tag.getCompound("Grid").copy();
        }
        return result;
    }
    void replace(CompoundTag next){
        if(rejected!=null)throw new IllegalStateException("previous migration checkpoint quarantined");
        try(var restored=EmbeddedGridSavedData.load(next)){
            if(restored.quarantined())throw new IllegalArgumentException(restored.error());
        }
        checkpoint=next.copy();setDirty();
    }
    @Override public CompoundTag save(CompoundTag out){
        if(rejected!=null)return rejected.copy();
        out.putInt("Schema",1);
        if(checkpoint!=null)out.put("Grid",checkpoint.copy());
        return out;
    }
}
