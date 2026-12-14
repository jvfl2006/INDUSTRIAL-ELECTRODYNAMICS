package io.github.jvfl2006.industrialelectrodynamics.ics;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Six independent, bounded channels per wall console.
 * This is only routing configuration, never a second machine simulator.
 */
public final class IcsMatrixState {
    public static final int CHANNELS=6;
    public record Channel(long position,String metric) {
        public Channel {
            Objects.requireNonNull(metric,"metric");
            if(!metric.matches("[a-z][a-z0-9_]{0,47}"))
                throw new IllegalArgumentException("Invalid IED-ICS matrix signal");
        }
    }
    private final Channel[] channels=new Channel[CHANNELS];

    public Channel get(int slot) {
        check(slot);
        return channels[slot];
    }
    public void set(int slot,long position,String metric) {
        check(slot);
        channels[slot]=new Channel(position,metric);
    }
    public void clear(int slot) {
        check(slot);
        channels[slot]=null;
    }
    public int size() {
        int count=0;
        for(Channel channel:channels)if(channel!=null)count++;
        return count;
    }
    public List<Channel> snapshot(){
        // Arrays.asList permits null entries, necessary for six fixed slots.
        return java.util.Collections.unmodifiableList(Arrays.asList(channels.clone()));
    }
    private static void check(int slot){
        if(slot<0||slot>=CHANNELS)throw new IndexOutOfBoundsException("ICS matrix channel "+slot);
    }
}
