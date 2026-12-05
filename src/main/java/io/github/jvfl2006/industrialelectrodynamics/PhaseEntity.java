package io.github.jvfl2006.industrialelectrodynamics;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.IElectricEntity.CircuitBuilder;
public final class PhaseEntity extends IedElectricBlockEntity{
 private PhaseModel model;private UUID gridToken;private final MotionTrack visual=new MotionTrack();private int ticks;
 public PhaseEntity(BlockPos p,BlockState s){super(LabRegistry.PHASE_ENTITY.get(),p,s);}
 PhaseKind kind(){return ((PhaseBlock)getBlockState().getBlock()).kind;}
 private synchronized PhaseModel model(){if(model==null)model=new PhaseModel(kind());return model;}
 UUID persistentGridToken(){if(gridToken==null)gridToken=UUID.randomUUID();return gridToken;}
    @Override String nativeDeviceType(){return "phase:"+kind().name();}
    @Override java.util.UUID nativeDeviceToken(){return persistentGridToken();}
    @Override void writeNativeInitialState(CompoundTag t){writePhaseState(t);}

 private boolean wired(){return getElectricBehaviour()!=null&&getElectricBehaviour().getConnections().values().stream().anyMatch(v->!v.isEmpty());}
 public void configure(CompoundTag t){if(level instanceof ServerLevel server&&NativeAuthorityRuntime.configureFamily(server,this,t))return;if(kind()==PhaseKind.LINE&&wired())throw new IllegalArgumentException("Disconnect line before modifying its pi model");model().configure(t);setChanged();}
 @Override public boolean isNoisy(){return false;}
 @Override public void buildCircuit(CircuitBuilder b){model().buildCircuit(b);}
 @Override public void tick(){super.tick();if(level!=null&&level.isClientSide)visual.tick(getBlockState().getValue(GridBlock.MOTION));}
 float visualMotion(float partial){return visual.fraction(partial,getBlockState().getValue(GridBlock.MOTION));}
 @Override void nativeVisualTick(ServerLevel server,CompoundTag state){
   super.nativeVisualTick(server,state);if(kind().board()||kind()==PhaseKind.LINE)return;
   int motion=state.getCompound("IEDPhase").getCompound("dynamics").getInt("motion");var bs=getBlockState();
   if(bs.getValue(GridBlock.MOTION)!=motion){server.setBlock(worldPosition,bs.setValue(GridBlock.MOTION,motion),3);setChanged();}
 }
 @Override public void electricalTick(){
   if(!(level instanceof ServerLevel l))return;
   model().cabinetReady(PersistentGridRuntime.structureReady(this,CabinetAssembly.complete(l,worldPosition,getBlockState())));
   if(model().rebuildPending()){getElectricBehaviour().rebuildCircuit(false);notifyUpdate();}
   model().endTick(l.getGameTime());int motion=model().motion();
   if(!kind().board()&&kind()!=PhaseKind.LINE&&getBlockState().getValue(GridBlock.MOTION)!=motion)level.setBlock(worldPosition,getBlockState().setValue(GridBlock.MOTION,motion),3);
   if(++ticks%20==0)setChanged();PersistentGridRuntime.checkpointLoaded(this);
 }
 void readPhaseState(CompoundTag t){model().readState(t);}
 void writePhaseState(CompoundTag t){model().writeState(t);}
 @Override protected void read(CompoundTag t,boolean client){if(t.hasUUID("IEDGridToken"))gridToken=t.getUUID("IEDGridToken");readPhaseState(t);super.read(t,client);}
 @Override protected void write(CompoundTag t,boolean client){super.write(t,client);t.putUUID("IEDGridToken",persistentGridToken());if(!writeNativeProjection(t,"IEDPhase"))writePhaseState(t);}
 synchronized CompoundTag apiPanel(){return model==null?null:panelData();}
 public CompoundTag panelData(){return model().panelData(wired());}
}
