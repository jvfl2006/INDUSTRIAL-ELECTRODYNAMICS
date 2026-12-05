package io.github.jvfl2006.industrialelectrodynamics;

import java.util.List;
import java.util.UUID;
import java.util.Locale;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.jvfl2006.industrialelectrodynamics.physics.PersistentSourceModel;
import io.github.jvfl2006.industrialelectrodynamics.physics.SourceSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** Actual registered native view; the only live electrical model belongs to
 * EmbeddedPermanentGrid. Seed is used for placement and decoding, not solving. */
final class NativeProgrammableSourceEntity extends IedDeviceBlockEntity implements IedSourceControl {
    private UUID token;
    private PersistentSourceModel.Snapshot seed=new PersistentSourceModel().snapshot();
    private boolean earthReference=true;
    private double earthQuality;
    NativeProgrammableSourceEntity(BlockPos pos,BlockState state){super(LabRegistry.SOURCE_ENTITY.get(),pos,state);}
    @Override public void addBehaviours(List<BlockEntityBehaviour> behaviours){}
    @Override String nativeDeviceType(){return "source";}
    @Override UUID nativeDeviceToken(){if(token==null)token=UUID.randomUUID();return token;}
    @Override void writeNativeInitialState(CompoundTag t){t.put("IEDSource",SourceStateCodec.write(seed,earthReference,earthQuality));}
    @Override protected void read(CompoundTag t,boolean client){
        super.read(t,client);
        if(!client&&t.hasUUID("IEDGridToken"))token=t.getUUID("IEDGridToken");
        if(t.contains("IEDSource",10)){
            var n=t.getCompound("IEDSource");earthReference=!n.contains("EarthReference")||n.getBoolean("EarthReference");earthQuality=SourceEarthReference.quality(n);
            try{seed=SourceStateCodec.read(n);}
            catch(IllegalArgumentException ex){seed=new PersistentSourceModel.Snapshot(SourceSettings.DEFAULT,true,0,0,0);}
        }
    }
    @Override protected void write(CompoundTag t,boolean client){
        super.write(t,client);if(!client)t.putUUID("IEDGridToken",nativeDeviceToken());
        if(!writeNativeProjection(t,"IEDSource"))writeNativeInitialState(t);
    }
    private ServerLevel server(){
        if(!(level instanceof ServerLevel server)||!NativeAuthorityRuntime.durableOwns(server))throw new IllegalStateException("native source authority unavailable");
        return server;
    }
    @Override public void configure(SourceSettings settings){
        if(!NativeAuthorityRuntime.configureSource(server(),this,settings))throw new IllegalStateException("native source authority unavailable");
    }
    @Override public void setEnabled(boolean enabled){configure(NativeAuthorityRuntime.sourceSettings(server(),this).withEnabled(enabled));}
    @Override public void earthReference(boolean grounded){if(!NativeAuthorityRuntime.sourceEarth(server(),this,grounded))throw new IllegalStateException("native authority unavailable");}
    @Override public Component report(){
        var p=NativeAuthorityRuntime.livePanel(server(),this);
        return Component.literal(String.format(Locale.ROOT,"IED [%s] %.3f V %s | %.2f Hz | R %.4f ohm | trip %.2f A peak | %.3f J delivered",
            p.getString("state"),p.getDouble("volts"),p.getBoolean("ac")?"RMS":"DC",p.getDouble("hz"),p.getDouble("resistance"),p.getDouble("trip"),p.getDouble("deliveredJ")));
    }
}
