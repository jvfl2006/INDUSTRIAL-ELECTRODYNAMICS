package io.github.jvfl2006.industrialelectrodynamics;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.jvfl2006.industrialelectrodynamics.physics.MotionProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Runtime, interpolated moving parts over stationary baked industrial housings. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class MechanicalRenderers{
 private MechanicalRenderers(){}
 @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event){
   event.registerBlockEntityRenderer(LabRegistry.GRID_ENTITY.get(),ctx->new GridRenderer());
   event.registerBlockEntityRenderer(LabRegistry.DEVICE_ENTITY.get(),ctx->new ResistorRenderer());
   event.registerBlockEntityRenderer(LabRegistry.PHASE_ENTITY.get(),ctx->new PhaseRenderer());
   event.registerBlockEntityRenderer(LabRegistry.CONVERTER_ENTITY.get(),ctx->new ConverterRenderer());
   event.registerBlockEntityRenderer(LabRegistry.PROTECTION_ENTITY.get(),ctx->new ProtectionRenderer());
   event.registerBlockEntityRenderer(LabRegistry.HVDC_ENTITY.get(),ctx->new HvdcRenderer());
 }
 private static void face(PoseStack.Pose p,VertexConsumer v,TextureAtlasSprite t,int light,int overlay,float nx,float ny,float nz,float[][] xyz){
   float[] u={t.getU0(),t.getU1(),t.getU1(),t.getU0()},vv={t.getV1(),t.getV1(),t.getV0(),t.getV0()};
   for(int i=0;i<4;i++){float[] a=xyz[i];v.vertex(p.pose(),a[0],a[1],a[2]).color(255,255,255,255).uv(u[i],vv[i]).overlayCoords(overlay).uv2(light).normal(p.normal(),nx,ny,nz).endVertex();}
 }
 static void cube(PoseStack ps,MultiBufferSource buffers,int light,int overlay,String mat,double X,double Y,double Z,double XX,double YY,double ZZ){
   var t=Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(new ResourceLocation(IndustrialElectrodynamics.MOD_ID,mat.startsWith("substation/")?"block/"+mat:"block/atelier/"+mat));
   var v=buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));var p=ps.last();
   float x=(float)(X/16),y=(float)(Y/16),z=(float)(Z/16),a=(float)(XX/16),b=(float)(YY/16),c=(float)(ZZ/16);
   face(p,v,t,light,overlay,0,0,-1,new float[][]{{a,y,z},{x,y,z},{x,b,z},{a,b,z}});
   face(p,v,t,light,overlay,0,0,1,new float[][]{{x,y,c},{a,y,c},{a,b,c},{x,b,c}});
   face(p,v,t,light,overlay,-1,0,0,new float[][]{{x,y,z},{x,y,c},{x,b,c},{x,b,z}});
   face(p,v,t,light,overlay,1,0,0,new float[][]{{a,y,c},{a,y,z},{a,b,z},{a,b,c}});
   face(p,v,t,light,overlay,0,-1,0,new float[][]{{x,y,z},{a,y,z},{a,y,c},{x,y,c}});
   face(p,v,t,light,overlay,0,1,0,new float[][]{{x,b,c},{a,b,c},{a,b,z},{x,b,z}});
 }
 private static void orient(PoseStack p,BlockState s){
   var d=s.getValue(IedHorizontalDeviceBlock.HORIZONTAL_FACING);float angle=switch(d){case EAST->-90;case SOUTH->180;case WEST->90;default->0;};
   p.translate(.5,0,.5);p.mulPose(Axis.YP.rotationDegrees(angle));p.translate(-.5,0,-.5);
 }
 private static void blade(PoseStack ps,MultiBufferSource b,int l,int o,float f){
   // Fixed-length blade, rotating about its real hinge, never resized.
   ps.pushPose();ps.translate(MotionProfile.PIVOT_X/16,MotionProfile.PIVOT_Y/16,MotionProfile.PIVOT_Z/16);
   ps.mulPose(Axis.ZP.rotationDegrees((float)MotionProfile.bladeAngle(f)));
   cube(ps,b,l,o,"copper",0,-.4,-.8,MotionProfile.BLADE_LENGTH,.4,.8);
   cube(ps,b,l,o,"brass",9,-.55,-1,10,.55,1);
   ps.popPose();
   // Sliding external linkage with fixed rod length.
   ps.pushPose();ps.translate(0,2.1*f/16,0);cube(ps,b,l,o,"silver",7.7,6.35,7.7,8.3,10,8.3);ps.popPose();
 }
 private static void flag(PoseStack ps,MultiBufferSource b,int l,int o,float f,double x,double y,double z,double w){
   ps.pushPose();ps.translate(0,1.2*f/16,0);cube(ps,b,l,o,"silver",x,y,z,x+w,y+.7,z+.5);ps.popPose();
 }
 private static void lamp(PoseStack p,MultiBufferSource b,int l,int o,boolean on,double x,double y,double z,double w,double h,double d){
   lamp(p,b,l,o,on,"green",x,y,z,w,h,d);
 }
 private static void lamp(PoseStack p,MultiBufferSource b,int l,int o,boolean on,String material,double x,double y,double z,double w,double h,double d){
   cube(p,b,on?0xF000F0:l,o,on?material:"black",x,y,z,x+w,y+h,z+d);
 }
 private static final class ResistorRenderer implements BlockEntityRenderer<IedDeviceBlockEntity>{
   @Override public void render(IedDeviceBlockEntity e,float partial,PoseStack ps,MultiBufferSource buffers,int light,int overlay){
      var s=e.getBlockState();if(!s.hasProperty(ResistorVisualProperties.HOT)||!s.getValue(ResistorVisualProperties.HOT)||!s.getValue(LargeEquipmentAssembly.LARGE))return;
      var kind=LabKind.valueOf(e.nativeDeviceType());
      ps.pushPose();orient(ps,s);
      for(var b:ResistorGlow.boxes(kind))cube(ps,buffers,0xF000F0,overlay,"amber",b[0]-.015,b[1]-.015,b[2]-.015,b[3]+.015,b[4]+.015,b[5]+.015);
      ps.popPose();
   }
 }
 private static final class GridRenderer implements BlockEntityRenderer<IedDeviceBlockEntity>{
   @Override public void render(IedDeviceBlockEntity e,float partial,PoseStack ps,MultiBufferSource buffers,int light,int overlay){
      var k=GridKind.valueOf(e.nativeDeviceType().substring(5));if(!k.switching)return;
      var s=e.getBlockState();float f=e.visualMotion(partial);boolean closed=s.getValue(EquipmentMotionProperties.CLOSED);
      ps.pushPose();orient(ps,s);
      var layout=LargeEquipmentAssembly.layout(s);
      if(layout!=null){
        if(layout.airSwitch){
          for(int i=0;i<2;i++){var a=layout.portPoint(i);var b=layout.portPoint(1-i);double len=Math.abs(b.x-a.x)*.5;ps.pushPose();ps.translate(a.x/16,a.y/16,a.z/16);if(i==1)ps.mulPose(Axis.YP.rotationDegrees(180));ps.mulPose(Axis.ZP.rotationDegrees((float)MotionProfile.bladeAngle(f)));cube(ps,buffers,light,overlay,"substation/"+k.id+"/copper",0,-.8,-1.2,len,.8,1.2);ps.popPose();}
        }else{lamp(ps,buffers,light,overlay,closed,6,12,16,2,2,.5);}
        ps.popPose();return;
      }
      if(k.airSwitch){blade(ps,buffers,light,overlay,f);}
      else if(k.breaker()){
         ps.pushPose();ps.translate(0,1.8*f/16,0);cube(ps,buffers,light,overlay,"silver",7.4,6.6,3.7,8.6,8.4,4.9);ps.popPose();
         lamp(ps,buffers,light,overlay,closed,9.2,4.8,2.6,.8,.8,.4);
      }else{
         flag(ps,buffers,light,overlay,f,6.9,4.5,1.2,2.2);
         lamp(ps,buffers,light,overlay,closed,4,7.4,1.15,1.1,1.1,.25);
      }
      ps.popPose();
   }
   // Blade can extend above the interim one-block housing. Full collision envelope is part of multiblock revision.
   @Override public boolean shouldRenderOffScreen(IedDeviceBlockEntity e){return GridKind.valueOf(e.nativeDeviceType().substring(5)).airSwitch;}
   @Override public int getViewDistance(){return 256;}
 }
 private static final class ProtectionRenderer implements BlockEntityRenderer<IedDeviceBlockEntity>{
   @Override public void render(IedDeviceBlockEntity e,float partial,PoseStack ps,MultiBufferSource b,int light,int overlay){
      var s=e.getBlockState();var k=ProtectionKind.valueOf(e.nativeDeviceType().substring(11));boolean trip=s.getValue(EquipmentMotionProperties.TRIPPED);float f=e.visualMotion(partial);
      ps.pushPose();orient(ps,s);
      if(s.getValue(CabinetAssembly.LARGE)){
         if(k==ProtectionKind.SYNC){HeavySynchronizerRenderer.render(e,partial,ps,b,light,overlay);ps.popPose();return;}
         cube(ps,b,trip?0xF000F0:light,overlay,trip?"red":"led",13.2,8,0,14.5,9.1,.45);ps.pushPose();ps.translate(0,1.2*f/16,0);cube(ps,b,light,overlay,"silver",6.5,7.2,0,9.5,8.4,.65);ps.popPose();ps.popPose();return;
      }
      if(!k.surge()){
         // Ganged handle moves as one piece; red flag denotes a latched trip.
         ps.pushPose();ps.translate(0,2.1*f/16,0);cube(ps,b,light,overlay,"black",2,5,0,14,6.4,.55);
         for(int j=0;j<k.poles;j++)cube(ps,b,light,overlay,"silver",k.x(j)-.55,4.4,0,k.x(j)+.55,7.1,.65);
         ps.popPose();
      }
      cube(ps,b,trip?0xF000F0:light,overlay,trip?"red":"led",12,9,0,13.7,10.2,.55);
      ps.popPose();
   }
   @Override public boolean shouldRenderOffScreen(IedDeviceBlockEntity e){
      var s=e.getBlockState();return s.hasProperty(CabinetAssembly.LARGE)&&s.getValue(CabinetAssembly.LARGE)&&"protection:SYNC".equals(e.nativeDeviceType());
   }
   @Override public int getViewDistance(){return 128;}
 }
 private static final class HvdcRenderer implements BlockEntityRenderer<IedDeviceBlockEntity>{
   @Override public void render(IedDeviceBlockEntity e,float partial,PoseStack p,MultiBufferSource b,int light,int overlay){
      if(!(e instanceof NativeHvdcEntity station))return;
      p.pushPose();orient(p,e.getBlockState());
      lamp(p,b,light,overlay,station.visualFormed(),"amber",2.1,13.15,.15,.8,.55,.1);
      lamp(p,b,light,overlay,station.visualEnabled(),"green",4.1,13.15,.15,.8,.55,.1);
      lamp(p,b,light,overlay,station.visualFault(),"red",6.1,13.15,.15,.8,.55,.1);
      p.popPose();
   }
 }
 private static final class ConverterRenderer implements BlockEntityRenderer<IedDeviceBlockEntity>{
   @Override public void render(IedDeviceBlockEntity e,float partial,PoseStack ps,MultiBufferSource b,int light,int overlay){
      var s=e.getBlockState();int speed=s.getValue(EquipmentMotionProperties.FAN);boolean fault=s.getValue(EquipmentMotionProperties.FAULT);var kind=ConverterKind.valueOf(e.nativeDeviceType().substring(10));
      ps.pushPose();orient(ps,s);
      float angle=e instanceof NativeCabinetEntity cabinet?cabinet.visualFanAngle(partial):0;
      if(kind.advanced()){
         lamp(ps,b,light,overlay,!fault&&speed>0,2,7,.1,.8,1,.5);
         lamp(ps,b,light,overlay,fault,"red",12.2,7,.1,.8,1,.5);
         if(s.getValue(CabinetAssembly.LARGE)){
            var layout=CabinetLayout.of(kind);
            for(int j=0;j<layout.width;j++){
               ps.pushPose();ps.translate((8+16*j)/16.0,(16*layout.height-.5)/16.0,.5);
               ps.mulPose(Axis.YP.rotationDegrees(angle));
               for(int k=0;k<4;k++){ps.mulPose(Axis.YP.rotationDegrees(90));cube(ps,b,light,overlay,"silver",-.75,-.15,.8,.75,.12,3.9);}
               cube(ps,b,light,overlay,"steel",-1,-.2,-1,1,.18,1);ps.popPose();
            }
         }
         ps.popPose();return;
      }
      // Top bay fan on the front face. Angle is local to the client, speed is synchronized by block state.
      int width=s.getValue(CabinetAssembly.LARGE)?CabinetLayout.of(kind).width:kind.width;
      int fanY=s.getValue(CabinetAssembly.LARGE)?41:25;
      for(int j=0;j<width;j++){
         ps.pushPose();ps.translate((8+16*j)/16.0,fanY/16.0,1.15/16.0);
         ps.mulPose(Axis.ZP.rotationDegrees(angle));
         for(int k=0;k<4;k++){ps.mulPose(Axis.ZP.rotationDegrees(90));cube(ps,b,light,overlay,"silver",-.7,.5,0,.7,4,.55);}
         cube(ps,b,light,overlay,"steel",-1,-1,-.1,1,1,.8);ps.popPose();
      }
      lamp(ps,b,light,overlay,!fault&&speed>0,1,7,.1,1.2,1.2,.5);
      lamp(ps,b,light,overlay,fault,"red",13.7,7,.1,1.2,1.2,.5);
      ps.popPose();
   }
   @Override public boolean shouldRenderOffScreen(IedDeviceBlockEntity e){return true;}
 }
 private static final class PhaseRenderer implements BlockEntityRenderer<IedDeviceBlockEntity>{
   @Override public void render(IedDeviceBlockEntity e,float partial,PoseStack ps,MultiBufferSource buffers,int light,int overlay){
      var s=e.getBlockState();var kind=PhaseKind.valueOf(e.nativeDeviceType().substring(6));
      if(kind==PhaseKind.SOURCE&&s.getValue(CabinetAssembly.LARGE)){
          ps.pushPose();orient(ps,s);boolean active=s.getValue(EquipmentMotionProperties.MOTION)==MotionProfile.STEPS;
          for(int j=0;j<3;j++)lamp(ps,buffers,light,overlay,active,3+4*j,4,.1,1.8,1.2,.45);
          ps.popPose();return;
      }
      if(kind!=PhaseKind.BREAKER)return;
      float f=e.visualMotion(partial);boolean closed=s.getValue(EquipmentMotionProperties.MOTION)==MotionProfile.STEPS;
      ps.pushPose();orient(ps,s);
      if(s.getValue(CabinetAssembly.LARGE)){for(int j=0;j<3;j++){double x=2+4*j;ps.pushPose();ps.translate(0,1.1*f/16,0);cube(ps,buffers,light,overlay,"silver",x-.5,7.5,0,x+.5,8.7,.6);ps.popPose();}ps.popPose();return;}
      for(int j=0;j<3;j++){
         double x=2+4*j;ps.pushPose();ps.translate(0,1.5*f/16,0);cube(ps,buffers,light,overlay,"silver",x-.45,3.2,3.3,x+.45,4.8,4);ps.popPose();
         lamp(ps,buffers,light,overlay,closed,4+3*j,3.7,3.3,.8,.7,.3);
      }ps.popPose();
   }
 }
}
