package io.github.jvfl2006.industrialelectrodynamics;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.inductionrotor.InductionRotorBlockEntity;
import io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.rotor.RotorBehaviour;
import io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.rotor.AbstractRotorBlock;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
/** Adapted from Power Grid RotorRenderer; no dependency on a Power Grid visual. */
final class GeneratorRotorRenderer extends SafeBlockEntityRenderer<InductionRotorBlockEntity>{
    GeneratorRotorRenderer(BlockEntityRendererProvider.Context c){}
    @Override protected void renderSafe(InductionRotorBlockEntity be,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
        var r=be.getBehaviour(RotorBehaviour.TYPE);if(r==null)return;GeneratorClientAudio.play(r);
        var state=be.getBlockState();var axis=state.getValue(AbstractRotorBlock.AXIS);
        float radians=(r.getAngle()+r.getAngularVelocity()*.3f*partial)*(float)Math.PI/180f;
        CachedBuffers.block(state).light(light).rotateCentered(radians,Direction.fromAxisAndDirection(axis,Direction.AxisDirection.POSITIVE)).renderInto(pose,buffers.getBuffer(RenderType.cutoutMipped()));
    }
}
