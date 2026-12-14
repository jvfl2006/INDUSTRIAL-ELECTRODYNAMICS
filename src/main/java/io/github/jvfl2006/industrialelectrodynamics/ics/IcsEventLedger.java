package io.github.jvfl2006.industrialelectrodynamics.ics;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.OptionalDouble;

/**
 * Bounded append-only alarm/event queue. No Minecraft or Forge dependency.
 * The on-disk adapter persists this queue only for actual alarm transitions,
 * never on every measurement tick.
 */
public final class IcsEventLedger {
    public static final int CAPACITY=1024;
    public enum Kind { ACTIVATED, CLEARED, ACKNOWLEDGED, CONFIGURED }

    public record Event(long sequence, long tick, String panelId, long panelPos,
                        long targetPos, String metric, IcsAlarmLatch.Direction direction,
                        Kind kind, OptionalDouble value) {
        public Event {
            if(sequence<1||tick<0||panelId==null||panelId.length()!=36
                    ||!panelId.matches("[0-9a-f-]{36}")
                    ||metric==null||!metric.matches("[a-z][a-z0-9_]{0,47}")
                    ||direction==null||kind==null||value==null
                    ||value.isPresent()&&!Double.isFinite(value.getAsDouble()))
                throw new IllegalArgumentException("Invalid ICS event");
        }
    }

    private final ArrayDeque<Event> queue=new ArrayDeque<>();
    private long lastSequence,discarded;

    public synchronized long lastSequence(){return lastSequence;}
    public synchronized long discarded(){return discarded;}
    public synchronized int size(){return queue.size();}

    public synchronized Event append(long tick,String panelId,long panelPos,long targetPos,
                                     String metric,IcsAlarmLatch.Direction direction,
                                     Kind kind,OptionalDouble value){
        Event event=new Event(Math.addExact(lastSequence,1),tick,panelId,panelPos,targetPos,
                metric,direction,kind,value);
        lastSequence=event.sequence();
        if(queue.size()==CAPACITY){queue.removeFirst();discarded++;}
        queue.addLast(event);
        return event;
    }

    public synchronized List<Event> latest(int limit){
        if(limit<0||limit>CAPACITY)throw new IllegalArgumentException("Event page size");
        var all=new ArrayList<>(queue);
        return List.copyOf(all.subList(Math.max(0,all.size()-limit),all.size()));
    }

    public synchronized List<Event> after(long sequence,int limit){
        if(sequence<0||limit<0||limit>CAPACITY)throw new IllegalArgumentException("Event cursor");
        var out=new ArrayList<Event>();
        for(var event:queue)if(event.sequence()>sequence){
            if(out.size()==limit)break;
            out.add(event);
        }
        return List.copyOf(out);
    }

    /** Fully replace a queue only after all checkpoint records have validated. */
    public synchronized void restore(List<Event> saved,long sequence,long dropped){
        Objects.requireNonNull(saved,"events");
        if(sequence<0||dropped<0||saved.size()>CAPACITY)
            throw new IllegalArgumentException("Invalid persisted ICS ledger bounds");
        long previous=0;
        for(Event event:saved){
            Objects.requireNonNull(event);
            if(event.sequence()<=previous||event.sequence()>sequence)
                throw new IllegalArgumentException("Unordered ICS event checkpoint");
            previous=event.sequence();
        }
        queue.clear();queue.addAll(saved);lastSequence=sequence;discarded=dropped;
    }
}
