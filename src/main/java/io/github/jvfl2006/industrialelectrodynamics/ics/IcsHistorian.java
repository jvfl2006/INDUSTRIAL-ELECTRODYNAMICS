package io.github.jvfl2006.industrialelectrodynamics.ics;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Bounded durable process historian, independent from the live signal bus.
 * Real GOOD values only; at most one sample per source every 60 in-game seconds.
 * A 3-hour per-signal window survives server restart without infinite world
 * growth or a SavedData dirty write for each 10-tick telemetry poll.
 */
public final class IcsHistorian {
    public static final int MAX_TRACKS=96;
    public static final int MAX_PER_TRACK=180;
    public static final long MIN_SPACING_TICKS=1200;
    public record Sample(long tick,double value,String unit) {
        public Sample{
            if(tick<0||!Double.isFinite(value)||unit==null||unit.length()>24)
                throw new IllegalArgumentException("Invalid historian sample");
        }
    }
    public record Track(IcsSignalBus.Key key,List<Sample> samples){
        public Track{
            Objects.requireNonNull(key);
            samples=List.copyOf(samples);
            if(samples.size()>MAX_PER_TRACK)throw new IllegalArgumentException("Track overflow");
            long previous=-1;
            for(Sample s:samples){
                if(s.tick()<=previous || previous>=0 && s.tick()-previous<MIN_SPACING_TICKS)
                    throw new IllegalArgumentException("Unordered historian checkpoint");
                previous=s.tick();
            }
        }
    }
    // LRU order only updated by real writes, not polling read-only screens.
    private final LinkedHashMap<IcsSignalBus.Key,ArrayDeque<Sample>> tracks=new LinkedHashMap<>();

    public synchronized boolean record(IcsSignalBus.Key key,IcsSignalBus.Reading reading){
        Objects.requireNonNull(key);
        if(reading==null||reading.quality()!=IcsSignalBus.Quality.GOOD
                ||reading.value().isEmpty())return false;
        var data=tracks.get(key);
        if(data!=null&&!data.isEmpty()){
            long before=data.peekLast().tick();
            if(reading.tick()<=before || reading.tick()-before<MIN_SPACING_TICKS)return false;
        }
        if(data==null){
            if(tracks.size()>=MAX_TRACKS)tracks.remove(tracks.keySet().iterator().next());
            data=new ArrayDeque<>();tracks.put(key,data);
        }
        if(data.size()>=MAX_PER_TRACK)data.removeFirst();
        data.addLast(new Sample(reading.tick(),reading.value().getAsDouble(),reading.unit()));
        // A single recorded sample moves the stream to the rear of the eviction queue.
        if(tracks.size()>1){tracks.remove(key);tracks.put(key,data);}
        return true;
    }
    public synchronized List<Sample> latest(IcsSignalBus.Key key,int limit){
        if(limit<0||limit>MAX_PER_TRACK)throw new IllegalArgumentException("History page size");
        var data=tracks.get(key);
        if(data==null||limit==0)return List.of();
        var snapshot=new ArrayList<>(data);
        return List.copyOf(snapshot.subList(Math.max(0,snapshot.size()-limit),snapshot.size()));
    }
    public synchronized List<Track> tracks(){
        var result=new ArrayList<Track>();
        for(var e:tracks.entrySet())result.add(new Track(e.getKey(),new ArrayList<>(e.getValue())));
        return List.copyOf(result);
    }
    public synchronized void restore(List<Track> snapshot){
        if(snapshot==null||snapshot.size()>MAX_TRACKS)
            throw new IllegalArgumentException("Invalid historian track count");
        var copy=new LinkedHashMap<IcsSignalBus.Key,ArrayDeque<Sample>>();
        for(var t:snapshot){
            Objects.requireNonNull(t);
            if(copy.putIfAbsent(t.key(),new ArrayDeque<>(t.samples()))!=null)
                throw new IllegalArgumentException("Duplicate historian stream");
        }
        tracks.clear();tracks.putAll(copy);
    }
}
