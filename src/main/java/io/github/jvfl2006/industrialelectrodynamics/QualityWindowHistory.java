package io.github.jvfl2006.industrialelectrodynamics;

import java.util.ArrayDeque;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

/** Historical game measurement windows, bounded and distinct from live data.
 * No raw waveform, physical equipment classification or automatic commands. */
final class QualityWindowHistory {
    private static final int LIMIT=16;
    private record Window(long sequence,double rms,double hz){}
    private final ArrayDeque<Window> windows=new ArrayDeque<>();
    private long count;
    QualityWindowHistory(CompoundTag saved){
        count=saved.getLong("count");var rows=saved.getList("windows",10);
        if(count<0||rows.size()!=Math.min(count,LIMIT))throw new IllegalArgumentException("invalid quality history");
        long expected=count-rows.size();
        for(var value:rows){
            var row=(CompoundTag)value;
            if(row.getLong("sequence")!=++expected||!row.contains("rms",99))throw new IllegalArgumentException("invalid quality window");
            double rms=row.getDouble("rms"),hz=row.contains("hz",99)?row.getDouble("hz"):Double.NaN;
            validate(rms,hz);windows.addLast(new Window(expected,rms,hz));
        }
    }
    private static void validate(double rms,double hz){
        if(!Double.isFinite(rms)||rms<0||rms>LabKind.QUALITY_RECORDER.defaultValue||
            !Double.isNaN(hz)&&(!Double.isFinite(hz)||hz<0))throw new IllegalArgumentException("invalid quality values");
    }
    void add(double rms,double hz){
        validate(rms,hz);if(count==Long.MAX_VALUE)return;
        if(windows.size()==LIMIT)windows.removeFirst();
        windows.addLast(new Window(++count,rms,hz));
    }
    CompoundTag save(){
        var root=new CompoundTag();root.putLong("count",count);var rows=new ListTag();
        for(var w:windows){
            var row=new CompoundTag();row.putLong("sequence",w.sequence());row.putDouble("rms",w.rms());
            if(Double.isFinite(w.hz()))row.putDouble("hz",w.hz());rows.add(row);
        }
        root.put("windows",rows);return root;
    }
}
