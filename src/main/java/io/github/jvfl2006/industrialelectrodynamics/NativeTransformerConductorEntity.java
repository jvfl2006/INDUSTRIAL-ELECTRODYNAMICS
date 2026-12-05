package io.github.jvfl2006.industrialelectrodynamics;
import java.util.List;
import java.util.UUID;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;
final class NativeTransformerConductorEntity extends IedDeviceBlockEntity{
 private UUID token;private CompoundTag seed;
 NativeTransformerConductorEntity(BlockPos p,BlockState s){super(LabRegistry.TRANSFORMER_CONDUCTOR_ENTITY.get(),p,s);}
 private boolean bushing(){return ((NativeTransformerConductorBlock)getBlockState().getBlock()).bushing;}
 @Override public void addBehaviours(List<BlockEntityBehaviour> behaviours){}
 @Override String nativeDeviceType(){return bushing()?"conductor:bushing":"conductor:busbar";}
 @Override UUID nativeDeviceToken(){if(token==null)token=UUID.randomUUID();return token;}
 @Override void writeNativeInitialState(CompoundTag t){var n=seed==null?new CompoundTag():seed.copy();n.putString("axis",getBlockState().getValue(FACING).getName());t.put("IEDConductor",n);}
 @Override protected void read(CompoundTag t,boolean client){super.read(t,client);if(!client&&t.hasUUID("IEDGridToken"))token=t.getUUID("IEDGridToken");if(t.contains("IEDConductor",10))seed=t.getCompound("IEDConductor").copy();}
 @Override protected void write(CompoundTag t,boolean client){super.write(t,client);if(!client)t.putUUID("IEDGridToken",nativeDeviceToken());if(!writeNativeProjection(t,"IEDConductor"))writeNativeInitialState(t);}
 String description(){return (bushing()?"Feedthrough | inner / outer":"Single-pole busbar | A / B")+" | R = "+(bushing()?.0004:.00015)+" ohm | wire either end";}
}
