package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.level.block.Block;
/** Shared original charger terminal geometry, independent of registered view. */
final class LeadChargerGeometry {
    private LeadChargerGeometry(){}
    static void initialize(IedDeviceBlock block){
        var a=new IedTerminalBox(Component.literal("DC IN +"),2,9,0,6,13,3).withColor(0xc54e43);
        var b=new IedTerminalBox(Component.literal("DC IN -"),10,9,0,14,13,3).withColor(0x333333);
        var c=new IedTerminalBox(Component.literal("BAT OUT +"),2,2,0,6,6,3).withColor(0xc54e43);
        var d=new IedTerminalBox(Component.literal("BAT OUT -"),10,2,0,14,6,3).withColor(0x333333);
        block.setTerminalCollection(IedHorizontalDeviceBlock.horizontalNorthTerminals(block,new IedTerminalBox[]{a,b,c,d},Shapes.or(Block.box(0,0,3,16,16,16),Block.box(2,9,0,6,13,3),Block.box(10,9,0,14,13,3),Block.box(2,2,0,6,6,3),Block.box(10,2,0,14,6,3))));
    }

}
