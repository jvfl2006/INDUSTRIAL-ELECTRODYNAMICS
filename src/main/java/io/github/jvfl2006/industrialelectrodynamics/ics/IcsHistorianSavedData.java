package io.github.jvfl2006.industrialelectrodynamics.ics;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Durable per-dimension process historian with bounded sample/track counts.
 * Unknown or damaged checkpoints remain untouched on disk. Its sampling
 * cannot change original machine/solver state.
 */
public final class IcsHistorianSavedData extends SavedData {
    private static final String KEY="ied_ics_process_history_v1";
    private final IcsHistorian store=new IcsHistorian();
    private CompoundTag quarantined;

    public static IcsHistorianSavedData open(ServerLevel level){
        if(!level.getServer().isSameThread())throw new IllegalStateException("historian server thread");
        return level.getDataStorage().computeIfAbsent(IcsHistorianSavedData::load,
                IcsHistorianSavedData::new,KEY);
    }
    public boolean quarantined(){return quarantined!=null;}
    public boolean record(ServerLevel world,IcsSignalBus.Key key,IcsSignalBus.Reading sample){
        if(!world.getServer().isSameThread())throw new IllegalStateException("historian server thread");
        if(quarantined!=null||!world.dimension().location().toString().equals(key.dimension()))return false;
        if(!store.record(key,sample))return false;
        setDirty();
        return true;
    }
    public List<IcsHistorian.Sample> recent(IcsSignalBus.Key key,int limit){
        return store.latest(key,limit);
    }
    @Override public CompoundTag save(CompoundTag tag){
        if(quarantined!=null)return quarantined.copy();
        tag.putInt("Schema",1);
        var all=new ListTag();
        for(var track:store.tracks()){
            var t=new CompoundTag();
            t.putString("Dimension",track.key().dimension());
            t.putLong("Position",track.key().position());
            t.putString("Metric",track.key().metric());
            var samples=new ListTag();
            for(var point:track.samples()){
                var p=new CompoundTag();
                p.putLong("Tick",point.tick());
                p.putDouble("Value",point.value());
                p.putString("Unit",point.unit());
                samples.add(p);
            }
            t.put("Samples",samples);
            all.add(t);
        }
        tag.put("Tracks",all);
        return tag;
    }
    private static IcsHistorianSavedData load(CompoundTag tag){
        var checkpoint=new IcsHistorianSavedData();
        try{
            if(tag.getInt("Schema")!=1||!tag.contains("Tracks",9))
                throw new IllegalArgumentException("Unknown historian schema");
            var raw=tag.getList("Tracks",10);
            if(raw.size()>IcsHistorian.MAX_TRACKS || raw.size()!=((ListTag)tag.get("Tracks")).size())
                throw new IllegalArgumentException("Bad historian record count");
            var streams=new ArrayList<IcsHistorian.Track>();
            for(var entry:raw){
                if(!(entry instanceof CompoundTag t)||!t.contains("Position",4)
                        ||!t.contains("Dimension",8)||!t.contains("Metric",8)
                        ||!t.contains("Samples",9))
                    throw new IllegalArgumentException("Bad historian stream");
                var key=new IcsSignalBus.Key(t.getString("Dimension"),
                        t.getLong("Position"),t.getString("Metric"));
                var encoded=t.getList("Samples",10);
                if(encoded.size()>IcsHistorian.MAX_PER_TRACK
                        ||encoded.size()!=((ListTag)t.get("Samples")).size())
                    throw new IllegalArgumentException("Bad historian points");
                var samples=new ArrayList<IcsHistorian.Sample>();
                for(var point:encoded){
                    if(!(point instanceof CompoundTag p)||!p.contains("Tick",4)
                            ||!p.contains("Value",99)||!p.contains("Unit",8))
                        throw new IllegalArgumentException("Incomplete historian point");
                    samples.add(new IcsHistorian.Sample(p.getLong("Tick"),
                            p.getDouble("Value"),p.getString("Unit")));
                }
                streams.add(new IcsHistorian.Track(key,samples));
            }
            checkpoint.store.restore(streams);
        }catch(RuntimeException ex){checkpoint.quarantined=tag.copy();}
        return checkpoint;
    }
}
