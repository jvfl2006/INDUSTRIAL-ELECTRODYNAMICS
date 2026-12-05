package io.github.jvfl2006.industrialelectrodynamics;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
final class TeslaViewFactory {
 private static Function<BlockBehaviour.Properties,IedDeviceBlock> legacyBlock;
 private static BiFunction<BlockPos,BlockState,IedDeviceBlockEntity> legacyEntity;
 private TeslaViewFactory(){}
 static void installLegacy(Function<BlockBehaviour.Properties,IedDeviceBlock> b,BiFunction<BlockPos,BlockState,IedDeviceBlockEntity> e){if(legacyBlock!=null)throw new IllegalStateException("duplicate Tesla legacy factory");legacyBlock=Objects.requireNonNull(b);legacyEntity=Objects.requireNonNull(e);}
 static IedDeviceBlock block(BlockBehaviour.Properties p){return NativePreviewPolicy.freshRegistration()?new NativeTeslaBlock(p):legacyBlock.apply(p);}
 static IedDeviceBlockEntity entity(BlockPos p,BlockState s){return NativePreviewPolicy.freshRegistration()?new NativeTeslaEntity(p,s):legacyEntity.apply(p,s);}
}
