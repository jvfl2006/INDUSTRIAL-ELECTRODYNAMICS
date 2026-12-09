package io.github.jvfl2006.industrialelectrodynamics;
import java.util.List;
import java.util.UUID;
import io.github.jvfl2006.industrialelectrodynamics.base.IedEntityBehaviour;
import io.github.jvfl2006.industrialelectrodynamics.physics.MotionProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
/** Registered phase, converter and protection views. Native graph alone owns their live models. */
final class NativeCabinetEntity extends IedDeviceBlockEntity{
    private UUID token;private CompoundTag seed;private final MotionTrack visual=new MotionTrack();private float fanAngle,previousFanAngle,fanStep;
    NativeCabinetEntity(BlockEntityType<?> type,BlockPos p,BlockState s){super(type,p,s);}
    @Override public void addBehaviours(List<IedEntityBehaviour> behaviours){}
    @Override String nativeDeviceType(){
        var b=getBlockState().getBlock();if(b instanceof NativePhaseBlock p)return "phase:"+p.kind.name();if(b instanceof NativeConverterBlock c)return "converter:"+c.kind.name();if(b instanceof NativeProtectionBlock r)return "protection:"+r.kind.name();throw new IllegalStateException("unknown cabinet");
    }
    private String key(){return nativeDeviceType().startsWith("phase:")?"IEDPhase":nativeDeviceType().startsWith("converter:")?"IEDConverter":"IEDProtection";}
    @Override UUID nativeDeviceToken(){if(token==null)token=UUID.randomUUID();return token;}
    @Override void writeNativeInitialState(CompoundTag t){
        if(seed!=null){t.put(key(),seed.copy());return;}
        var b=getBlockState().getBlock();
        if(b instanceof NativePhaseBlock p)new EmbeddedPhaseModel(p.kind).writeState(t);
        else if(b instanceof NativeConverterBlock c){if(c.kind.advanced())t.put("IEDConverter",new EmbeddedAdvancedConverter(c.kind,new CompoundTag()).snapshot().getCompound("IEDConverter"));else new EmbeddedConverterModel(c.kind).writeState(t);}
        else if(b instanceof NativeProtectionBlock r){if(r.kind==ProtectionKind.SYNC)t.put("IEDProtection",new EmbeddedSynchronizer(new CompoundTag()).snapshot().getCompound("IEDProtection"));else new EmbeddedProtectionModel(r.kind).writeState(t);}
        else throw new IllegalStateException("unknown cabinet");
    }
    @Override protected void read(CompoundTag t,boolean client){super.read(t,client);if(!client&&t.hasUUID("IEDGridToken"))token=t.getUUID("IEDGridToken");if(t.contains(key(),10))seed=t.getCompound(key()).copy();}
    @Override protected void write(CompoundTag t,boolean client){super.write(t,client);if(!client)t.putUUID("IEDGridToken",nativeDeviceToken());if(!writeNativeProjection(t,key()))writeNativeInitialState(t);}
    @Override public void tick(){
        super.tick();if(level==null||!level.isClientSide)return;
        var state=getBlockState();
        if(state.hasProperty(EquipmentMotionProperties.MOTION))visual.tick(state.getValue(EquipmentMotionProperties.MOTION));
        if(state.hasProperty(EquipmentMotionProperties.FAN)){
            previousFanAngle=fanAngle;fanStep=state.getValue(EquipmentMotionProperties.FAN)*12f;
            fanAngle=(fanAngle+fanStep)%360f;
        }
    }
    float visualFanAngle(float partial){return previousFanAngle+fanStep*Math.max(0,Math.min(1,partial));}
    @Override float visualMotion(float partial){return visual.fraction(partial,getBlockState().getValue(EquipmentMotionProperties.MOTION));}
    @Override void nativeVisualTick(ServerLevel server,CompoundTag state){
        super.nativeVisualTick(server,state);var s=getBlockState();var n=state.getCompound(key());var b=s.getBlock();var next=s;
        if(b instanceof NativePhaseBlock p&&!p.kind.board()&&p.kind!=PhaseKind.LINE)next=s.setValue(EquipmentMotionProperties.MOTION,n.getCompound("dynamics").getInt("motion"));
        else if(b instanceof NativeProtectionBlock){boolean trip=n.getBoolean("tripped");next=s.setValue(EquipmentMotionProperties.TRIPPED,trip).setValue(EquipmentMotionProperties.MOTION,MotionProfile.advance(s.getValue(EquipmentMotionProperties.MOTION),n.getBoolean("closed")&&!trip,5));}
        else if(b instanceof NativeConverterBlock){int fan=n.getBoolean("formed")?(int)Math.min(3,Math.ceil(Math.max(n.getDouble("load"),Math.min(1,n.getDouble("heat")/80))*3)):0;next=s.setValue(EquipmentMotionProperties.FAN,fan).setValue(EquipmentMotionProperties.FAULT,n.getBoolean("fault"));}
        if(next!=s){server.setBlock(worldPosition,next,3);setChanged();}
    }
}
