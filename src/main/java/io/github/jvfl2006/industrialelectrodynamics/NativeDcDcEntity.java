package io.github.jvfl2006.industrialelectrodynamics;
import java.util.List;
import java.util.UUID;
import io.github.jvfl2006.industrialelectrodynamics.base.IedEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
final class NativeDcDcEntity extends IedDeviceBlockEntity {
    private UUID token;
    private CompoundTag seed=new CompoundTag();
    NativeDcDcEntity(BlockPos p,BlockState s){super(LabRegistry.DC_DC_ENTITY.get(),p,s);}
    @Override public void addBehaviours(List<IedEntityBehaviour> list){}
    @Override String nativeDeviceType(){return "dc_dc:"+((NativeDcDcBlock)getBlockState().getBlock()).rating.name();}
    @Override UUID nativeDeviceToken(){if(token==null)token=UUID.randomUUID();return token;}
    @Override void writeNativeInitialState(CompoundTag t){t.put("IEDDcDc",seed.copy());}
    @Override protected void read(CompoundTag t,boolean client){super.read(t,client);if(!client&&t.hasUUID("IEDGridToken"))token=t.getUUID("IEDGridToken");if(t.contains("IEDDcDc",10))seed=t.getCompound("IEDDcDc").copy();}
    @Override protected void write(CompoundTag t,boolean client){super.write(t,client);if(!client)t.putUUID("IEDGridToken",nativeDeviceToken());if(!writeNativeProjection(t,"IEDDcDc"))writeNativeInitialState(t);}
}
