package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import org.patryk3211.powergrid.electricity.base.IElectricEntity.CircuitBuilder;

/** Loaded view of the shared charger model. */
public final class LeadChargerEntity extends IedElectricBlockEntity {
    private final LeadChargerModel model=new LeadChargerModel();
    private java.util.UUID gridToken;
    private int ticks;
    public LeadChargerEntity(BlockPos p,BlockState s){super(LabRegistry.LEAD_CHARGER_ENTITY.get(),p,s);}
    @Override public boolean isNoisy(){return false;}
    @Override public void buildCircuit(CircuitBuilder b){LeadChargerCircuit.build(b,model);}
    public void configure(CompoundTag t){if(level instanceof net.minecraft.server.level.ServerLevel server&&NativeAuthorityRuntime.configureFamily(server,this,t))return;model.configure(t);setChanged();}
    java.util.UUID persistentGridToken(){if(gridToken==null)gridToken=java.util.UUID.randomUUID();return gridToken;}
    @Override String nativeDeviceType(){return "lead_charger";}
    @Override java.util.UUID nativeDeviceToken(){return persistentGridToken();}
    @Override void writeNativeInitialState(CompoundTag t){writeChargerState(t);}

    void readChargerState(CompoundTag t){model.readState(t);}
    void writeChargerState(CompoundTag t){model.writeState(t);}
    @Override public void electricalTick(){if(++ticks%20==0)setChanged();PersistentGridRuntime.checkpointLoaded(this);}
    @Override protected void read(CompoundTag t,boolean client){
        super.read(t,client);readChargerState(t);
        if(!client&&t.hasUUID("IEDGridToken"))gridToken=t.getUUID("IEDGridToken");
    }
    @Override protected void write(CompoundTag t,boolean client){
        super.write(t,client);if(!writeNativeProjection(t,"IEDLeadCharger"))writeChargerState(t);
        if(!client)t.putUUID("IEDGridToken",persistentGridToken());
    }
    CompoundTag panelData(){return model.panelData();}
}
