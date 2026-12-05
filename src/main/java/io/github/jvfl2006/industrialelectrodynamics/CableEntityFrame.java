package io.github.jvfl2006.industrialelectrodynamics;

import java.util.Objects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.phys.Vec3;

/** IED-owned versioned tracking payload. Saved item/endpoint NBT is still the
 * compatibility codec; coordinates are server-authoritative, including when
 * the client has not loaded either endpoint chunk. */
record CableEntityFrame(long revision,CompoundTag state,Vec3 a,Vec3 b) {
    CableEntityFrame {
        if(revision<0)throw new IllegalArgumentException("negative revision");
        state=Objects.requireNonNull(state).copy();
        if((a==null)!=(b==null)||a!=null&&(!finite(a)||!finite(b)))
            throw new IllegalArgumentException("invalid cable endpoints");
    }
    @Override public CompoundTag state(){return state.copy();}
    private static boolean finite(Vec3 p){
        return Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z)
            &&Math.abs(p.x)<=3e7&&Math.abs(p.z)<=3e7&&Math.abs(p.y)<=4096;
    }
    boolean newerThan(long previous){return revision>previous;}
    CompoundTag write(){
        var out=new CompoundTag();out.putInt("Schema",1);out.putLong("Revision",revision);
        out.put("State",state.copy());
        if(a!=null){out.put("A",position(a));out.put("B",position(b));}
        return out;
    }
    private static CompoundTag position(Vec3 p){
        var t=new CompoundTag();t.putDouble("X",p.x);t.putDouble("Y",p.y);t.putDouble("Z",p.z);return t;
    }
    private static Vec3 position(CompoundTag t){
        if(!t.contains("X",Tag.TAG_DOUBLE)||!t.contains("Y",Tag.TAG_DOUBLE)||!t.contains("Z",Tag.TAG_DOUBLE))
            throw new IllegalArgumentException("coordinate fields");
        return new Vec3(t.getDouble("X"),t.getDouble("Y"),t.getDouble("Z"));
    }
    static CableEntityFrame read(CompoundTag t){
        if(t==null||!t.contains("Schema",Tag.TAG_INT)||t.getInt("Schema")!=1
            ||!t.contains("Revision",Tag.TAG_LONG)||!t.contains("State",Tag.TAG_COMPOUND)
            ||t.contains("A")!=t.contains("B")
            ||(t.contains("A")&&(!t.contains("A",Tag.TAG_COMPOUND)||!t.contains("B",Tag.TAG_COMPOUND))))
            throw new IllegalArgumentException("invalid cable tracking frame");
        return new CableEntityFrame(t.getLong("Revision"),t.getCompound("State"),
            t.contains("A")?position(t.getCompound("A")):null,t.contains("B")?position(t.getCompound("B")):null);
    }
}

/** Neutral client packet target; no legacy entity class resolution. */
interface CableFrameReceiver { void acceptFrame(CableEntityFrame frame); }
