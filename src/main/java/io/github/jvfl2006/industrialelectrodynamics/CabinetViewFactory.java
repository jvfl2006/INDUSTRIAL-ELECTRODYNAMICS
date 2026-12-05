package io.github.jvfl2006.industrialelectrodynamics;
import java.util.Objects;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
final class CabinetViewFactory {
    private record Legacy<K>(BiFunction<BlockBehaviour.Properties,K,IedDeviceBlock> block,BiFunction<BlockPos,BlockState,IedDeviceBlockEntity> entity){}
    private static Legacy<PhaseKind> phase;private static Legacy<ConverterKind> converter;private static Legacy<ProtectionKind> protection;
    private CabinetViewFactory(){}
    static void installLegacy(BiFunction<BlockBehaviour.Properties,PhaseKind,IedDeviceBlock> p,BiFunction<BlockPos,BlockState,IedDeviceBlockEntity> pe,
        BiFunction<BlockBehaviour.Properties,ConverterKind,IedDeviceBlock> c,BiFunction<BlockPos,BlockState,IedDeviceBlockEntity> ce,
        BiFunction<BlockBehaviour.Properties,ProtectionKind,IedDeviceBlock> r,BiFunction<BlockPos,BlockState,IedDeviceBlockEntity> re){
        if(phase!=null)throw new IllegalStateException("cabinet factories already installed");
        phase=new Legacy<>(Objects.requireNonNull(p),Objects.requireNonNull(pe));converter=new Legacy<>(Objects.requireNonNull(c),Objects.requireNonNull(ce));protection=new Legacy<>(Objects.requireNonNull(r),Objects.requireNonNull(re));
    }
    static IedDeviceBlock block(PhaseKind k,BlockBehaviour.Properties p){return NativePreviewPolicy.freshRegistration()?new NativePhaseBlock(p,k):phase.block().apply(p,k);}
    static IedDeviceBlock block(ConverterKind k,BlockBehaviour.Properties p){return NativePreviewPolicy.freshRegistration()?new NativeConverterBlock(p,k):converter.block().apply(p,k);}
    static IedDeviceBlock block(ProtectionKind k,BlockBehaviour.Properties p){return NativePreviewPolicy.freshRegistration()?new NativeProtectionBlock(p,k):protection.block().apply(p,k);}
    static IedDeviceBlockEntity phaseEntity(BlockPos p,BlockState s){return NativePreviewPolicy.freshRegistration()?new NativeCabinetEntity(LabRegistry.PHASE_ENTITY.get(),p,s):phase.entity().apply(p,s);}
    static IedDeviceBlockEntity converterEntity(BlockPos p,BlockState s){return NativePreviewPolicy.freshRegistration()?new NativeCabinetEntity(LabRegistry.CONVERTER_ENTITY.get(),p,s):converter.entity().apply(p,s);}
    static IedDeviceBlockEntity protectionEntity(BlockPos p,BlockState s){return NativePreviewPolicy.freshRegistration()?new NativeCabinetEntity(LabRegistry.PROTECTION_ENTITY.get(),p,s):protection.entity().apply(p,s);}
}
