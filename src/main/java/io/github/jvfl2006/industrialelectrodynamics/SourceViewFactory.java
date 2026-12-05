package io.github.jvfl2006.industrialelectrodynamics;

import java.util.Objects;
import java.util.function.Function;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Existing source ID is independent of construction backend. The native
 * implementation is selected ONLY for the explicit dedicated CI fresh preview.
 * Normal worlds continue using the legacy adapter until B/C/D are complete. */
final class SourceViewFactory {
    private record Legacy(Function<BlockBehaviour.Properties,IedDeviceBlock> block,BiFunction<BlockPos,BlockState,IedDeviceBlockEntity> entity){}
    private static Legacy legacy;
    private SourceViewFactory(){}
    static void installLegacy(Function<BlockBehaviour.Properties,IedDeviceBlock> block,BiFunction<BlockPos,BlockState,IedDeviceBlockEntity> entity){
        if(legacy!=null)throw new IllegalStateException("source legacy factories already installed");
        legacy=new Legacy(Objects.requireNonNull(block),Objects.requireNonNull(entity));
    }
    private static Legacy require(){if(legacy==null)throw new IllegalStateException("source legacy factory unavailable");return legacy;}
    static IedDeviceBlock block(BlockBehaviour.Properties p){
        return NativePreviewPolicy.freshRegistration()?new NativeProgrammableSourceBlock(p):require().block().apply(p);
    }
    static IedDeviceBlockEntity entity(BlockPos p,BlockState s){
        return NativePreviewPolicy.freshRegistration()?new NativeProgrammableSourceEntity(p,s):require().entity().apply(p,s);
    }
}
