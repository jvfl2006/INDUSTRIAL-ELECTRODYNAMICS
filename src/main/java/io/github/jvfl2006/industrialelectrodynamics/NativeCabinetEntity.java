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
    private UUID token;private CompoundTag seed;private final MotionTrack visual=new MotionTrack();private final FanMotionTrack fan=new FanMotionTrack();
    private float syncAngle,prevSyncAngle,syncDeltaHz,syncTempC=25,syncLoadPct;
    private boolean syncArmed,syncReady,syncMeasured,syncClosed,syncSeqMatch;
    private long lastSyncPushTick;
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
    @Override protected void read(CompoundTag t,boolean client){super.read(t,client);if(!client&&t.hasUUID("IEDGridToken"))token=t.getUUID("IEDGridToken");if(t.contains(key(),10))seed=t.getCompound(key()).copy();
        if(client&&t.contains("SyncVis",10)){var v=t.getCompound("SyncVis");prevSyncAngle=syncAngle;syncAngle=v.getFloat("a");syncDeltaHz=v.getFloat("df");syncTempC=v.getFloat("tc");syncLoadPct=v.getFloat("lp");syncArmed=v.getBoolean("ar");syncReady=v.getBoolean("rd");syncMeasured=v.getBoolean("ms");syncClosed=v.getBoolean("cl");syncSeqMatch=v.getBoolean("sq");}
    }
    @Override protected void write(CompoundTag t,boolean client){super.write(t,client);if(!client)t.putUUID("IEDGridToken",nativeDeviceToken());if(!writeNativeProjection(t,key()))writeNativeInitialState(t);
        if(client&&"protection:SYNC".equals(nativeDeviceType())){var v=new CompoundTag();v.putFloat("a",syncAngle);v.putFloat("df",syncDeltaHz);v.putFloat("tc",syncTempC);v.putFloat("lp",syncLoadPct);v.putBoolean("ar",syncArmed);v.putBoolean("rd",syncReady);v.putBoolean("ms",syncMeasured);v.putBoolean("cl",syncClosed);v.putBoolean("sq",syncSeqMatch);t.put("SyncVis",v);}
    }
    @Override public void tick(){
        super.tick();if(level==null||!level.isClientSide)return;
        var state=getBlockState();
        if(state.hasProperty(EquipmentMotionProperties.MOTION))visual.tick(state.getValue(EquipmentMotionProperties.MOTION));
        if(state.hasProperty(EquipmentMotionProperties.FAN))fan.tick(state.getValue(EquipmentMotionProperties.FAN));
        if(state.getBlock() instanceof NativeProtectionBlock r&&r.kind==ProtectionKind.SYNC){
            int speed=syncLoadPct>2||syncTempC>45?(syncLoadPct>55||syncTempC>85?3:2):(syncClosed?1:0);
            fan.tick(speed);
            prevSyncAngle=syncAngle;
            if(syncMeasured&&!syncClosed&&Math.abs(syncDeltaHz)>0.002f){
                float step=syncDeltaHz*18f;
                syncAngle=((syncAngle+step+540f)%360f)-180f;
            }
        }
    }
    float visualFanAngle(float partial){return fan.angle(partial);}
    float visualSyncNeedle(float partial){
        float d=((syncAngle-prevSyncAngle+540f)%360f)-180f;
        return prevSyncAngle+d*partial;
    }
    boolean syncArmed(){return syncArmed;}boolean syncReady(){return syncReady;}boolean syncMeasured(){return syncMeasured;}boolean syncClosed(){return syncClosed;}boolean syncSeqMatch(){return syncSeqMatch;}
    float syncDeltaHz(){return syncDeltaHz;}float syncTempC(){return syncTempC;}float syncLoadPct(){return syncLoadPct;}
    @Override float visualMotion(float partial){return visual.fraction(partial,getBlockState().getValue(EquipmentMotionProperties.MOTION));}
    @Override public net.minecraft.world.phys.AABB getRenderBoundingBox(){
        var s=getBlockState();
        if(s.getBlock() instanceof NativeProtectionBlock r&&r.kind==ProtectionKind.SYNC&&s.getValue(CabinetAssembly.LARGE)){
            var front=s.getValue(IedHorizontalDeviceBlock.HORIZONTAL_FACING);
            var opp=CabinetAssembly.cell(worldPosition,front,CabinetLayout.SYNC,CabinetLayout.SYNC.cells()-1);
            return new net.minecraft.world.phys.AABB(
                Math.min(worldPosition.getX(),opp.getX())-0.5,Math.min(worldPosition.getY(),opp.getY()),Math.min(worldPosition.getZ(),opp.getZ())-0.5,
                Math.max(worldPosition.getX(),opp.getX())+1.5,Math.max(worldPosition.getY(),opp.getY())+1.5,Math.max(worldPosition.getZ(),opp.getZ())+1.5);
        }
        return super.getRenderBoundingBox();
    }
    @Override void nativeVisualTick(ServerLevel server,CompoundTag state){
        super.nativeVisualTick(server,state);var s=getBlockState();var n=state.getCompound(key());var b=s.getBlock();var next=s;
        if(b instanceof NativePhaseBlock p&&!p.kind.board()&&p.kind!=PhaseKind.LINE)next=s.setValue(EquipmentMotionProperties.MOTION,n.getCompound("dynamics").getInt("motion"));
        else if(b instanceof NativeProtectionBlock r){
            boolean trip=n.getBoolean("tripped");boolean cl=n.getBoolean("closed")&&!trip;
            next=s.setValue(EquipmentMotionProperties.TRIPPED,trip).setValue(EquipmentMotionProperties.MOTION,MotionProfile.advance(s.getValue(EquipmentMotionProperties.MOTION),cl,5));
            if(r.kind==ProtectionKind.SYNC){
                var panel=NativeAuthorityRuntime.livePanel(server,this);
                if(panel!=null){
                    float a=(float)panel.getDouble("angle"),df=(float)panel.getDouble("deltaHz"),tc=(float)panel.getDouble("tempC"),lp=(float)panel.getDouble("loadPct");
                    boolean ar=panel.getBoolean("armed"),rd=panel.getBoolean("ready"),ms=panel.getBoolean("measured"),sq=panel.getBoolean("sequenceMatch");
                    long now=server.getGameTime();
                    boolean changed=ar!=syncArmed||rd!=syncReady||ms!=syncMeasured||cl!=syncClosed||sq!=syncSeqMatch
                        ||Math.abs(a-syncAngle)>1.5f||Math.abs(df-syncDeltaHz)>0.02f||Math.abs(tc-syncTempC)>0.5f||Math.abs(lp-syncLoadPct)>1.0f;
                    if(changed&&now-lastSyncPushTick>=4){
                        syncAngle=a;syncDeltaHz=df;syncTempC=tc;syncLoadPct=lp;syncArmed=ar;syncReady=rd;syncMeasured=ms;syncClosed=cl;syncSeqMatch=sq;
                        lastSyncPushTick=now;
                        setChanged();
                        server.sendBlockUpdated(worldPosition,s,next,3);
                    }
                }
            }
        }
        else if(b instanceof NativeConverterBlock){int fan=n.getBoolean("formed")?(int)Math.min(3,Math.ceil(Math.max(n.getDouble("load"),Math.min(1,n.getDouble("heat")/80))*3)):0;next=s.setValue(EquipmentMotionProperties.FAN,fan).setValue(EquipmentMotionProperties.FAULT,n.getBoolean("fault"));}
        if(next!=s){server.setBlock(worldPosition,next,3);setChanged();}
    }
}
