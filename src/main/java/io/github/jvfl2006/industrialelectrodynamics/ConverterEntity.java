package io.github.jvfl2006.industrialelectrodynamics;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.IElectricEntity.CircuitBuilder;
public final class ConverterEntity extends IedElectricBlockEntity{
    private ConverterModel model;private UUID gridToken;private int ticks;
    public ConverterEntity(BlockPos p,BlockState s){super(LabRegistry.CONVERTER_ENTITY.get(),p,s);}
    ConverterKind kind(){return ((ConverterBlock)getBlockState().getBlock()).kind;}
    private synchronized ConverterModel model(){if(model==null)model=new ConverterModel(kind());return model;}
    UUID persistentGridToken(){if(gridToken==null)gridToken=UUID.randomUUID();return gridToken;}
    @Override String nativeDeviceType(){return "converter:"+kind().name();}
    @Override java.util.UUID nativeDeviceToken(){return persistentGridToken();}
    @Override void writeNativeInitialState(CompoundTag t){writeConverterState(t);}

    @Override public boolean isNoisy(){return false;}
    @Override public void buildCircuit(CircuitBuilder b){model().buildCircuit(b);}
    public void configure(CompoundTag t){if(level instanceof ServerLevel server&&NativeAuthorityRuntime.configureFamily(server,this,t))return;model().configure(t);setChanged();}
    @Override public void tick(){super.tick();if(level instanceof ServerLevel&&!NativeAuthorityRuntime.suppressed(level)){model().endTick();PersistentGridRuntime.checkpointLoaded(this);}}
    @Override void nativeVisualTick(ServerLevel server,CompoundTag state){
        super.nativeVisualTick(server,state);var n=state.getCompound("IEDConverter");var s=getBlockState();
        int fan=n.getBoolean("formed")?(int)Math.min(3,Math.ceil(Math.max(n.getDouble("load"),Math.min(1,n.getDouble("heat")/80))*3)):0;
        var next=s.setValue(ConverterBlock.FAN,fan).setValue(ConverterBlock.FAULT,n.getBoolean("fault"));if(next!=s){server.setBlock(worldPosition,next,3);setChanged();}
    }
    @Override public void electricalTick(){
        if(!(level instanceof ServerLevel l))return;
        var s=getBlockState();model().formed(PersistentGridRuntime.structureReady(this,((ConverterBlock)s.getBlock()).complete(l,worldPosition,s)));
        if(++ticks%5==0){int fan=model().fan();boolean fault=model().fault();if(s.getValue(ConverterBlock.FAN)!=fan||s.getValue(ConverterBlock.FAULT)!=fault)l.setBlock(worldPosition,s.setValue(ConverterBlock.FAN,fan).setValue(ConverterBlock.FAULT,fault),3);}
        if(ticks%20==0)setChanged();
    }
    void readConverterState(CompoundTag t){model().readState(t);}
    void writeConverterState(CompoundTag t){model().writeState(t);}
    @Override protected void read(CompoundTag t,boolean client){super.read(t,client);if(t.hasUUID("IEDGridToken"))gridToken=t.getUUID("IEDGridToken");readConverterState(t);}
    @Override protected void write(CompoundTag t,boolean client){super.write(t,client);t.putUUID("IEDGridToken",persistentGridToken());if(!writeNativeProjection(t,"IEDConverter"))writeConverterState(t);}
    synchronized CompoundTag apiPanel(){return model==null?null:panelData();}
    public CompoundTag panelData(){return model().panelData();}
}
