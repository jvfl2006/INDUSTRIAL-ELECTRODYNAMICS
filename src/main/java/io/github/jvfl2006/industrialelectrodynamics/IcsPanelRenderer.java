package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock;
import io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelEntity;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Lightweight front-face typography over the separately baked 3D chassis.
 * No gameplay simulation, block-entity mutation, dynamic textures or buffer
 * allocation beyond Minecraft's existing text rendering pipeline.
 */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,value=Dist.CLIENT,
        bus=Mod.EventBusSubscriber.Bus.MOD)
public final class IcsPanelRenderer implements BlockEntityRenderer<IcsPanelEntity> {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(LabRegistry.ICS_PANEL_ENTITY.get(),ctx->new IcsPanelRenderer());
    }

    private static String fit(Font font,String text,int max) {
        return font.plainSubstrByWidth(text,max);
    }
    private static String reading(IcsPanelEntity.DisplayState state) {
        return state.valid()&&Double.isFinite(state.value())
                ?String.format(Locale.ROOT,"%.5g %s",state.value(),state.unit()):"---";
    }
    private static void centered(PoseStack stack,MultiBufferSource buffers,Font font,
                                 String text,int y,int color,int light) {
        String cut=fit(font,text,135);
        font.drawInBatch(cut,-font.width(cut)/2.0f,y,color,false,stack.last().pose(),
                buffers,Font.DisplayMode.NORMAL,0,light);
    }

    @Override public void render(IcsPanelEntity entity,float partialTick,PoseStack stack,
                                 MultiBufferSource buffers,int packedLight,int overlay) {
        if(entity.getLevel()==null || Minecraft.getInstance().player==null) return;
        var player=Minecraft.getInstance().player;
        if(player.distanceToSqr(entity.getBlockPos().getX()+0.5,
                                entity.getBlockPos().getY()+0.5,
                                entity.getBlockPos().getZ()+0.5)>32*32) return;
        if(!(entity.getBlockState().getBlock() instanceof IcsPanelBlock block))return;
        var state=entity.displayState();
        String quality=state.quality();
        if(state.sampleTick()>=0 && entity.getLevel().getGameTime()-state.sampleTick()
                >io.github.jvfl2006.industrialelectrodynamics.ics.IcsSignalBus.STALE_AFTER_TICKS)
            quality="STALE";
        if(!state.linked())quality="OFFLINE";
        boolean alert=state.highAlarm()||state.lowAlarm();
        int color=alert?0xffffa3a0:"GOOD".equals(quality)?0xffb8f6d8
                :"STALE".equals(quality)?0xfff0d197:0xffb0bcc6;
        var font=Minecraft.getInstance().font;
        Direction facing=entity.getBlockState().getValue(IcsPanelBlock.FACING);
        stack.pushPose();
        stack.translate(0.5,0.5,0.5);
        // Text faces the same direction as the baked blockstate rotation.
        stack.mulPose(Axis.YP.rotationDegrees(facing.toYRot()));
        stack.translate(0,0,0.508);
        stack.scale(-0.0072f,-0.0072f,0.0072f);
        int light=block.form()==IcsPanelBlock.Form.MONITOR?0x00f000f0:packedLight;
        centered(stack,buffers,font,block.form()==IcsPanelBlock.Form.MONITOR?"IED  ICS":"IED  GAUGE",
                 -44,0xffd5e5ee,light);
        centered(stack,buffers,font,state.linked()?state.metric().toUpperCase(Locale.ROOT):"NOT LINKED",
                 -22,0xffa7cfdf,light);
        centered(stack,buffers,font,reading(state),-5,color,light);
        centered(stack,buffers,font,alert?"! ALARM !":quality,15,color,light);
        stack.popPose();
    }
}
