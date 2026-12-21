package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelBlock;
import io.github.jvfl2006.industrialelectrodynamics.ics.IcsPanelEntity;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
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

    private static void chart(PoseStack stack,MultiBufferSource buffers,
                              java.util.List<IcsPanelEntity.TracePoint> trace){
        if(trace.size()<2)return;
        double lo=Double.POSITIVE_INFINITY,hi=Double.NEGATIVE_INFINITY;
        for(var p:trace)if(p.valid()){lo=Math.min(lo,p.value());hi=Math.max(hi,p.value());}
        if(!Double.isFinite(lo)||!Double.isFinite(hi))return;
        // World-space line segments are generated from actual server history.
        // Invalid samples create gaps instead of invented connecting points.
        VertexConsumer lines=buffers.getBuffer(RenderType.lines());
        double span=hi-lo;
        int last=-1;
        for(int i=0;i<trace.size();i++){
            var p=trace.get(i);
            if(!p.valid()){last=-1;continue;}
            if(last>=0){
                var previous=trace.get(last);
                float x0=-57+114f*last/(trace.size()-1);
                float x1=-57+114f*i/(trace.size()-1);
                float y0=span==0?9f:(float)(28-38*(previous.value()-lo)/span);
                float y1=span==0?9f:(float)(28-38*(p.value()-lo)/span);
                lines.vertex(stack.last().pose(),x0,y0,0.09f).color(125,216,196,255)
                        .normal(stack.last().normal(),0,0,1).endVertex();
                lines.vertex(stack.last().pose(),x1,y1,0.09f).color(125,216,196,255)
                        .normal(stack.last().normal(),0,0,1).endVertex();
            }
            last=i;
        }
    }

    private static void multi(PoseStack stack,MultiBufferSource buffers,Font font,java.util.List<IcsPanelEntity.RorReading> rows,IcsPanelBlock.Form form,int light){
        if(form==IcsPanelBlock.Form.GRAPH){
            for(int i=0;i<Math.min(2,rows.size());i++){
                var r=rows.get(i);int y=-43+i*46;String name=r.channel().isEmpty()?"---":r.channel();
                centered(stack,buffers,font,(i+1)+": "+name+" "+(r.valid()?String.format(Locale.ROOT,"%.4g %s",r.value(),r.unit()):r.quality()),y,r.valid()?0xffb8f6d8:0xffa5a9ad,light);
                stack.pushPose();stack.translate(0,y+21,0);stack.scale(0.92f,0.55f,1);chart(stack,buffers,r.trace());stack.popPose();
            }return;
        }
        centered(stack,buffers,font,"IED | "+form.name(),-46,0xffc5d9df,light);
        for(int i=0;i<Math.min(6,rows.size());i++){
            var r=rows.get(i);String title=r.channel().isEmpty()?"---":r.channel();
            String value=r.valid()?String.format(Locale.ROOT,"%.4g %s",r.value(),r.unit()):r.quality();
            if(form==IcsPanelBlock.Form.INDICATOR&&r.valid())value=r.active()?"ON":"GOOD";
            int tint=r.active()?0xffffbd70:r.valid()?0xffb8f6d8:0xffa5a9ad;
            centered(stack,buffers,font,(i+1)+": "+title+" "+value,-30+i*13,tint,light);
        }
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
        if(!entity.rorVisual().isEmpty()){
            multi(stack,buffers,font,entity.rorVisual(),block.form(),light);stack.popPose();return;
        }
        switch(block.form()){
            case MONITOR -> {
                centered(stack,buffers,font,"IED | INDUSTRIAL CONTROL",-44,0xffd5e5ee,light);
                centered(stack,buffers,font,state.linked()?state.metric().toUpperCase(Locale.ROOT):"NOT LINKED",
                        -22,0xffa7cfdf,light);
                centered(stack,buffers,font,reading(state),-5,color,light);
                centered(stack,buffers,font,alert?"! ALARM !":quality,15,color,light);
            }
            case GAUGE -> {
                centered(stack,buffers,font,"IED | INSTRUMENT",-43,0xffd5e5ee,light);
                centered(stack,buffers,font,state.linked()?state.metric().toUpperCase(Locale.ROOT):"NOT LINKED",
                        -22,0xffa7cfdf,light);
                centered(stack,buffers,font,reading(state),0,color,light);
                centered(stack,buffers,font,quality,25,color,light);
            }
            case INDICATOR -> {
                centered(stack,buffers,font,alert?"ALARM":"STATUS",-43,alert?0xffffaba3:0xffbad6dd,light);
                centered(stack,buffers,font,alert?"! ACTIVE !":quality,-5,color,light);
                centered(stack,buffers,font,state.metric().toUpperCase(Locale.ROOT),25,0xffa7cfdf,light);
            }
            case NUMITRON -> {
                centered(stack,buffers,font,"IED | NUMERICAL",-41,0xffd5e5ee,light);
                stack.pushPose();
                stack.scale(1.22f,1.22f,1);
                centered(stack,buffers,font,reading(state),-7,color,light);
                stack.popPose();
                centered(stack,buffers,font,state.metric()+"  "+quality,24,0xffa7cfdf,light);
            }
            case GRAPH -> {
                centered(stack,buffers,font,state.metric().toUpperCase(Locale.ROOT),-43,0xffd5e5ee,light);
                chart(stack,buffers,state.trace());
                centered(stack,buffers,font,reading(state),35,color,light);
            }
            case BUTTON -> {
                centered(stack,buffers,font,"IED | REMOTE STOP",-43,0xffd5e5ee,light);
                centered(stack,buffers,font,"CONFIRM ON PANEL",-22,0xffffc6a2,light);
                centered(stack,buffers,font,state.linked()?"READY / "+quality:"UNLINKED",
                        25,color,light);
            }
            case RADIO -> {
                centered(stack,buffers,font,"IED | RTTY RECEIVER",-43,0xffd5e5ee,light);
                centered(stack,buffers,font,"PASSIVE RADIO / HBM",-23,0xffa7cfdf,light);
                centered(stack,buffers,font,reading(state),-1,color,light);
                centered(stack,buffers,font,alert?"! ALARM !":quality,24,color,light);
            }
            case MATRIX -> {
                centered(stack,buffers,font,"IED | SIX-CHANNEL MATRIX",-46,0xffd5e5ee,light);
                var rows=entity.matrixVisual();
                for(int i=0;i<6;i++){
                    IcsPanelEntity.MatrixReading r=i<rows.size()?rows.get(i):null;
                    String label=r==null||r.metric().isBlank()?"UNASSIGNED":r.metric();
                    String reading=r!=null&&r.valid()&&"GOOD".equals(r.quality())
                            ?String.format(Locale.ROOT,"%.4g %s",r.value(),r.unit()):"---";
                    int tint=r!=null&&"GOOD".equals(r.quality())?0xffb0efd2:0xffc0bec2;
                    centered(stack,buffers,font,(i+1)+": "+label+" "+reading,-32+i*13,tint,light);
                }
            }
        }
        stack.popPose();
    }
}
