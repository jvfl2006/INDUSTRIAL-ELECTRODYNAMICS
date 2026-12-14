package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.jvfl2006.industrialelectrodynamics.turbine.leviathan.LeviathanPartEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/**
 * Animated top-mounted industrial relief valve: flanged pressure seat,
 * eight bolts, hydraulic stem and lifting brass cap. This is a small,
 * separately animated BER overlay and is never baked into the terrain mesh.
 */
final class LeviathanReliefValveVisual {
 private static final ResourceLocation TEXTURE=new ResourceLocation(
   IndustrialElectrodynamics.MOD_ID,"textures/leviathan/material_atlas.png");
 private static final int SEGMENTS=16;
 private LeviathanReliefValveVisual(){}

 static void render(LeviathanPartEntity e,float partial,PoseStack stack,
                    MultiBufferSource buffers,int light,int overlay){
  if(!e.visualFormed()||(e.visualAnchorX()!=7&&e.visualAnchorX()!=27))return;
  double lift=Math.max(0,Math.min(1,e.visualAnchorX()==7?e.visualInletVentOpening():e.visualVentOpening()));
  // Rotor is at world y=5; casing crown is around y=10. The valve
  // extends above the crown near the LP center of the machine.
  stack.pushPose();
  try{
   stack.translate(.5,5.22,.5);
   var pose=stack.last();
   var consumer=buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
   cylinder(consumer,pose,.58,0,.10,.43f,.48f,.52f,light,overlay); // steel seat
   cylinder(consumer,pose,.68,.09,.19,.53f,.57f,.60f,light,overlay); // bolted flange
   cylinder(consumer,pose,.35,.19,.36,.38f,.43f,.47f,light,overlay); // valve body
   cylinder(consumer,pose,.105,.35,.74+lift*.42,.76f,.65f,.43f,light,overlay); // spindle
   cylinder(consumer,pose,.53,.64+lift*.42,.85+lift*.42,
     .78f,.52f,.27f,light,overlay); // animated lifting brass disc
   cylinder(consumer,pose,.27,.86+lift*.42,.91+lift*.42,
     .48f,.51f,.55f,light,overlay); // disc boss
   for(int i=0;i<8;i++){
    double a=2*Math.PI*i/8;
    stack.pushPose();
    try{
     stack.translate(.57*Math.cos(a),0,.57*Math.sin(a));
     cylinder(consumer,stack.last(),.067,.19,.25,.35f,.39f,.43f,light,overlay);
    }finally{stack.popPose();}
   }
  }finally{stack.popPose();}
 }

 private static void cylinder(VertexConsumer v,PoseStack.Pose pose,double r,double y0,double y1,
                              float red,float green,float blue,int light,int overlay){
  final float u0=.005f,u1=.117f,v0=.005f,v1=.225f;
  for(int i=0;i<SEGMENTS;i++){
   double a=2*Math.PI*i/SEGMENTS,b=2*Math.PI*(i+1)/SEGMENTS;
   float xa=(float)(Math.cos(a)*r),za=(float)(Math.sin(a)*r);
   float xb=(float)(Math.cos(b)*r),zb=(float)(Math.sin(b)*r);
   float nx=(float)Math.cos((a+b)*.5),nz=(float)Math.sin((a+b)*.5);
   put(v,pose,xa,(float)y0,za,red,green,blue,u0,v1,nx,0,nz,light,overlay);
   put(v,pose,xb,(float)y0,zb,red,green,blue,u1,v1,nx,0,nz,light,overlay);
   put(v,pose,xb,(float)y1,zb,red,green,blue,u1,v0,nx,0,nz,light,overlay);
   put(v,pose,xa,(float)y1,za,red,green,blue,u0,v0,nx,0,nz,light,overlay);
   // Flat machined top faces. Degenerate fourth vertex makes a triangle.
   put(v,pose,0,(float)y1,0,red,green,blue,u0,v0,0,1,0,light,overlay);
   put(v,pose,xa,(float)y1,za,red,green,blue,u1,v0,0,1,0,light,overlay);
   put(v,pose,xb,(float)y1,zb,red,green,blue,u1,v1,0,1,0,light,overlay);
   put(v,pose,0,(float)y1,0,red,green,blue,u0,v0,0,1,0,light,overlay);
  }
 }
 private static void put(VertexConsumer c,PoseStack.Pose pose,float x,float y,float z,
                         float red,float green,float blue,float u,float v,
                         float nx,float ny,float nz,int light,int overlay){
  var m=pose.pose();var normal=pose.normal();
  float tx=m.m00()*x+m.m10()*y+m.m20()*z+m.m30();
  float ty=m.m01()*x+m.m11()*y+m.m21()*z+m.m31();
  float tz=m.m02()*x+m.m12()*y+m.m22()*z+m.m32();
  float nnx=normal.m00()*nx+normal.m10()*ny+normal.m20()*nz;
  float nny=normal.m01()*nx+normal.m11()*ny+normal.m21()*nz;
  float nnz=normal.m02()*nx+normal.m12()*ny+normal.m22()*nz;
  c.vertex(tx,ty,tz,red,green,blue,1,u,v,overlay,light,nnx,nny,nnz);
 }
}
