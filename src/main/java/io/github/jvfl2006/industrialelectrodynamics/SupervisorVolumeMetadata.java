package io.github.jvfl2006.industrialelectrodynamics;

import java.util.HashSet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Save contract for the bounded construction diagram and its magnetic shape. */
final class SupervisorVolumeMetadata {
    static final int MAX_CELLS=io.github.jvfl2006.industrialelectrodynamics.physics.CoreMagnetics.MAX_VOLUME_CELLS;
    private record Offset(int x,int y,int z){}
    private SupervisorVolumeMetadata(){}
    private static int integer(CompoundTag n,String key){
        if(!n.contains(key,Tag.TAG_INT))throw new IllegalArgumentException("missing volume metadata: "+key);
        return n.getInt(key);
    }
    private static Offset offset(CompoundTag n){return new Offset(integer(n,"x"),integer(n,"y"),integer(n,"z"));}
    static void validate(CompoundTag n){
        if(n.contains("solidCoreCells")&&(!n.contains("solidCoreCells",Tag.TAG_INT)||n.getInt("geometryScale")!=1||!n.getBoolean("formed")||n.getInt("solidCoreCells")<1||n.getInt("solidCoreCells")>n.getInt("segments")))
            throw new IllegalArgumentException("invalid solid core count");
        boolean branched=n.contains("magneticCycles")||n.contains("branchedReluctance")||n.contains("fluxAreaLanes");
        if(branched)validateMagneticShape(n);
        // Legacy saves have only the original path/direct reinforcement fields.
        if(!n.contains("volumeCells")&&!n.contains("supportCells"))return;
        int total=integer(n,"volumeCells"),support=integer(n,"supportCells"),direct=integer(n,"reinforcementCount"),path=integer(n,"segments");
        if(!n.getBoolean("formed")||path<8||total>MAX_CELLS||support<0||direct<0||
            (long)path+support+direct+n.getList("windingExtensions",Tag.TAG_COMPOUND).size()!=total||!n.contains("path",Tag.TAG_LIST)||!n.contains("reinforcements",Tag.TAG_LIST))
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
        int directCount=0,activeOuter=0;
        for(var entry:packs){
            var cell=(CompoundTag)entry;int depth=integer(cell,"depth");
            if(depth<1||depth>MAX_CELLS||!positions.add(offset(cell)))throw new IllegalArgumentException("invalid game support cell");
            if(depth==1)directCount++;
            if(cell.getBoolean("activeOuter")){if(depth==1)throw new IllegalArgumentException("invalid active layer depth");activeOuter++;}
        }
        if(directCount+activeOuter!=direct||activeOuter!=n.getInt("activeOuterCells"))throw new IllegalArgumentException("invalid game support depth counts");
        var extensions=n.getList("windingExtensions",Tag.TAG_COMPOUND);
        var expected=new java.util.HashMap<Long,Integer>();
        for(var entry:n.getList("coils",Tag.TAG_COMPOUND)){
            var coil=(CompoundTag)entry;var counts=coil.getIntArray("windingCells");
            if(counts.length==0)continue;
            NativeWindingTopology.capacity(coil);
            var members=coil.getList("members",Tag.TAG_COMPOUND);
            if(members.size()!=counts.length)throw new IllegalArgumentException("invalid volume winding members");
            for(int i=0;i<counts.length;i++)if(counts[i]>1&&expected.put(members.getCompound(i).getLong("pos"),counts[i]-1)!=null)throw new IllegalArgumentException("duplicate volume winding anchor");
        }
        for(var entry:extensions){
            var cell=(CompoundTag)entry;
            if(!positions.add(offset(cell))||!cell.contains("anchor",Tag.TAG_LONG)||cell.getInt("type")<1||cell.getInt("type")>2)throw new IllegalArgumentException("invalid winding extension cell");
            long anchor=cell.getLong("anchor");var count=expected.get(anchor);
            if(count==null||count==0)throw new IllegalArgumentException("unassigned winding extension");
            if(count==1)expected.remove(anchor);else expected.put(anchor,count-1);
        }
        if(!expected.isEmpty())throw new IllegalArgumentException("missing winding extension cells");
    }
    private static void validateMagneticShape(CompoundTag n){
        int cells=integer(n,"segments"),cycles=integer(n,"magneticCycles");
        if(!n.getBoolean("formed")||!n.contains("volumeCells",Tag.TAG_INT)||cycles<2||cycles>2*cells+1
            ||!n.contains("branchedReluctance",Tag.TAG_DOUBLE)||!n.contains("fluxAreaLanes",Tag.TAG_DOUBLE))
            throw new IllegalArgumentException("invalid branched core metadata");
        double length=n.getDouble("branchedReluctance"),area=n.getDouble("fluxAreaLanes");
        if(!Double.isFinite(length)||length<1.0/io.github.jvfl2006.industrialelectrodynamics.physics.CoreMagnetics.MAX_LANES||length>cells||!Double.isFinite(area)||area<1||area>io.github.jvfl2006.industrialelectrodynamics.physics.CoreMagnetics.MAX_LANES)
            throw new IllegalArgumentException("invalid branched core geometry");
    }
}
