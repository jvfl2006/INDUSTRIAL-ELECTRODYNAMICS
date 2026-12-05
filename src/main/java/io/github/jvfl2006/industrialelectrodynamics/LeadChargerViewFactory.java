package io.github.jvfl2006.industrialelectrodynamics;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
/** Compatibility factories are injected; native classes do not inherit legacy electrical classes. */
final class LeadChargerViewFactory {
    private record Legacy(Function<BlockBehaviour.Properties,IedDeviceBlock> block,BiFunction<BlockPos,BlockState,IedDeviceBlockEntity> entity){}
    private static Legacy legacy;
    private LeadChargerViewFactory(){}
    static void installLegacy(Function<BlockBehaviour.Properties,IedDeviceBlock> b,BiFunction<BlockPos,BlockState,IedDeviceBlockEntity> e){if(legacy!=null)throw new IllegalStateException("charger factories already installed");legacy=new Legacy(Objects.requireNonNull(b),Objects.requireNonNull(e));}
    private static Legacy require(){if(legacy==null)throw new IllegalStateException("charger legacy factory unavailable");return legacy;}
    static IedDeviceBlock block(BlockBehaviour.Properties p){return NativePreviewPolicy.freshRegistration()?new NativeLeadChargerBlock(p):require().block().apply(p);}
    static IedDeviceBlockEntity entity(BlockPos p,BlockState s){return NativePreviewPolicy.freshRegistration()?new NativeLeadChargerEntity(p,s):require().entity().apply(p,s);}
}
