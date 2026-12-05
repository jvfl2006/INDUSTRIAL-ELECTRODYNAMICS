package io.github.jvfl2006.industrialelectrodynamics;
import java.util.Objects;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
final class TransformerConductorViewFactory{
 private static BiFunction<BlockBehaviour.Properties,Boolean,IedDeviceBlock> legacyBlock;
 private static BiFunction<BlockPos,BlockState,IedDeviceBlockEntity> legacyEntity;
 private TransformerConductorViewFactory(){}
 static void installLegacy(BiFunction<BlockBehaviour.Properties,Boolean,IedDeviceBlock> b,BiFunction<BlockPos,BlockState,IedDeviceBlockEntity> e){if(legacyBlock!=null)throw new IllegalStateException("duplicate conductor factories");legacyBlock=Objects.requireNonNull(b);legacyEntity=Objects.requireNonNull(e);}
 static IedDeviceBlock block(BlockBehaviour.Properties p,boolean b){return NativePreviewPolicy.freshRegistration()?new NativeTransformerConductorBlock(p,b):legacyBlock.apply(p,b);}
 static IedDeviceBlockEntity entity(BlockPos p,BlockState s){return NativePreviewPolicy.freshRegistration()?new NativeTransformerConductorEntity(p,s):legacyEntity.apply(p,s);}
}
