package io.github.jvfl2006.industrialelectrodynamics;
import java.util.List;
import java.util.UUID;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
/** Seed only: all live charger energy, controls and measurements belong to the native graph. */
final class NativeLeadChargerEntity extends IedDeviceBlockEntity{
    private UUID token;
    private final LeadChargerModel seed=new LeadChargerModel();
    NativeLeadChargerEntity(BlockPos p,BlockState s){super(LabRegistry.LEAD_CHARGER_ENTITY.get(),p,s);}
    @Override public void addBehaviours(List<BlockEntityBehaviour> behaviours){}
    @Override String nativeDeviceType(){return "lead_charger";}
    @Override UUID nativeDeviceToken(){if(token==null)token=UUID.randomUUID();return token;}
    @Override void writeNativeInitialState(CompoundTag t){seed.writeState(t);}
    @Override protected void read(CompoundTag t,boolean client){super.read(t,client);if(!client&&t.hasUUID("IEDGridToken"))token=t.getUUID("IEDGridToken");if(t.contains("IEDLeadCharger",10))seed.readState(t);}
    @Override protected void write(CompoundTag t,boolean client){super.write(t,client);if(!client)t.putUUID("IEDGridToken",nativeDeviceToken());if(!writeNativeProjection(t,"IEDLeadCharger"))writeNativeInitialState(t);}
}
