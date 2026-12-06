package io.github.jvfl2006.industrialelectrodynamics;
import java.util.*;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.winding.IWindingConnectable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
public final class GeneratorHousingEntity extends IedDeviceBlockEntity {
    private UUID token;
    public GeneratorHousingEntity(BlockPos p,BlockState s){super(GeneratorRegistry.HOUSING_ENTITY.get(),p,s);}
    @Override public void addBehaviours(List<BlockEntityBehaviour> b){}
    @Override String nativeDeviceType(){return EmbeddedGeneratorDevices.HOUSING;}
    @Override UUID nativeDeviceToken(){if(token==null)token=UUID.randomUUID();return token;}
    @Override void writeNativeInitialState(CompoundTag t){
        var s=getBlockState();var b=(IWindingConnectable)s.getBlock();
        var dirs=Arrays.stream(Direction.values()).filter(d->b.canConnect(s,d)).toList();
        if(dirs.size()!=2)throw new IllegalArgumentException("invalid generator housing");
        var n=new CompoundTag();n.putString("side0",dirs.get(0).getName());n.putString("side1",dirs.get(1).getName());t.put("IEDGenerator",n);
    }
    @Override protected void read(CompoundTag t,boolean client){super.read(t,client);if(!client&&t.hasUUID("IEDGridToken"))token=t.getUUID("IEDGridToken");}
    @Override protected void write(CompoundTag t,boolean client){super.write(t,client);if(!client)t.putUUID("IEDGridToken",nativeDeviceToken());if(!writeNativeProjection(t,"IEDGenerator"))writeNativeInitialState(t);}
}
