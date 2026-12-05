package io.github.jvfl2006.industrialelectrodynamics;
import java.util.List;
import java.util.UUID;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
final class NativeTransformerEntity extends IedDeviceBlockEntity{
    private UUID token;private CompoundTag seed;
    NativeTransformerEntity(BlockPos p,BlockState s){super(LabRegistry.TRANSFORMER_ENTITY.get(),p,s);}
    boolean modular(){return ((NativeTransformerBlock)getBlockState().getBlock()).modular;}
    @Override public void addBehaviours(List<BlockEntityBehaviour> behaviours){}
    @Override String nativeDeviceType(){return modular()?"transformer:modular":"transformer:compact";}
    @Override UUID nativeDeviceToken(){if(token==null)token=UUID.randomUUID();return token;}
    @Override void writeNativeInitialState(CompoundTag t){
        var n=seed==null?new CompoundTag():seed.copy();
        if(seed==null){n.putInt("p",modular()?100:200);n.putInt("s",100);n.putBoolean("formed",!modular());n.put("dynamics",new CompoundTag());}
        t.put("IEDTransformer",n);
    }
    @Override PersistentGridFootprint nativeDynamicFootprint(){if(!modular()||seed==null||!seed.getBoolean("formed")||!seed.contains("IEDFootprint",9))return null;return PersistentGridFootprint.read(seed);}
    @Override protected void read(CompoundTag t,boolean client){super.read(t,client);if(!client&&t.hasUUID("IEDGridToken"))token=t.getUUID("IEDGridToken");if(t.contains("IEDTransformer",10))seed=t.getCompound("IEDTransformer").copy();}
    @Override protected void write(CompoundTag t,boolean client){super.write(t,client);if(!client)t.putUUID("IEDGridToken",nativeDeviceToken());if(!writeNativeProjection(t,"IEDTransformer"))writeNativeInitialState(t);}
}
