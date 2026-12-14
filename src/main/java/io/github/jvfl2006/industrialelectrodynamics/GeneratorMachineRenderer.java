package io.github.jvfl2006.industrialelectrodynamics;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.clutch.GeneratorClutchBlockEntity;
import io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.rotor.RotorBehaviour;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.client.event.ModelEvent;
/** Native baked-model animation with no Flywheel or Catnip renderer. */
final class GeneratorMachineRenderer {
    private static ResourceLocation model(String path){return new ResourceLocation(IndustrialElectrodynamics.MOD_ID,"block/"+path);}
    static void registerModels(ModelEvent.RegisterAdditional e){
        for(String name:new String[]{"shaft_bit","generator/clutch_shaft","generator/commutator_shaft","generator/commutator_brush","generator/vertical_commutator_brush","generator/ac_ring_rotor","generator_ac_pickup_star_industrial"})e.register(model(name));
    }
    static float angle(RotorBehaviour r,float partial){float a=(r.getAngle()+r.getAngularVelocity()*.3f*Math.max(0,Math.min(1,partial)))%360;return Float.isFinite(a)?a:0;}
    static void rotate(PoseStack p,Direction.Axis axis,float degrees){
        p.translate(.5,.5,.5);p.mulPose(switch(axis){case X->Axis.XP.rotationDegrees(degrees);case Y->Axis.YP.rotationDegrees(degrees);case Z->Axis.ZP.rotationDegrees(degrees);});p.translate(-.5,-.5,-.5);
    }
    private static void orientSouth(PoseStack p,Direction face){
        switch(face){case SOUTH->{} case NORTH->rotate(p,Direction.Axis.Y,180);case EAST->rotate(p,Direction.Axis.Y,90);case WEST->rotate(p,Direction.Axis.Y,-90);case UP->rotate(p,Direction.Axis.X,-90);case DOWN->rotate(p,Direction.Axis.X,90);}
    }
    static void bake(PoseStack p,MultiBufferSource b,BlockState s,BakedModel model,int light,int overlay){
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(p.last(),b.getBuffer(RenderType.cutoutMipped()),s,model,1,1,1,light,overlay);
    }
    private static void part(PoseStack p,MultiBufferSource b,BlockState s,String name,int light,int overlay){
        bake(p,b,s,Minecraft.getInstance().getModelManager().getModel(model(name)),light,overlay);
    }
    static final class Clutch implements BlockEntityRenderer<GeneratorClutchBlockEntity>{
        Clutch(BlockEntityRendererProvider.Context c){}
        @Override public void render(GeneratorClutchBlockEntity be,float partial,PoseStack p,MultiBufferSource b,int light,int overlay){
            var rotor=be.getBehaviour(RotorBehaviour.TYPE);if(rotor==null)return;
            var s=be.getBlockState();var face=s.getValue(BlockStateProperties.FACING);
            p.pushPose();rotate(p,face.getAxis(),be.sourceVisualAngle(partial));orientSouth(p,face);part(p,b,s,"shaft_bit",light,overlay);p.popPose();
            p.pushPose();rotate(p,face.getAxis(),angle(rotor,partial));orientSouth(p,face.getOpposite());if(s.getBlock() instanceof io.github.jvfl2006.industrialelectrodynamics.kinetics.generator.clutch.GeneratorClutchBlock clutch&&clutch.rating()==io.github.jvfl2006.industrialelectrodynamics.physics.IndustrialClutch.HEAVY){p.translate(.5,.5,0);p.scale(3,3,1);p.translate(-.5,-.5,0);}part(p,b,s,"generator/clutch_shaft",light,overlay);p.popPose();
        }
    }
    static final class Commutator implements BlockEntityRenderer<GeneratorElectricalEntity>{
        Commutator(BlockEntityRendererProvider.Context c){}
        @Override public void render(GeneratorElectricalEntity be,float partial,PoseStack p,MultiBufferSource b,int light,int overlay){
            var s=be.getBlockState();var axis=s.getValue(GeneratorElectricalBlock.AXIS);
            // Full 5 x 4 x 3 baked cabinet: one BlockEntityRenderer,
            // ONE physical block, no fake multiblock cells, no per-frame mesh construction.
            if(s.getBlock() instanceof GeneratorElectricalBlock.AcPickup pickup&&pickup.industrial){
                p.pushPose();
                p.translate(.5,0,.5);
                if(axis==Direction.Axis.X)p.mulPose(Axis.YP.rotationDegrees(90));
                p.scale(5,4,3);
                p.translate(-.5,0,-.5);
                part(p,b,s,"generator_ac_pickup_star_industrial",light,overlay);
                p.popPose();
            }
            var r=be.rotor();if(r==null)return;
            float a=angle(r,partial);var face=Direction.fromAxisAndDirection(axis,Direction.AxisDirection.POSITIVE);
            if(s.getBlock() instanceof GeneratorElectricalBlock.AcPickup){
                p.pushPose();rotate(p,axis,a);orientSouth(p,face);part(p,b,s,"generator/ac_ring_rotor",light,overlay);p.popPose();return;
            }
            p.pushPose();rotate(p,axis,a);orientSouth(p,face);part(p,b,s,"generator/commutator_shaft",light,overlay);p.popPose();
            for(int j=0;j<2;j++){
                p.pushPose();
                if(axis==Direction.Axis.Y)rotate(p,Direction.Axis.Z,j*180);
                else orientSouth(p,j==0?face:face.getOpposite());
                p.translate(-Math.pow(Math.sin(Math.toRadians(a*2)),2)/16,0,0);
                part(p,b,s,axis==Direction.Axis.Y?"generator/vertical_commutator_brush":"generator/commutator_brush",light,overlay);p.popPose();
            }
        }
    }
}
