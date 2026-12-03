package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Static baked housing plus a live emissive LCD in first person. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class DM300Renderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation BODY=new ResourceLocation(IndustrialElectrodynamics.MOD_ID,"item/dm300_body");
    private static final ResourceLocation JAW=new ResourceLocation(IndustrialElectrodynamics.MOD_ID,"item/dm300_jaw");
    private static final ResourceLocation PLUGS=new ResourceLocation(IndustrialElectrodynamics.MOD_ID,"item/dm300_plugs");
    private static final ResourceLocation KNOB=new ResourceLocation(IndustrialElectrodynamics.MOD_ID,"item/dm300_knob");
    @SubscribeEvent public static void model(ModelEvent.RegisterAdditional e){e.register(BODY);e.register(JAW);e.register(PLUGS);e.register(KNOB);}
    DM300Renderer(){super(Minecraft.getInstance().getBlockEntityRenderDispatcher(),Minecraft.getInstance().getEntityModels());}
    @Override public void renderByItem(ItemStack stack,ItemDisplayContext context,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
        var mc=Minecraft.getInstance();var baked=mc.getModelManager().getModel(BODY);
        pose.pushPose();
        pose.translate(.5,.5,.5);
        mc.getItemRenderer().render(stack,ItemDisplayContext.NONE,false,pose,buffers,light,overlay,baked);
        pose.popPose();
        var cfg=DM300Item.data(stack);var mode=DM300Item.mode(stack);
        float jawAngle=0;
        if(mc.level!=null&&cfg.contains("jawUntil")){
            double remaining=cfg.getLong("jawUntil")-mc.level.getGameTime()-mc.getFrameTime();
            if(remaining>0&&remaining<10)jawAngle=(float)(-37*Math.sin(Math.PI*remaining/10));
        }
        pose.pushPose();pose.translate(11.4/16d,10.9/16d,8/16d);
        pose.mulPose(Axis.ZP.rotationDegrees(jawAngle));pose.translate(-11.4/16d,-10.9/16d,-8/16d);
        drawModel(mc,stack,JAW,pose,buffers,light,overlay);pose.popPose();
        if(mode.probes)drawModel(mc,stack,PLUGS,pose,buffers,light,overlay);
        pose.pushPose();pose.translate(8/16d,3.4/16d,4/16d);pose.mulPose(Axis.ZP.rotationDegrees((float)Math.toDegrees(DM300Selector.angle(DM300Selector.position(mode)))));pose.translate(-8/16d,-3.4/16d,-4/16d);drawModel(mc,stack,KNOB,pose,buffers,light,overlay);pose.popPose();
        boolean first=context==ItemDisplayContext.FIRST_PERSON_RIGHT_HAND||context==ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
        String value=mode==DM300Mode.OFF?"OFF":"---";
        if(first&&mc.player!=null){
            boolean right=context==ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
            boolean main=right==(mc.player.getMainArm()==HumanoidArm.RIGHT);
            int slot=main?mc.player.getInventory().selected:40;
            value=DM300Client.display(DM300Client.reading(slot,cfg),mode,cfg);
        }
        int lcdLight=cfg.getBoolean("backlightOff")?light:LightTexture.FULL_BRIGHT;
        text(mc.font,mode.label,pose,buffers,10.4/16d,8.5/16d,3.98/16d,.0036f,.30f,lcdLight,0xff304130);
        text(mc.font,value,pose,buffers,10.4/16d,7.65/16d,3.94/16d,.010f,.30f,lcdLight,0xff243627);
    }
    private static void drawModel(Minecraft mc,ItemStack stack,ResourceLocation model,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
        pose.pushPose();pose.translate(.5,.5,.5);
        mc.getItemRenderer().render(stack,ItemDisplayContext.NONE,false,pose,buffers,light,overlay,mc.getModelManager().getModel(model));
        pose.popPose();
    }
    private static void text(Font font,String text,PoseStack pose,MultiBufferSource buffers,double x,double y,double z,float scale,float maxWidth,int light,int color){
        if(text.isEmpty())return;float width=Math.max(1,font.width(text));scale=Math.min(scale,maxWidth/width);
        pose.pushPose();pose.translate(x,y,z);pose.mulPose(Axis.YP.rotationDegrees(180));pose.scale(scale,-scale,scale);
        font.drawInBatch(text,0,0,color,false,pose.last().pose(),buffers,Font.DisplayMode.NORMAL,0,light);
        pose.popPose();
    }
}
