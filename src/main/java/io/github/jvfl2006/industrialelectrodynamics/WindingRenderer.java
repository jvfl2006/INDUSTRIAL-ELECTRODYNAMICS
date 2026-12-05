package io.github.jvfl2006.industrialelectrodynamics;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.jvfl2006.industrialelectrodynamics.physics.WindingGeometry;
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
   box(p,b,l,o,d,spin,"ceramic",3.2,low,3.2,12.8,high,12.8);
   for(int i=0;i<bands;i++){double y=low+i*step;box(p,b,l,o,d,spin,secondary?"bronze":"copper",8-r,y+.05,8-r,8+r,y+step*.88,8+r);}
   if(start){box(p,b,l,o,d,spin,"iron",.6,0,.6,15.4,.7,15.4);pad(p,b,l,o,d,spin,1,true);}
   if(end){box(p,b,l,o,d,spin,"iron",.6,15.3,.6,15.4,16,15.4);pad(p,b,l,o,d,spin,9,false);}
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
