package io.github.jvfl2006.industrialelectrodynamics;
import java.util.List;
import java.util.UUID;
import io.github.jvfl2006.industrialelectrodynamics.base.IedEntityBehaviour;
import io.github.jvfl2006.industrialelectrodynamics.battery.*;
import io.github.jvfl2006.industrialelectrodynamics.physics.ResistorPhysics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
/** Native lab views contain a seed and visual projection only; no secondary solver or battery owner. */
final class NativeLabDeviceEntity extends IedDeviceBlockEntity{
    private UUID token;private CompoundTag seed;private int visualTicks;
    NativeLabDeviceEntity(BlockPos p,BlockState s){super(LabRegistry.DEVICE_ENTITY.get(),p,s);}
    private double lampWarm;
    int updateLamp(CompoundTag panel,int old){var k=kind();int target=UrbanLighting.target(k,panel.getDouble("watts"),panel.getDouble("vrms"),panel.getBoolean("measured"),panel.getBoolean("failed"));lampWarm=UrbanLighting.warm(k,lampWarm,target,.2);return UrbanLighting.stable(old,lampWarm);}
    LabKind kind(){return ((NativeLabDeviceBlock)getBlockState().getBlock()).kind;}
    private String key(){return kind().cellBattery()?"IEDCellPack":kind().battery()?"IEDBattery":"IEDDevice";}
    @Override public void addBehaviours(List<IedEntityBehaviour> behaviours){}
    @Override String nativeDeviceType(){return kind().name();}
    @Override UUID nativeDeviceToken(){if(token==null)token=UUID.randomUUID();return token;}
    private CompoundTag initial(){
        var n=new CompoundTag();var k=kind();
        if(k.cellBattery()){n.putInt("schema",CellPackNbt.SCHEMA);n.putDouble("ambient",25);n.putIntArray("stock",new int[4]);}
        else if(k.battery()){
            var s=k.leadBattery()?BatteryPhysics.restore(0,1,0,25,0,1,0,0,true):BatteryPhysics.fresh(.5);
            n.putInt("schema",1);n.putDouble("solvedSeconds",0);n.putString("chemistry","LEAD_AGM");
            n.putDouble("soc",s.soc());n.putDouble("soh",s.soh());n.putDouble("polarization",s.polarization());n.putDouble("temperature",s.celsius());n.putDouble("cycles",s.cycles());n.putDouble("damage",s.damage());n.putDouble("heatJ",s.heatJ());n.putDouble("terminalJ",s.terminalJ());n.putBoolean("failed",s.failed());n.putBoolean("isolated",k.leadBattery());n.putString("fault","");
            if(k.leadBattery()){n.putBoolean("invalidLeadSave",false);n.putIntArray("stock",new int[LeadAcidMaterial.values().length]);}
        }else{
            n.putDouble("value",k.defaultValue);n.putDouble("resistance",k.defaultResistance);n.putDouble("stored",0);n.putDouble("reactiveVoltage",0);n.putDouble("reactiveCurrent",0);
            if(k.resistive()){var h=ResistorPhysics.State.COLD;n.putDouble("temperature",h.celsius());n.putDouble("dissipated",h.energy());n.putDouble("damage",h.damage());n.putBoolean("failed",h.failed());n.putDouble("resistorSolvedSeconds",0);}
        }return n;
    }
    @Override void writeNativeInitialState(CompoundTag t){t.put(key(),seed==null?initial():seed.copy());}
    @Override protected void read(CompoundTag t,boolean client){super.read(t,client);if(!client&&t.hasUUID("IEDGridToken"))token=t.getUUID("IEDGridToken");if(t.contains(key(),10))seed=t.getCompound(key()).copy();}
    @Override protected void write(CompoundTag t,boolean client){super.write(t,client);if(!client)t.putUUID("IEDGridToken",nativeDeviceToken());if(!writeNativeProjection(t,key()))writeNativeInitialState(t);}
    void configure(double value,double resistance){
        if(!(level instanceof ServerLevel server))throw new IllegalStateException("native lab server required");
        boolean applied=kind().resistive()?NativeAuthorityRuntime.configureResistor(server,this,resistance):kind().passive()&&NativeAuthorityRuntime.configureReactive(server,this,value,resistance);
        if(!applied)throw new IllegalStateException("native lab control unavailable");
    }
    @Override void nativeVisualTick(ServerLevel server,CompoundTag state){
        super.nativeVisualTick(server,state);var s=getBlockState();var k=kind();var n=state.getCompound(key());visualTicks++;
        if(k.luminaire())return; // Brightness is applied from the committed measurement, not temperature.
        if(k.resistive()){
            double temp=n.getDouble("temperature");var next=s.setValue(ResistorVisualProperties.HOT,temp>=525).setValue(ResistorVisualProperties.FAILED,n.getBoolean("failed"));
            if(next!=s){server.setBlock(worldPosition,next,3);setChanged();}
            if(visualTicks%10==0&&temp>k.resistor.failureC()*.8){var layout=LargeEquipmentAssembly.layout(s);var c=layout==null?worldPosition.getCenter():layout.world(worldPosition,LargeEquipmentAssembly.facing(s),new Vec3(layout.width*8,layout.height*16-2,layout.depth*8));server.sendParticles(ParticleTypes.SMOKE,c.x,c.y,c.z,3,.15,.15,.15,.015);}
        }else if(k.constructedBattery()){
            var design=n.contains("design",10)?n.getCompound("design"):n.getCompound("draft");boolean sealed=n.contains("design",10)||n.getBoolean("invalidLeadSave"),reversed=design.getBoolean("reversed");
            var next=s.setValue(BatteryVisualProperties.SEALED,sealed).setValue(BatteryVisualProperties.REVERSED,reversed);if(next!=s)server.setBlock(worldPosition,next,2);
            var layout=LargeEquipmentAssembly.layout(next);
            if(k.cellBattery()&&sealed&&visualTicks%10==0){var groups=n.getCompound("state").getList("groups",10);boolean hot=false;for(int j=0;j<groups.size();j++){var cell=groups.getCompound(j);hot|=cell.getDouble("temperature")>=k.cellChemistry().dischargeMaxC+15;}
                if(hot){var center=layout==null?worldPosition.getCenter():layout.world(worldPosition,LargeEquipmentAssembly.facing(next),new Vec3(layout.width*8,layout.height*16-2,layout.depth*8));server.sendParticles(ParticleTypes.SMOKE,center.x,center.y,center.z,2,.12,.12,.12,.01);}}
            if(layout!=null){var facing=LargeEquipmentAssembly.facing(next);for(int i=1;i<layout.cells();i++){var p=layout.cell(worldPosition,facing,i);if(!server.hasChunkAt(p))continue;var part=server.getBlockState(p);if(!LargeEquipmentAssembly.owns(part,layout,facing,i)||!part.hasProperty(BatteryVisualProperties.SEALED))continue;var v=part.setValue(BatteryVisualProperties.SEALED,sealed).setValue(BatteryVisualProperties.REVERSED,reversed);if(v!=part)server.setBlock(p,v,2);}}
        }
    }
    @Override public AABB getRenderBoundingBox(){var s=getBlockState();var l=LargeEquipmentAssembly.layout(s);return l==null?super.getRenderBoundingBox():new AABB(worldPosition).minmax(new AABB(l.cell(worldPosition,LargeEquipmentAssembly.facing(s),l.cells()-1))).inflate(1);}
}
