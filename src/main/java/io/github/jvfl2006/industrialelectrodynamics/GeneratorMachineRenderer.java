package io.github.jvfl2006.industrialelectrodynamics;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.clutch.*;
import io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.rotor.RotorBehaviour;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.client.event.ModelEvent;
/** Adapted from Power Grid clutch and commutator renderers (patryk3211, Apache-2.0). */
final class GeneratorMachineRenderer{
    private static final PartialModel SHAFT=partial("shaft_bit"),CLUTCH=partial("generator/clutch_shaft"),COMMUTATOR=partial("generator/commutator_shaft"),BRUSH=partial("generator/commutator_brush"),VERTICAL_BRUSH=partial("generator/vertical_commutator_brush");
    private static PartialModel partial(String name){return PartialModel.of(new ResourceLocation(IndustrialElectrodynamics.MOD_ID,"block/"+name));}
    static void registerModels(ModelEvent.RegisterAdditional e){for(String name:new String[]{"shaft_bit","generator/clutch_shaft","generator/commutator_shaft","generator/commutator_brush","generator/vertical_commutator_brush"})e.register(new ResourceLocation(IndustrialElectrodynamics.MOD_ID,"block/"+name));}
    static float angle(RotorBehaviour r,float partial){return (r.getAngle()+r.getAngularVelocity()*.3f*partial)*(float)Math.PI/180;}
    static final class Clutch extends KineticBlockEntityRenderer<GeneratorClutchBlockEntity>{
        Clutch(BlockEntityRendererProvider.Context c){super(c);}
        @Override protected SuperByteBuffer getRotatedModel(GeneratorClutchBlockEntity be,BlockState state){return CachedBuffers.partialFacing(SHAFT,state,state.getValue(BlockStateProperties.FACING));}
        @Override protected void renderSafe(GeneratorClutchBlockEntity be,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
            super.renderSafe(be,partial,pose,buffers,light,overlay);
            var rotor=be.getBehaviour(RotorBehaviour.TYPE);if(rotor==null)return;GeneratorClientAudio.play(rotor);
            var state=be.getBlockState();var face=state.getValue(BlockStateProperties.FACING);
            CachedBuffers.partialFacing(CLUTCH,state,face.getOpposite()).light(light).rotateCentered(angle(rotor,partial),Direction.fromAxisAndDirection(face.getAxis(),Direction.AxisDirection.POSITIVE)).renderInto(pose,buffers.getBuffer(RenderType.solid()));
        }
    }
    static final class Commutator extends SafeBlockEntityRenderer<GeneratorElectricalEntity>{
        Commutator(BlockEntityRendererProvider.Context c){}
        @Override protected void renderSafe(GeneratorElectricalEntity be,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
            var rotor=be.rotor();if(rotor==null)return;GeneratorClientAudio.play(rotor);
            var state=be.getBlockState();var axis=state.getValue(GeneratorElectricalBlock.AXIS);var face=Direction.fromAxisAndDirection(axis,Direction.AxisDirection.POSITIVE);float a=angle(rotor,partial);
            CachedBuffers.partialFacing(COMMUTATOR,state,face).light(light).rotateCentered(a,face).renderInto(pose,buffers.getBuffer(RenderType.solid()));
            float offset=(float)Math.pow(Math.sin(a*2),2)/16;
            if(axis==Direction.Axis.Y){
                for(int j=0;j<2;j++)CachedBuffers.partial(VERTICAL_BRUSH,state).light(light).center().rotateZ(j*(float)Math.PI).uncenter().translate(-offset,0,0).renderInto(pose,buffers.getBuffer(RenderType.solid()));
            }else{
                for(var dir:java.util.List.of(face,face.getOpposite()))CachedBuffers.partial(BRUSH,state).light(light).center().rotateToFace(dir).uncenter().translate(-offset,0,0).renderInto(pose,buffers.getBuffer(RenderType.solid()));
            }
        }
    }
}
