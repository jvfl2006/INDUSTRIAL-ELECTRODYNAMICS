package io.github.jvfl2006.industrialelectrodynamics;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

/** A wire junction is a graph-owned, single electrical node, not a block
 * device or a zero-resistance approximation. Several can occupy one block. */
final class NativeCableJunction {
    static final String TYPE="cable_junction";
    private NativeCableJunction(){}
    static EmbeddedPermanentGrid.Device device(UUID id,Vec3 point){
        var t=new CompoundTag();t.putDouble("X",point.x);t.putDouble("Y",point.y);t.putDouble("Z",point.z);
        var d=new EmbeddedPermanentGrid.Device(id,BlockPos.containing(point).asLong(),TYPE,t);
        point(d);return d;
    }
    static Vec3 point(EmbeddedPermanentGrid.Device d){
        if(!TYPE.equals(d.type()))throw new IllegalArgumentException("not a cable junction");
        var p=point(d.state());if(BlockPos.containing(p).asLong()!=d.position())throw new IllegalArgumentException("junction anchor mismatch");
        return p;
    }
    static Vec3 point(CompoundTag t){
        for(var k:java.util.List.of("X","Y","Z"))if(!t.contains(k,6))throw new IllegalArgumentException("junction coordinate");
        var p=new Vec3(t.getDouble("X"),t.getDouble("Y"),t.getDouble("Z"));
        if(!Double.isFinite(p.x)||!Double.isFinite(p.y)||!Double.isFinite(p.z)||Math.abs(p.x)>3e7||Math.abs(p.z)>3e7||Math.abs(p.y)>4096)throw new IllegalArgumentException("invalid junction coordinate");
        return p;
    }
    static CableSavedState.Endpoint endpoint(EmbeddedPermanentGrid.Device d){return new CableSavedState.Endpoint(BlockPos.containing(point(d)),0,d.id());}
}
