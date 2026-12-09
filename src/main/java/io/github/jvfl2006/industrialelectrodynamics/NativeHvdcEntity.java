package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import io.github.jvfl2006.industrialelectrodynamics.base.IedEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
final class NativeHvdcEntity extends IedDeviceBlockEntity{
    private UUID token;private CompoundTag seed;
    NativeHvdcEntity(BlockPos p,BlockState s){super(LabRegistry.HVDC_ENTITY.get(),p,s);}
    // Client view of authoritative projected NBT; no second simulation.
    boolean visualFormed(){return seed!=null&&seed.getBoolean("formed");}
    boolean visualEnabled(){return visualFormed()&&seed.getBoolean("enabled")&&seed.getString("fault").isEmpty();}
    boolean visualFault(){return seed!=null&&!seed.getString("fault").isEmpty();}
    @Override public void addBehaviours(List<IedEntityBehaviour> b){}
    HvdcRating rating(){return ((NativeHvdcBlock)getBlockState().getBlock()).rating;}
    @Override String nativeDeviceType(){return "hvdc:"+rating().name();}
    @Override UUID nativeDeviceToken(){if(token==null)token=UUID.randomUUID();return token;}
    @Override void writeNativeInitialState(CompoundTag t){t.put("IEDHvdc",seed==null?new EmbeddedHvdcConverter(rating(),new CompoundTag()).snapshot().getCompound("IEDHvdc"):seed.copy());}
    @Override PersistentGridFootprint nativeDynamicFootprint(){return seed!=null&&seed.getBoolean("formed")&&seed.contains("IEDFootprint",9)?PersistentGridFootprint.read(seed):null;}
    @Override protected void read(CompoundTag t,boolean client){super.read(t,client);if(!client&&t.hasUUID("IEDGridToken"))token=t.getUUID("IEDGridToken");if(t.contains("IEDHvdc",10))seed=t.getCompound("IEDHvdc").copy();}
    @Override protected void write(CompoundTag t,boolean client){super.write(t,client);if(!client)t.putUUID("IEDGridToken",nativeDeviceToken());if(!writeNativeProjection(t,"IEDHvdc"))writeNativeInitialState(t);}
}
