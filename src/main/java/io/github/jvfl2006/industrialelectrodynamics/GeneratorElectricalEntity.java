package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import io.github.jvfl2006.industrialelectrodynamics.base.IedEntityBehaviour;
import io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.rotor.RotorBehaviour;
import io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.winding.GeneratorFieldProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** Loaded view of the durable circuit. Mechanical behavior is attached only to commutators. */
final class GeneratorElectricalEntity extends IedDeviceBlockEntity implements GeneratorFieldProvider {
    private UUID token;
    private CompoundTag seed=new CompoundTag();
    private RotorBehaviour rotor;
    GeneratorElectricalEntity(BlockPos p,BlockState s){super(GeneratorRegistry.ELECTRIC_ENTITY.get(),p,s);}
    @Override public void addBehaviours(List<IedEntityBehaviour> b){
        if(getBlockState().getBlock() instanceof GeneratorElectricalBlock device&&EmbeddedGeneratorDevices.output(device.type)){rotor=new RotorBehaviour(this,.1f,0);b.add(rotor);}
    }
    @Override String nativeDeviceType(){return ((GeneratorElectricalBlock)getBlockState().getBlock()).type;}
    @Override UUID nativeDeviceToken(){if(token==null)token=UUID.randomUUID();return token;}
    @Override void writeNativeInitialState(CompoundTag t){var n=seed.copy();if(seed.isEmpty()&&EmbeddedGeneratorDevices.WINDING.equals(nativeDeviceType()))n.putInt("windingModel",1);if(getBlockState().getBlock() instanceof GeneratorElectricalBlock.Winding&&getBlockState().getValue(GeneratorElectricalBlock.Winding.SERIES)){n.putString("seriesAxis",getBlockState().getValue(GeneratorElectricalBlock.Winding.SERIES_AXIS).getName());n.putString("magneticAxis",magneticAxis().getName());}if(getBlockState().getBlock() instanceof GeneratorElectricalBlock.Connector){n.putLong("target",worldPosition.relative(getBlockState().getValue(GeneratorElectricalBlock.Connector.TARGET)).asLong());n.putInt("port",getBlockState().getValue(GeneratorElectricalBlock.Connector.PORT));}
        t.put("IEDGenerator",n);}
    @Override protected void read(CompoundTag t,boolean client){super.read(t,client);if(!client&&t.hasUUID("IEDGridToken"))token=t.getUUID("IEDGridToken");if(t.contains("IEDGenerator",10))seed=t.getCompound("IEDGenerator").copy();}
    @Override protected void write(CompoundTag t,boolean client){super.write(t,client);if(!client)t.putUUID("IEDGridToken",nativeDeviceToken());if(!writeNativeProjection(t,"IEDGenerator"))writeNativeInitialState(t);}
    @Override public void remove(){if(rotor!=null&&level!=null)rotor.remove();super.remove();}
    @Override public void tick(){
        super.tick();
        // A single invisible, non-placeable collision entity supplies the physical
        // envelope outside the lone BlockState's vanilla 1-voxel collision scan.
        if(level instanceof ServerLevel server
           &&getBlockState().getBlock() instanceof GeneratorElectricalBlock.AcPickup pickup
           &&pickup.industrial
           &&Math.floorMod(server.getGameTime()+worldPosition.asLong(),20)==0)
            IndustrialCollectorCollisionEntity.ensure(server,worldPosition);
        if(level instanceof ServerLevel server&&getBlockState().getBlock() instanceof GeneratorElectricalBlock.Winding winding
                && Math.floorMod(server.getGameTime()+worldPosition.asLong(),20)==0){
            var state=getBlockState();var updated=winding.visualState(state,server,worldPosition);
            if(updated!=state)server.setBlock(worldPosition,updated,net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
    }
    @Override public net.minecraft.world.phys.AABB getRenderBoundingBox() {
        if(getBlockState().getBlock() instanceof GeneratorElectricalBlock.AcPickup pickup && pickup.industrial)
            return IndustrialCollectorGeometry.bounds(getBlockState().getValue(GeneratorElectricalBlock.AXIS)).move(worldPosition);
        return super.getRenderBoundingBox();
    }
    RotorBehaviour rotor(){return rotor;}
    @Override public Direction.Axis magneticAxis(){return getBlockState().getValue(GeneratorElectricalBlock.AXIS);}
    @Override public double solvedField(){
        if(!EmbeddedGeneratorDevices.WINDING.equals(nativeDeviceType())||!(level instanceof ServerLevel server))return 0;
        var owner=NativeAuthorityRuntime.durable(server);
        if(owner==null||!owner.healthy()||!owner.grid().deviceAt(worldPosition.asLong()).equals(Optional.of(nativeDeviceToken())))return 0;
        return owner.grid().generatorField(nativeDeviceToken());
    }
    private EmbeddedPermanentGrid graph(ServerLevel server){
        var owner=NativeAuthorityRuntime.durable(server);
        if(owner==null||!owner.healthy()||!owner.grid().deviceAt(worldPosition.asLong()).equals(Optional.of(nativeDeviceToken())))return null;
        return owner.grid();
    }
    void adjustRheostat(ServerLevel server){var g=graph(server);if(g!=null){double a=g.livePanel(nativeDeviceToken()).getDouble("arm");g.generatorArm(nativeDeviceToken(),a>=.999?0:Math.min(1,a+.1));}}
    void adjustTrim(ServerLevel server){var g=graph(server);if(g!=null){double t=g.livePanel(nativeDeviceToken()).getDouble("trim");g.generatorTrim(nativeDeviceToken(),t>=1.49?.5:t+.1);}}
    String report(ServerLevel server){
        var g=graph(server);if(g==null)return "IED generator circuit unavailable";
        var t=g.livePanel(nativeDeviceToken());
        return switch(nativeDeviceType()){
            case EmbeddedGeneratorDevices.COMMUTATOR -> String.format(Locale.ROOT,"%.1f RPM | %.2f V EMF | %.2f A | %.2f torque",t.getDouble("rpm"),t.getDouble("emf"),t.getDouble("current"),t.getDouble("reactionTorque"));
            case EmbeddedGeneratorDevices.WINDING -> String.format(Locale.ROOT,"Excitation %.3f A | field %.3f | group %d sections",t.getDouble("current"),t.getDouble("field"),g.generatorGroupSize(nativeDeviceToken()));
            case EmbeddedGeneratorDevices.RHEOSTAT -> String.format(Locale.ROOT,"Rheostat %.0f%% | %.2f / %.2f ohm",100*t.getDouble("arm"),t.getDouble("firstOhms"),t.getDouble("secondOhms"));
            case EmbeddedGeneratorDevices.CONNECTOR -> "Generator connector "+
                    (getBlockState().getValue(GeneratorElectricalBlock.Connector.PORT)==0?"A":"B")
                    +" | "+g.generatorConnectorGroupSize(nativeDeviceToken())+" winding sections";
            default -> String.format(Locale.ROOT,"Carbon pile | trim %.2f | %s",t.getDouble("trim"),t.getBoolean("closed")?String.format(Locale.ROOT,"%.2f ohm",t.getDouble("resistance")):"open");
        };
    }
}
