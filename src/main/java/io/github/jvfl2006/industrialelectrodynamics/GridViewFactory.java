package io.github.jvfl2006.industrialelectrodynamics;
import java.util.Objects;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
final class GridViewFactory {
    private record Legacy(BiFunction<BlockBehaviour.Properties,GridKind,IedDeviceBlock> block,BiFunction<BlockPos,BlockState,IedDeviceBlockEntity> entity){}
    private static Legacy legacy;
    private GridViewFactory(){}
    static void installLegacy(BiFunction<BlockBehaviour.Properties,GridKind,IedDeviceBlock> b,BiFunction<BlockPos,BlockState,IedDeviceBlockEntity> e){if(legacy!=null)throw new IllegalStateException("grid factories already installed");legacy=new Legacy(Objects.requireNonNull(b),Objects.requireNonNull(e));}
    static IedDeviceBlock block(BlockBehaviour.Properties p,GridKind k){return NativePreviewPolicy.freshRegistration()?new NativeGridBlock(p,k):legacy.block().apply(p,k);}
    static IedDeviceBlockEntity entity(BlockPos p,BlockState s){return NativePreviewPolicy.freshRegistration()?new NativeGridEntity(p,s):legacy.entity().apply(p,s);}
}
