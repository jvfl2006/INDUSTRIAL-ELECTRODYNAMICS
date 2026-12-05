package io.github.jvfl2006.industrialelectrodynamics;

import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Native save codec for the additive IED hanging cable entity ID.
 * No backend node or legacy endpoint serialization is stored here. */
record CableSavedState(Endpoint a,Endpoint b,ResourceLocation item,int count,int color,
                       float temperature,int overheatTicks,boolean insulationFailed,
                       boolean conductorFailed,BlockPos lastPosition,Vec3 pointA,Vec3 pointB) {
    static final String KEY="IEDCableV2";
    record Endpoint(BlockPos pos,int terminal,java.util.UUID junction){
        Endpoint(BlockPos pos,int terminal){this(pos,terminal,null);}
        Endpoint {Objects.requireNonNull(pos);if(terminal<0||terminal>255||junction!=null&&terminal!=0)throw new IllegalArgumentException("terminal");}
        CompoundTag write(){var t=new CompoundTag();t.putLong("Pos",pos.asLong());t.putInt("Terminal",terminal);if(junction!=null)t.putUUID("Junction",junction);return t;}
        static Endpoint read(CompoundTag t){
            if(!t.contains("Pos",Tag.TAG_LONG)||!t.contains("Terminal",Tag.TAG_INT)||t.contains("Junction")&&!t.hasUUID("Junction"))throw new IllegalArgumentException("endpoint");
            return new Endpoint(BlockPos.of(t.getLong("Pos")),t.getInt("Terminal"),t.hasUUID("Junction")?t.getUUID("Junction"):null);
        }
        Endpoint offset(BlockPos delta){if(junction!=null&&!delta.equals(BlockPos.ZERO))throw new IllegalArgumentException("cannot relocate virtual junction");return new Endpoint(pos.offset(delta),terminal,junction);}
    }
    CableSavedState {
        Objects.requireNonNull(a);Objects.requireNonNull(b);Objects.requireNonNull(item);Objects.requireNonNull(lastPosition);
        if(a.equals(b)||count<1||count>65536||!Float.isFinite(temperature)||overheatTicks<0||overheatTicks>127)
            throw new IllegalArgumentException("invalid cable state");
        // Reuse the validated, backend-neutral coordinate frame.
        new CableEntityFrame(0,new CompoundTag(),pointA,pointB);
    }
    CompoundTag write(){
        var t=new CompoundTag();t.putInt("Schema",2);t.put("A",a.write());t.put("B",b.write());
        t.putString("Item",item.toString());t.putInt("Count",count);t.putInt("Color",color);
        t.putFloat("Temperature",temperature);t.putInt("OverheatTicks",overheatTicks);
        t.putBoolean("InsulationFailed",insulationFailed);t.putBoolean("ConductorFailed",conductorFailed);
        t.putLong("LastPosition",lastPosition.asLong());
        t.put("Geometry",new CableEntityFrame(0,new CompoundTag(),pointA,pointB).write());
        return t;
    }
    static CableSavedState read(CompoundTag t){
        if(!t.contains("Schema",Tag.TAG_INT)||t.getInt("Schema")!=2
            ||!t.contains("A",Tag.TAG_COMPOUND)||!t.contains("B",Tag.TAG_COMPOUND)
            ||!t.contains("Item",Tag.TAG_STRING)||!t.contains("Count",Tag.TAG_INT)
            ||!t.contains("Color",Tag.TAG_INT)||!t.contains("Temperature",Tag.TAG_FLOAT)
            ||!t.contains("OverheatTicks",Tag.TAG_INT)||!t.contains("LastPosition",Tag.TAG_LONG)
            ||!t.contains("Geometry",Tag.TAG_COMPOUND))throw new IllegalArgumentException("invalid IED cable schema");
        var id=ResourceLocation.tryParse(t.getString("Item"));
        if(id==null||t.getString("Item").isBlank())throw new IllegalArgumentException("invalid item identity");
        var geometry=CableEntityFrame.read(t.getCompound("Geometry"));
        return new CableSavedState(Endpoint.read(t.getCompound("A")),Endpoint.read(t.getCompound("B")),id,
            t.getInt("Count"),t.getInt("Color"),t.getFloat("Temperature"),t.getInt("OverheatTicks"),
            t.getBoolean("InsulationFailed"),t.getBoolean("ConductorFailed"),BlockPos.of(t.getLong("LastPosition")),geometry.a(),geometry.b());
    }
    CableSavedState relocate(BlockPos now){
        if(lastPosition.equals(now))return this;
        var delta=now.subtract(lastPosition);
        var v=new Vec3(delta.getX(),delta.getY(),delta.getZ());
        return new CableSavedState(a.offset(delta),b.offset(delta),item,count,color,temperature,overheatTicks,
            insulationFailed,conductorFailed,now,pointA==null?null:pointA.add(v),pointB==null?null:pointB.add(v));
    }
}
