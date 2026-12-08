package io.github.jvfl2006.industrialelectrodynamics;

import java.util.HashSet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Save contract for the bounded construction diagram and its magnetic shape. */
final class SupervisorVolumeMetadata {
    static final int MAX_CELLS=512;
    private record Offset(int x,int y,int z){}
    private SupervisorVolumeMetadata(){}
    private static int integer(CompoundTag n,String key){
        if(!n.contains(key,Tag.TAG_INT))throw new IllegalArgumentException("missing volume metadata: "+key);
        return n.getInt(key);
    }
    private static Offset offset(CompoundTag n){return new Offset(integer(n,"x"),integer(n,"y"),integer(n,"z"));}
    static void validate(CompoundTag n){
        boolean branched=n.contains("magneticCycles")||n.contains("branchedReluctance")||n.contains("fluxAreaLanes");
        if(branched)validateMagneticShape(n);
        // Legacy saves have only the original path/direct reinforcement fields.
        if(!n.contains("volumeCells")&&!n.contains("supportCells"))return;
        int total=integer(n,"volumeCells"),support=integer(n,"supportCells"),direct=integer(n,"reinforcementCount"),path=integer(n,"segments");
        if(!n.getBoolean("formed")||path<8||total>MAX_CELLS||support<0||direct<0||
            (long)path+support+direct!=total||!n.contains("path",Tag.TAG_LIST)||!n.contains("reinforcements",Tag.TAG_LIST))
            throw new IllegalArgumentException("invalid game volume totals");
        var spine=n.getList("path",Tag.TAG_COMPOUND);var packs=n.getList("reinforcements",Tag.TAG_COMPOUND);
        if(spine.size()!=path||packs.size()!=direct+support)throw new IllegalArgumentException("invalid game volume diagram count");
        var positions=new HashSet<Offset>();
        for(var entry:spine){
            var cell=(CompoundTag)entry;
            if(!positions.add(offset(cell)))throw new IllegalArgumentException("duplicate game volume cell");
            if(cell.contains("fluxShare")){
                float share=cell.getFloat("fluxShare");
                if(!branched||!cell.contains("fluxShare",Tag.TAG_FLOAT)||!Float.isFinite(share)||share<0||share>1)
                    throw new IllegalArgumentException("invalid magnetic diagram share");
            }
        }
        int directCount=0;
        for(var entry:packs){
            var cell=(CompoundTag)entry;int depth=integer(cell,"depth");
            if(depth<1||depth>MAX_CELLS||!positions.add(offset(cell)))throw new IllegalArgumentException("invalid game support cell");
            if(depth==1)directCount++;
        }
        if(directCount!=direct)throw new IllegalArgumentException("invalid game support depth counts");
    }
    private static void validateMagneticShape(CompoundTag n){
        int cells=integer(n,"segments"),cycles=integer(n,"magneticCycles");
        if(!n.getBoolean("formed")||!n.contains("volumeCells",Tag.TAG_INT)||cycles<2||cycles>2*cells+1
            ||!n.contains("branchedReluctance",Tag.TAG_DOUBLE)||!n.contains("fluxAreaLanes",Tag.TAG_DOUBLE))
            throw new IllegalArgumentException("invalid branched core metadata");
        double length=n.getDouble("branchedReluctance"),area=n.getDouble("fluxAreaLanes");
        if(!Double.isFinite(length)||length<.2||length>cells||!Double.isFinite(area)||area<1||area>5)
            throw new IllegalArgumentException("invalid branched core geometry");
    }
}
