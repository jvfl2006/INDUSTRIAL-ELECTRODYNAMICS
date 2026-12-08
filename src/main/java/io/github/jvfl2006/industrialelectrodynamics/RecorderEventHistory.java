package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import java.util.ArrayDeque;
import java.util.Set;

/** Bounded game instrument status journal. Sequence numbers are local to the
 * instrument, not world timestamps. No live waveform is ever checkpointed. */
final class RecorderEventHistory {
    private static final int LIMIT=16;
    private static final Set<String> STATES=Set.of("ON","OVERRANGE","PENDING");
    private record Event(long sequence,String state){}
    private final ArrayDeque<Event> entries=new ArrayDeque<>();
    private long count;
    RecorderEventHistory(CompoundTag saved){
        count=saved.getLong("count");
        var list=saved.getList("events",10);
        if(count<0||list.size()>LIMIT||list.size()!=Math.min(count,LIMIT))
            throw new IllegalArgumentException("invalid recorder history");
        long expected=count-list.size();
        for(var value:list){
            var e=(CompoundTag)value;String state=e.getString("state");
            if(e.getLong("sequence")!=++expected||!STATES.contains(state))throw new IllegalArgumentException("invalid recorder event");
            entries.addLast(new Event(expected,state));
        }
    }
    void add(String state){
        if(!STATES.contains(state))throw new IllegalArgumentException("invalid event state");
        if(count==Long.MAX_VALUE)return;
        if(entries.size()==LIMIT)entries.removeFirst();
        entries.addLast(new Event(++count,state));
    }
    CompoundTag save(){
        var root=new CompoundTag();root.putLong("count",count);
        var list=new ListTag();
        for(var e:entries){var t=new CompoundTag();t.putLong("sequence",e.sequence());t.putString("state",e.state());list.add(t);}
        root.put("events",list);return root;
    }
}
