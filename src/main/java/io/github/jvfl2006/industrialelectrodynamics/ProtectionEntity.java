package io.github.jvfl2006.industrialelectrodynamics;
import java.util.UUID;
import io.github.jvfl2006.industrialelectrodynamics.physics.MotionProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.IElectricEntity.CircuitBuilder;
public final class ProtectionEntity extends IedElectricBlockEntity{
    private ProtectionModel model;private UUID gridToken;private int ticks;private final MotionTrack visual=new MotionTrack();
    public ProtectionEntity(BlockPos p,BlockState s){super(LabRegistry.PROTECTION_ENTITY.get(),p,s);}
    ProtectionKind kind(){return ((ProtectionBlock)getBlockState().getBlock()).kind;}
    private synchronized ProtectionModel model(){if(model==null)model=new ProtectionModel(kind());return model;}
    UUID persistentGridToken(){if(gridToken==null)gridToken=UUID.randomUUID();return gridToken;}
    @Override String nativeDeviceType(){return "protection:"+kind().name();}
    @Override java.util.UUID nativeDeviceToken(){return persistentGridToken();}
    @Override void writeNativeInitialState(CompoundTag t){writeProtectionState(t);}

    @Override public boolean isNoisy(){return false;}
    @Override public void buildCircuit(CircuitBuilder b){model().buildCircuit(b);}
    public void configure(CompoundTag t){if(level instanceof ServerLevel server&&NativeAuthorityRuntime.configureFamily(server,this,t))return;model().configure(t);setChanged();}
    @Override public void tick(){super.tick();if(level==null)return;if(level.isClientSide){visual.tick(getBlockState().getValue(GridBlock.MOTION));return;}if(!NativeAuthorityRuntime.suppressed(level)){model().endTick();PersistentGridRuntime.checkpointLoaded(this);}}
    float visualMotion(float partial){return visual.fraction(partial,getBlockState().getValue(GridBlock.MOTION));}
    @Override void nativeVisualTick(ServerLevel server,CompoundTag state){
        super.nativeVisualTick(server,state);var n=state.getCompound("IEDProtection");var s=getBlockState();boolean tripped=n.getBoolean("tripped");
        int next=MotionProfile.advance(s.getValue(GridBlock.MOTION),n.getBoolean("closed")&&!tripped,5);
        var visual=s.setValue(ProtectionBlock.TRIPPED,tripped).setValue(GridBlock.MOTION,next);if(visual!=s){server.setBlock(worldPosition,visual,3);setChanged();}
    }
    @Override public void electricalTick(){
        if(!(level instanceof ServerLevel l))return;
        var s=getBlockState();model().cabinetReady(PersistentGridRuntime.structureReady(this,CabinetAssembly.complete(l,worldPosition,s)));int next=MotionProfile.advance(s.getValue(GridBlock.MOTION),model().closed(),5);boolean tripped=model().tripped();
        if(s.getValue(ProtectionBlock.TRIPPED)!=tripped||s.getValue(GridBlock.MOTION)!=next){l.setBlock(worldPosition,s.setValue(ProtectionBlock.TRIPPED,tripped).setValue(GridBlock.MOTION,next),3);setChanged();}
        if(++ticks%20==0)setChanged();
    }
    void readProtectionState(CompoundTag t){model().readState(t);}
    void writeProtectionState(CompoundTag t){model().writeState(t);}
    @Override protected void read(CompoundTag t,boolean client){super.read(t,client);if(t.hasUUID("IEDGridToken"))gridToken=t.getUUID("IEDGridToken");readProtectionState(t);}
    @Override protected void write(CompoundTag t,boolean client){super.write(t,client);t.putUUID("IEDGridToken",persistentGridToken());if(!writeNativeProjection(t,"IEDProtection"))writeProtectionState(t);}
    synchronized CompoundTag apiPanel(){return model==null?null:panelData();}
    public CompoundTag panelData(){return model().panelData();}
}
