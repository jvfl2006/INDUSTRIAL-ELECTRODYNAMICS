package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import io.github.jvfl2006.industrialelectrodynamics.base.IedEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
final class NativeLinkedCoilEntity extends IedDeviceBlockEntity{
 private UUID token;private int turns=100;
 NativeLinkedCoilEntity(BlockPos p,BlockState s){super(LabRegistry.COIL_ENTITY.get(),p,s);}
 @Override public void addBehaviours(List<IedEntityBehaviour> behaviours){}
 @Override String nativeDeviceType(){return ((NativeLinkedCoilBlock)getBlockState().getBlock()).secondary?"coil:secondary":"coil:primary";}
 @Override UUID nativeDeviceToken(){if(token==null)token=UUID.randomUUID();return token;}
 @Override int visualTurns(){return turns;}
 @Override void writeNativeInitialState(CompoundTag t){t.put("IEDCoil",new CompoundTag());}
 @Override protected void read(CompoundTag t,boolean client){super.read(t,client);if(!client&&t.hasUUID("IEDGridToken"))token=t.getUUID("IEDGridToken");if(t.contains("IEDVisualTurns"))turns=Math.max(0,Math.min(400,t.getInt("IEDVisualTurns")));}
 @Override protected void write(CompoundTag t,boolean client){super.write(t,client);if(!client)t.putUUID("IEDGridToken",nativeDeviceToken());if(!writeNativeProjection(t,"IEDCoil"))writeNativeInitialState(t);t.putInt("IEDVisualTurns",turns);}
 @Override void nativeVisualTick(ServerLevel server,CompoundTag state){super.nativeVisualTick(server,state);if(server.getGameTime()%20==0){var owner=NativeAuthorityRuntime.durable(server);if(owner!=null&&owner.healthy()){int next=owner.grid().windingVisual(nativeDeviceToken());if(next!=turns){turns=next;setChanged();notifyUpdate();}}}}
 String description(){return "Winding section | visual fill "+turns+" turns/cell";}
}
