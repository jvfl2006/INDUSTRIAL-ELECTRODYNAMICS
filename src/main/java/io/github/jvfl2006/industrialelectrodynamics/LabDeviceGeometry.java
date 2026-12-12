package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.level.block.Block;
final class LabDeviceGeometry {
    private LabDeviceGeometry(){}
    static void initialize(IedDeviceBlock block) {
        if(block instanceof NativeUrbanLampBlock lamp){lamp.initialize();return;}
        var a=new IedTerminalBox(Component.literal("A / +"),10,12,6,14,16,10).withColor(0xff4444);
        var b=new IedTerminalBox(Component.literal("B / -"),2,12,6,6,16,10).withColor(0x4444ff);
        block.setTerminalCollection(IedHorizontalDeviceBlock.horizontalNorthTerminals(block,new IedTerminalBox[]{a,b},
                Shapes.or(Block.box(1,0,1,15,12,15),Block.box(10,12,6,14,16,10),Block.box(2,12,6,6,16,10))));
    }

}
