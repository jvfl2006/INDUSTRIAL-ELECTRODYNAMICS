package io.github.jvfl2006.industrialelectrodynamics;
import java.util.Objects;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
final class TransformerViewFactory{
    private record Legacy(BiFunction<BlockBehaviour.Properties,Boolean,IedDeviceBlock> block,BiFunction<BlockPos,BlockState,IedDeviceBlockEntity> entity){}
    private static Legacy legacy;
    private TransformerViewFactory(){}
    static void installLegacy(BiFunction<BlockBehaviour.Properties,Boolean,IedDeviceBlock> b,BiFunction<BlockPos,BlockState,IedDeviceBlockEntity> e){if(legacy!=null)throw new IllegalStateException("transformer factories already installed");legacy=new Legacy(Objects.requireNonNull(b),Objects.requireNonNull(e));}
    static IedDeviceBlock block(BlockBehaviour.Properties p,boolean modular){return NativePreviewPolicy.freshRegistration()?new NativeTransformerBlock(p,modular):legacy.block().apply(p,modular);}
    static IedDeviceBlockEntity entity(BlockPos p,BlockState s){return NativePreviewPolicy.freshRegistration()?new NativeTransformerEntity(p,s):legacy.entity().apply(p,s);}
}
