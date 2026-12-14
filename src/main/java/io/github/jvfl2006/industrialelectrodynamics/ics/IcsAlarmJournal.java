package io.github.jvfl2006.industrialelectrodynamics.ics;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Durable per-dimension ICS event journal. This stores transition metadata,
 * not bulk timeseries: saving 20 telemetry samples per second would both grow
 * worlds unboundedly and create needless disk churn.
 *
 * Corrupted or unknown journal checkpoints are retained unmodified and marked
 * quarantined, never silently erased. No machine, cable or reactor state lives
 * in this file.
 */
public final class IcsAlarmJournal extends SavedData {
    private static final String KEY="ied_ics_alarm_journal_v1";
    private static final int SCHEMA=1;
    private final IcsEventLedger ledger=new IcsEventLedger();
    private CompoundTag rejected;

    public static IcsAlarmJournal open(ServerLevel level){
        if(!level.getServer().isSameThread())
            throw new IllegalStateException("ICS journal requires server thread");
        return level.getDataStorage().computeIfAbsent(IcsAlarmJournal::load,IcsAlarmJournal::new,KEY);
    }

    public boolean quarantined(){return rejected!=null;}
    public List<IcsEventLedger.Event> latest(int max){return ledger.latest(max);}
    public List<IcsEventLedger.Event> after(long cursor,int max){return ledger.after(cursor,max);}
    public long totalEvents(){return ledger.lastSequence();}
    public long discarded(){return ledger.discarded();}

    public void record(ServerLevel level,UUID panel,BlockPos panelPos,BlockPos target,
                       String metric,IcsAlarmLatch.Direction direction,
                       IcsEventLedger.Kind kind,OptionalDouble value){
        if(!level.getServer().isSameThread())throw new IllegalStateException("server thread");
        if(quarantined())return; // untouched original checkpoint can be recovered later
        ledger.append(level.getGameTime(),panel.toString(),panelPos.asLong(),target.asLong(),
                      metric,direction,kind,value);
        setDirty();
    }

    @Override public CompoundTag save(CompoundTag tag){
        if(quarantined())return rejected.copy();
        tag.putInt("Schema",SCHEMA);
        tag.putLong("Sequence",ledger.lastSequence());
        tag.putLong("Discarded",ledger.discarded());
        var list=new ListTag();
        for(var event:ledger.latest(IcsEventLedger.CAPACITY)){
            var item=new CompoundTag();
            item.putLong("Sequence",event.sequence());
            item.putLong("Tick",event.tick());
            item.putString("PanelId",event.panelId());
            item.putLong("PanelPos",event.panelPos());
            item.putLong("TargetPos",event.targetPos());
            item.putString("Metric",event.metric());
            item.putString("Direction",event.direction().name());
            item.putString("Kind",event.kind().name());
            if(event.value().isPresent())item.putDouble("Value",event.value().getAsDouble());
            list.add(item);
        }
        tag.put("Events",list);
        return tag;
    }

    private static IcsAlarmJournal load(CompoundTag tag){
        var journal=new IcsAlarmJournal();
        try{
            if(tag.getInt("Schema")!=SCHEMA || !tag.contains("Sequence",4)
                    ||!tag.contains("Discarded",4)||!tag.contains("Events",9))
                throw new IllegalArgumentException("ICS unknown journal format");
            var raw=tag.getList("Events",10);
            if(raw.size()!=((ListTag)tag.get("Events")).size()
                    ||raw.size()>IcsEventLedger.CAPACITY)
                throw new IllegalArgumentException("ICS corrupt event list");
            var events=new ArrayList<IcsEventLedger.Event>(raw.size());
            for(var item:raw){
                if(!(item instanceof CompoundTag e)
                        ||!e.contains("Sequence",4)||!e.contains("Tick",4)
                        ||!e.contains("PanelPos",4)||!e.contains("TargetPos",4)
                        ||!e.contains("PanelId",8)||!e.contains("Metric",8)
                        ||!e.contains("Direction",8)||!e.contains("Kind",8))
                    throw new IllegalArgumentException("ICS incomplete event");
                OptionalDouble value=e.contains("Value",99)
                        ?OptionalDouble.of(e.getDouble("Value")):OptionalDouble.empty();
                events.add(new IcsEventLedger.Event(e.getLong("Sequence"),e.getLong("Tick"),
                        e.getString("PanelId"),e.getLong("PanelPos"),e.getLong("TargetPos"),
                        e.getString("Metric"),
                        IcsAlarmLatch.Direction.valueOf(e.getString("Direction")),
                        IcsEventLedger.Kind.valueOf(e.getString("Kind")),value));
            }
            journal.ledger.restore(events,tag.getLong("Sequence"),tag.getLong("Discarded"));
        }catch(RuntimeException ex){
            journal.rejected=tag.copy();
        }
        return journal;
    }
}
