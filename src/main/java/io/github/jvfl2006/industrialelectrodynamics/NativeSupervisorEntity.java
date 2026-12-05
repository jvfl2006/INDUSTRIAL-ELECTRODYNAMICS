package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
final class NativeSupervisorEntity extends IedDeviceBlockEntity{
 private UUID token;private CompoundTag seed;
 NativeSupervisorEntity(BlockPos p,BlockState s){super(LabRegistry.SUPERVISOR_ENTITY.get(),p,s);}
 @Override public void addBehaviours(List<BlockEntityBehaviour> behaviours){}
 @Override String nativeDeviceType(){return "supervisor";}
 @Override UUID nativeDeviceToken(){if(token==null)token=UUID.randomUUID();return token;}
 @Override void writeNativeInitialState(CompoundTag t){var n=seed==null?new CompoundTag():seed.copy();if(seed==null){n.putInt("p",100);n.putInt("s",100);n.putBoolean("formed",false);}t.put("IEDSupervisor",n);}
 @Override PersistentGridFootprint nativeDynamicFootprint(){return seed!=null&&seed.getBoolean("formed")&&seed.contains("IEDFootprint",9)?PersistentGridFootprint.read(seed):null;}
 @Override protected void read(CompoundTag t,boolean client){super.read(t,client);if(!client&&t.hasUUID("IEDGridToken"))token=t.getUUID("IEDGridToken");if(t.contains("IEDSupervisor",10))seed=t.getCompound("IEDSupervisor").copy();}
 @Override protected void write(CompoundTag t,boolean client){super.write(t,client);if(!client)t.putUUID("IEDGridToken",nativeDeviceToken());if(!writeNativeProjection(t,"IEDSupervisor"))writeNativeInitialState(t);}
}
