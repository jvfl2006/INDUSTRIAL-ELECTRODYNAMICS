package io.github.jvfl2006.industrialelectrodynamics;
import java.util.List;
import java.util.UUID;
import io.github.jvfl2006.industrialelectrodynamics.base.IedEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
final class NativeCellChargerEntity extends IedDeviceBlockEntity {
    private UUID token;private final CellChargerModel seed;private final CellChargerModel.Rating rating;
    NativeCellChargerEntity(BlockPos p,BlockState s){super(LabRegistry.CELL_CHARGER_ENTITY.get(),p,s);rating=((NativeCellChargerBlock)s.getBlock()).rating;seed=new CellChargerModel(rating);}
    @Override public void addBehaviours(List<IedEntityBehaviour> list){}
    @Override String nativeDeviceType(){return "cell_charger:"+rating.name();}
    @Override UUID nativeDeviceToken(){if(token==null)token=UUID.randomUUID();return token;}
    @Override void writeNativeInitialState(CompoundTag t){seed.write(t);}
    @Override protected void read(CompoundTag t,boolean client){super.read(t,client);if(!client&&t.hasUUID("IEDGridToken"))token=t.getUUID("IEDGridToken");if(t.contains(CellChargerModel.KEY,10))seed.read(t);}
    @Override protected void write(CompoundTag t,boolean client){super.write(t,client);if(!client)t.putUUID("IEDGridToken",nativeDeviceToken());if(!writeNativeProjection(t,CellChargerModel.KEY))writeNativeInitialState(t);}
}
