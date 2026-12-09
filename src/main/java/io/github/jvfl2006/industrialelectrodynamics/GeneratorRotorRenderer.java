package io.github.jvfl2006.industrialelectrodynamics;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.inductionrotor.InductionRotorBlockEntity;
import io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.rotor.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.*;
final class GeneratorRotorRenderer implements BlockEntityRenderer<InductionRotorBlockEntity>{
    GeneratorRotorRenderer(BlockEntityRendererProvider.Context c){}
    @Override public boolean shouldRenderOffScreen(InductionRotorBlockEntity be){return be.getBlockState().is(GeneratorRegistry.LARGE_ROTOR.get());}
    @Override public int getViewDistance(){return 96;}
    @Override public void render(InductionRotorBlockEntity be,float partial,PoseStack p,MultiBufferSource b,int light,int overlay){
        var r=be.getBehaviour(RotorBehaviour.TYPE);if(r==null)return;
        var s=be.getBlockState();p.pushPose();GeneratorMachineRenderer.rotate(p,s.getValue(AbstractRotorBlock.AXIS),GeneratorMachineRenderer.angle(r,partial));
        GeneratorMachineRenderer.bake(p,b,s,Minecraft.getInstance().getBlockRenderer().getBlockModel(s),light,overlay);p.popPose();
    }
}
