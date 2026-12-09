package io.github.jvfl2006.industrialelectrodynamics;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.jvfl2006.industrialelectrodynamics.physics.WindingGeometry;
import io.github.jvfl2006.industrialelectrodynamics.physics.WindingCrossSection;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class WindingRenderer implements BlockEntityRenderer<IedDeviceBlockEntity>{
 @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event){
   event.registerBlockEntityRenderer(LabRegistry.COIL_ENTITY.get(),ctx->new WindingRenderer());
 }
 private static double[] point(double x,double y,double z,Direction axis,int spin){
   for(int i=0;i<spin;i++){double a=x;x=16-z;z=a;}
   return switch(axis){case UP->new double[]{x,y,z};case DOWN->new double[]{x,16-y,16-z};case NORTH->new double[]{x,z,16-y};case SOUTH->new double[]{x,16-z,y};case EAST->new double[]{y,16-x,z};case WEST->new double[]{16-y,x,z};};
 }
 private static void box(PoseStack p,MultiBufferSource b,int l,int o,Direction d,int spin,String mat,double x,double y,double z,double xx,double yy,double zz){
   var a=point(x,y,z,d,spin);var c=point(xx,yy,zz,d,spin);
   MechanicalRenderers.cube(p,b,l,o,mat,Math.min(a[0],c[0]),Math.min(a[1],c[1]),Math.min(a[2],c[2]),Math.max(a[0],c[0]),Math.max(a[1],c[1]),Math.max(a[2],c[2]));
 }
 @Override public void render(IedDeviceBlockEntity e,float partial,PoseStack p,MultiBufferSource b,int l,int o){
   var s=e.getBlockState();boolean secondary=s.is(LabRegistry.LINKED_SECONDARY.get());if(!secondary&&!s.is(LabRegistry.LINKED_PRIMARY.get()))return;
   var d=s.getValue(CoilGeometry.AXIS_DIRECTION);int spin=s.getValue(CoilGeometry.PORT_ROTATION);
   boolean start=s.getValue(CoilGeometry.START),end=s.getValue(CoilGeometry.END);
   int turns=e.visualTurns(),bands=WindingGeometry.bands(turns);double r=WindingGeometry.radius(turns);
   double low=start?.7:0,high=end?15.3:16,step=(high-low)/bands;
   var cells=WindingRenderLayout.cells(e);
   NativeCableClientSmoke.windingDrawn(e.getBlockPos(),cells.size(),bands);
   var copper=WindingCrossSection.rectangles(cells,8-r);
   var ceramic=WindingCrossSection.rectangles(cells,3.2);
   var flange=WindingCrossSection.rectangles(cells,.6);
   // Both materials partition the same axial interval. No static winding
   // overlays, no per-extension flange and no coplanar ceramic/copper sides.
   double cursor=low;
   for(int i=0;i<bands;i++){
     double y=low+i*step,from=y+.05,to=y+step*.88;
     layer(p,b,l,o,d,spin,"ceramic",ceramic,cursor,from);
     layer(p,b,l,o,d,spin,secondary?"bronze":"copper",copper,from,to);
     cursor=to;
   }
   layer(p,b,l,o,d,spin,"ceramic",ceramic,cursor,high);
   if(start){layer(p,b,l,o,d,spin,"iron",flange,0,.7);pad(p,b,l,o,d,spin,1,true);}
   if(end){layer(p,b,l,o,d,spin,"iron",flange,15.3,16);pad(p,b,l,o,d,spin,9,false);}
 }
 @Override public boolean shouldRenderOffScreen(IedDeviceBlockEntity e){return true;}
 @Override public int getViewDistance(){return 128;}
 private static void layer(PoseStack p,MultiBufferSource b,int l,int o,Direction d,int spin,String mat,List<WindingCrossSection.Rect> rects,double low,double high){
   if(high<=low)return;
   for(var r:rects)box(p,b,l,o,d,spin,mat,r.x(),low,r.z(),r.xx(),high,r.zz());
 }
 private static void pad(PoseStack p,MultiBufferSource b,int l,int o,Direction d,int spin,double y,boolean dot){
   box(p,b,l,o,d,spin,"ceramic",12,y,3.5,15,y+6,12.5);
   box(p,b,l,o,d,spin,"brass",13.5,y+.5,4,15.5,y+5.5,12);
   box(p,b,l,o,d,spin,"copper",14.5,y,4,16,y+6,12);
   box(p,b,l,o,d,spin,"brass",15.5,y+2.25,4.5,16,y+3.75,5.5);
   box(p,b,l,o,d,spin,"brass",15.5,y+2.25,10.5,16,y+3.75,11.5);
   if(dot)box(p,b,l,o,d,spin,"red",14.75,y+.25,3,15.75,y+5.75,4);
 }
}
