package io.github.jvfl2006.industrialelectrodynamics;
import java.util.List;
import java.util.UUID;
import io.github.jvfl2006.industrialelectrodynamics.base.IedEntityBehaviour;
import io.github.jvfl2006.industrialelectrodynamics.physics.MotionProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
/** Native substation view: seed and mechanism projection, no PG behaviour or live duplicate model. */
final class NativeGridEntity extends IedDeviceBlockEntity{
    private UUID token;private CompoundTag seed;private final MotionTrack visual=new MotionTrack();
    NativeGridEntity(BlockPos p,BlockState s){super(LabRegistry.GRID_ENTITY.get(),p,s);}
    GridKind kind(){return ((NativeGridBlock)getBlockState().getBlock()).kind;}
    @Override public void addBehaviours(List<IedEntityBehaviour> behaviours){}
    @Override String nativeDeviceType(){return "grid:"+kind().name();}
    @Override UUID nativeDeviceToken(){if(token==null)token=UUID.randomUUID();return token;}
    @Override void writeNativeInitialState(CompoundTag t){
        var n=seed==null?new CompoundTag():seed.copy();var k=kind();var layout=LargeEquipmentAssembly.layout(getBlockState());
        if(seed==null){
            for(String key:List.of("heat","stress","fuseHeat","loss","insulationWear"))n.putDouble(key,0);
            n.putDouble("limit",k.rating);n.putDouble("gap",1);n.putInt("motion",0);
            if(k.airSwitch){var geometry=AirSwitchGeometry.of(layout);geometry.write(n);n.putDouble("gap",geometry.gap(0));}
            if(k==GridKind.GROUND)GroundElectrodeState.UNKNOWN.write(n);
        }
        if(level instanceof ServerLevel server){
            n.putBoolean("weatherWet",server.isRainingAt(worldPosition.above(layout==null||layout.down?1:layout.height)));
            if(k==GridKind.GROUND){double q=EarthNetwork.at(server,worldPosition.below(layout==null?1:layout.height));if(layout!=null)for(int j=1;j<layout.height;j++)for(var dir:net.minecraft.core.Direction.Plane.HORIZONTAL)q=Math.max(q,EarthNetwork.at(server,worldPosition.below(j).relative(dir)));new GroundElectrodeState(q,true).write(n);}
        }t.put("IEDGrid",n);
    }
    @Override protected void read(CompoundTag t,boolean client){super.read(t,client);if(!client&&t.hasUUID("IEDGridToken"))token=t.getUUID("IEDGridToken");if(t.contains("IEDGrid",10))seed=t.getCompound("IEDGrid").copy();}
    @Override protected void write(CompoundTag t,boolean client){super.write(t,client);if(!client)t.putUUID("IEDGridToken",nativeDeviceToken());if(!writeNativeProjection(t,"IEDGrid"))writeNativeInitialState(t);}
    void toggle(){
        if(!kind().switching||!(level instanceof ServerLevel server))return;
        var p=NativeAuthorityRuntime.livePanel(server,this);if(p.getBoolean("failed")||p.getBoolean("tripped"))return;
        if(!NativeAuthorityRuntime.commandSwitch(server,this,!p.getBoolean("requested"),false,p.getDouble("limit")))throw new IllegalStateException("native switch control unavailable");
    }
    /** Radio OPEN/CLOSE must be idempotent: ROR polling may repeat every tick. */
    void rorSetClosed(boolean closed){
        if(!kind().switching||!(level instanceof ServerLevel server))
            throw new IllegalArgumentException("Grid part does not support radio switching");
        var p=NativeAuthorityRuntime.livePanel(server,this);
        if(p.getBoolean("failed")||p.getBoolean("tripped"))
            throw new IllegalArgumentException("Cannot switch a failed or tripped grid device");
        if(p.getBoolean("requested")==closed)return;
        if(!NativeAuthorityRuntime.commandSwitch(server,this,closed,false,p.getDouble("limit")))
            throw new IllegalStateException("Native grid authority declined radio switch");
        setChanged();
    }
    @Override public void tick(){super.tick();if(level!=null&&level.isClientSide)visual.tick(getBlockState().getValue(EquipmentMotionProperties.MOTION));}
    @Override float visualMotion(float partial){return visual.fraction(partial,getBlockState().getValue(EquipmentMotionProperties.MOTION));}
    @Override void nativeVisualTick(ServerLevel server,CompoundTag state){
        super.nativeVisualTick(server,state);var n=state.getCompound("IEDGrid");var s=getBlockState();int motion=n.getInt("motion");
        boolean closed=kind()==GridKind.FUSE?!n.getBoolean("tripped"):MotionProfile.contactClosed(motion,n.getBoolean("closed")&&!n.getBoolean("tripped")&&!n.getBoolean("failed"));
        if(kind().switching||kind()==GridKind.FUSE){var next=s.setValue(EquipmentMotionProperties.MOTION,motion).setValue(EquipmentMotionProperties.CLOSED,closed);if(next!=s){server.setBlock(worldPosition,next,3);setChanged();}}
    }
    @Override public AABB getRenderBoundingBox(){var s=getBlockState();var l=LargeEquipmentAssembly.layout(s);return l==null?new AABB(worldPosition).inflate(kind().airSwitch?1:0):new AABB(worldPosition).minmax(new AABB(l.cell(worldPosition,LargeEquipmentAssembly.facing(s),l.cells()-1))).inflate(1);}
}
