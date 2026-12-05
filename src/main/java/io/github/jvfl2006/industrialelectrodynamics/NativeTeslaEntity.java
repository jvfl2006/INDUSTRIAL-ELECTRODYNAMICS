package io.github.jvfl2006.industrialelectrodynamics;
import java.util.List;
import java.util.UUID;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.jvfl2006.industrialelectrodynamics.physics.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
final class NativeTeslaEntity extends IedDeviceBlockEntity {
 private UUID token;private CompoundTag seed;
 NativeTeslaEntity(BlockPos p,BlockState s){super(LabRegistry.TESLA_ENTITY.get(),p,s);}
 @Override public void addBehaviours(List<BlockEntityBehaviour> behaviours){}
 @Override String nativeDeviceType(){return "tesla";}
 @Override UUID nativeDeviceToken(){if(token==null)token=UUID.randomUUID();return token;}
 @Override void writeNativeInitialState(CompoundTag t){
  var n=seed==null?new CompoundTag():seed.copy();
  if(seed==null){n.putInt("p",50);n.putInt("s",200);n.putDouble("trim",1);n.putDouble("power",.25);n.putBoolean("formed",false);n.putBoolean("enabled",false);var c=new TeslaController(TeslaGridModel.defaults());TeslaGridModel.writeElectrical(n,c,new TeslaInputModel(c));}
  t.put("IEDTesla",n);
 }
 @Override PersistentGridFootprint nativeDynamicFootprint(){return seed!=null&&seed.getBoolean("formed")&&seed.contains("IEDFootprint",9)?PersistentGridFootprint.read(seed):null;}
 @Override protected void read(CompoundTag t,boolean client){super.read(t,client);if(!client&&t.hasUUID("IEDGridToken"))token=t.getUUID("IEDGridToken");if(t.contains("IEDTesla",10))seed=t.getCompound("IEDTesla").copy();}
 @Override protected void write(CompoundTag t,boolean client){super.write(t,client);if(!client)t.putUUID("IEDGridToken",nativeDeviceToken());if(!writeNativeProjection(t,"IEDTesla"))writeNativeInitialState(t);}
 @Override void nativeVisualTick(ServerLevel server,CompoundTag state){
  super.nativeVisualTick(server,state);
  if(server.getGameTime()%10!=0)return;
  var n=state.getCompound("IEDTesla");if(!n.getBoolean("formed")||!n.contains("center",4))return;
  var layout=new TeslaStructure.Layout(BlockPos.of(n.getLong("center")),n.getInt("radius"),n.getInt("sections"));
  if(TeslaStructure.valid(server,layout))TeslaStructure.syncVisuals(server,layout,new TeslaDesign(layout.radius(),layout.secondary(),n.getInt("p"),n.getInt("s"),n.getDouble("trim")));
 }
}
