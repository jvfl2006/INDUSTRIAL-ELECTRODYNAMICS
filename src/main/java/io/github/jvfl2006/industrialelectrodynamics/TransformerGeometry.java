package io.github.jvfl2006.industrialelectrodynamics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
final class TransformerGeometry{
    private TransformerGeometry(){}
    static void initialize(IedDeviceBlock block){
        var p1=new IedTerminalBox(Component.literal("P1 / dot"),2,11,2,6,16,6).withColor(0xffb87343);
        var p2=new IedTerminalBox(Component.literal("P2"),2,11,10,6,16,14).withColor(0xffb87343);
        var s1=new IedTerminalBox(Component.literal("S1 / dot"),10,11,2,14,16,6).withColor(0xffddb15e);
        var s2=new IedTerminalBox(Component.literal("S2"),10,11,10,14,16,14).withColor(0xffddb15e);
        block.setTerminalCollection(IedHorizontalDeviceBlock.horizontalNorthTerminals(block,new IedTerminalBox[]{p1,p2,s1,s2},Shapes.or(Block.box(0,0,0,16,11,16),Block.box(2,11,2,6,16,6),Block.box(2,11,10,6,16,14),Block.box(10,11,2,14,16,6),Block.box(10,11,10,14,16,14))));
    }

}
