package io.github.jvfl2006.industrialelectrodynamics;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
final class LabDeviceViewFactory {
    private record Legacy(Function<LabKind,IedDeviceBlock> block,BiFunction<BlockPos,BlockState,IedDeviceBlockEntity> entity){}
    private static Legacy legacy;
    private LabDeviceViewFactory(){}
    static void installLegacy(Function<LabKind,IedDeviceBlock> b,BiFunction<BlockPos,BlockState,IedDeviceBlockEntity> e){if(legacy!=null)throw new IllegalStateException("lab factories already installed");legacy=new Legacy(Objects.requireNonNull(b),Objects.requireNonNull(e));}
    private static Legacy require(){if(legacy==null)throw new IllegalStateException("lab legacy factory unavailable");return legacy;}
    static BlockBehaviour.Properties properties(LabKind kind){
        if(kind.luminaire())return BlockBehaviour.Properties.of().strength(2).noOcclusion().lightLevel(NativeUrbanLampBlock::light);
        return kind.resistive()?BlockBehaviour.Properties.of().strength(3).noOcclusion().lightLevel(s->s.getValue(ResistorVisualProperties.HOT)?7:0):BlockBehaviour.Properties.of().strength(kind.constructedBattery()?4:2).noOcclusion();
    }
    static IedDeviceBlock block(LabKind kind){
        if(!NativePreviewPolicy.freshRegistration())return require().block().apply(kind);
        var p=properties(kind);if(kind.luminaire())return new NativeUrbanLampBlock(p,kind);return kind.resistive()?new NativeLabDeviceBlock.Resistor(p,kind):kind.constructedBattery()?new NativeLabDeviceBlock.BatteryCase(p,kind):new NativeLabDeviceBlock(p,kind);
    }
    static IedDeviceBlockEntity entity(BlockPos p,BlockState s){return NativePreviewPolicy.freshRegistration()?new NativeLabDeviceEntity(p,s):require().entity().apply(p,s);}
}
