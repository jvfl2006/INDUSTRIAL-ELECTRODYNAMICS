package io.github.jvfl2006.industrialelectrodynamics.ics;
import java.util.*;

/** Six fixed, independent slots; no world, network, electrical or HBM dependencies. */
public final class RorMultiState {
    public static final int MAX=6, TRACE=24;
    public record Binding(UUID owner,String channel){
        public Binding{Objects.requireNonNull(owner);if(channel==null||!channel.matches("[A-Za-z0-9_.-]{1,32}"))throw new IllegalArgumentException("invalid channel");}
    }
    public record Range(boolean enabled,double min,double max){
        public Range{if(!Double.isFinite(min)||!Double.isFinite(max)||min>max)throw new IllegalArgumentException("invalid range");}
        public boolean active(double value){return enabled&&Double.isFinite(value)&&value>=min&&value<=max;}
    }
    public record Point(boolean valid,double value){
        public Point{if(valid&&!Double.isFinite(value))throw new IllegalArgumentException("invalid point");}
    }
    private final Binding[] slots=new Binding[MAX];
    private final Range[] ranges=new Range[MAX];
    private final List<ArrayDeque<Point>> traces=new ArrayList<>(MAX);
    public RorMultiState(){for(int i=0;i<MAX;i++){ranges[i]=new Range(false,0,1);traces.add(new ArrayDeque<>());}}
    private static void check(int slot){if(slot<0||slot>=MAX)throw new IllegalArgumentException("slot");}
    public Binding binding(int slot){check(slot);return slots[slot];}
    public Range range(int slot){check(slot);return ranges[slot];}
    public void bind(int slot,Binding binding){check(slot);if(!Objects.equals(slots[slot],binding)){slots[slot]=binding;traces.get(slot).clear();}}
    public void range(int slot,Range range){check(slot);ranges[slot]=Objects.requireNonNull(range);}
    public boolean any(int capacity){for(int i=0;i<Math.min(MAX,Math.max(0,capacity));i++)if(slots[i]!=null)return true;return false;}
    public void clearTrace(int slot){check(slot);traces.get(slot).clear();}
    public void record(int slot,Point point){check(slot);var t=traces.get(slot);if(t.size()>=TRACE)t.removeFirst();t.addLast(point);}
    public List<Point> trace(int slot){check(slot);return List.copyOf(traces.get(slot));}
}
