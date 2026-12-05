package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Separate evidence journal, not the active graph. An interrupted trial
 * cannot authorize native startup or overwrite the legacy world's state. */
final class NativeAuthorityJournal extends SavedData {
    static final String ID="ied_authority_trial_v1";
    private CompoundTag record=new CompoundTag();
    static NativeAuthorityJournal open(ServerLevel level){
        if(!level.getServer().isSameThread())throw new IllegalStateException("server thread required");
        return level.getDataStorage().computeIfAbsent(NativeAuthorityJournal::load,NativeAuthorityJournal::new,ID);
    }
    static NativeAuthorityJournal load(CompoundTag tag){var j=new NativeAuthorityJournal();j.record=tag.copy();return j;}
    void update(ExclusiveGridAuthority trial,long time){
        var t=new CompoundTag();t.putInt("Schema",1);t.putLong("GameTick",time);
        t.putString("Phase",trial.phase().name());t.putInt("Solved",trial.solved());t.putString("Detail",trial.detail());
        if(trial.initial()!=null)t.put("Initial",trial.initial());
        if(trial.result()!=null)t.put("Result",trial.result());
        record=t;setDirty();
    }
    CompoundTag record(){return record.copy();}
    @Override public CompoundTag save(CompoundTag ignored){return record.copy();}
}
