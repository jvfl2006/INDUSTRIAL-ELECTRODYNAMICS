package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static io.github.jvfl2006.industrialelectrodynamics.PanelLayout.*;

@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class PanelClient {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){
        e.registerBlockEntityRenderer(ModularPanel.TYPE.get(),context->new Renderer());
    }
    static void open(PanelWire.Open packet){
        var mc=Minecraft.getInstance();var a=packet.edit().target();
        if(mc.level!=null&&a.dimension().equals(mc.level.dimension().location()))
            mc.setScreen(new PanelEditor(packet));
    }
    static void deviceInfo(PanelWire.DeviceInfo packet){
        if(Minecraft.getInstance().screen instanceof PanelEditor editor)editor.receiveDeviceInfo(packet);
    }
    static void wall(PanelWire.WallView packet){
        Minecraft.getInstance().setScreen(new PanelWallScreen(packet));
    }
    static void frame(PanelWire.Frame packet){
        var l=Minecraft.getInstance().level;var a=packet.target();
        if(l==null||!l.dimension().location().equals(a.dimension())||!l.hasChunkAt(a.pos())||
            !(l.getBlockEntity(a.pos()) instanceof ModularPanel.Tile t)||!a.id().equals(t.identity)||
            a.revision()!=t.revision||packet.tick()<=t.lastFrame||packet.values().length!=t.layout.widgets().size())return;
        t.prior=t.values;t.values=packet.values();t.lastFrame=packet.tick();
        for(int i=0;i<t.values.length;i++){
            var w=t.layout.widgets().get(i);
            if(w.kind()==Kind.GRAPH){
                var h=t.traces.computeIfAbsent(i,k->new ArrayDeque<>());
                if(h.size()>=30)h.removeFirst();h.addLast(t.values[i]);
            }
        }
    }
    private static final class Renderer implements BlockEntityRenderer<ModularPanel.Tile>{
        static final RenderType MAT=RenderType.entityCutoutNoCull(new ResourceLocation("minecraft","textures/block/white_concrete.png"));
        private final Map<Double,String> formats=new LinkedHashMap<>(256,.75f,true){
            @Override protected boolean removeEldestEntry(Map.Entry<Double,String> e){return size()>512;}
        };
        private final WorldArt art=new WorldArt();
        @Override public int getViewDistance(){return 48;}
        @Override public void render(ModularPanel.Tile t,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
            if(t.getLevel()==null)return;
            var cam=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            var pos=t.getBlockPos();
            double dx=cam.x-(pos.getX()+.5),dy=cam.y-(pos.getY()+.5),dz=cam.z-(pos.getZ()+.5);
            boolean skipMicro=(dx*dx+dy*dy+dz*dz)>484.0;
            var face=t.getBlockState().getValue(BlockStateProperties.FACING);
            pose.pushPose();
            try{
                pose.translate(.5,.5,.5);
                switch(face){
                    case NORTH -> pose.mulPose(Axis.YP.rotationDegrees(180));
                    case EAST -> pose.mulPose(Axis.YP.rotationDegrees(90));
                    case WEST -> pose.mulPose(Axis.YP.rotationDegrees(-90));
                    case UP -> pose.mulPose(Axis.XP.rotationDegrees(-90));
                    case DOWN -> pose.mulPose(Axis.XP.rotationDegrees(90));
                    default -> {}
                }
                pose.translate(-.5,.5,.501);pose.scale(1f/32,-1f/32,1f/32);
                art.begin(pose,buffers,light,skipMicro);
                art.base(t.layout);
                long now=t.getLevel().getGameTime();
                boolean fresh=t.lastFrame!=Long.MIN_VALUE&&now-t.lastFrame<=44;
                for(int i=0;i<t.layout.widgets().size();i++){
                    var w=t.layout.widgets().get(i);
                    double v=fresh&&i<t.values.length?t.values[i]:Double.NaN,move=v;
                    if(w.kind()==Kind.DIAL&&Double.isFinite(v)&&i<t.prior.length&&Double.isFinite(t.prior[i])){
                        double f=Math.min(1,Math.max(0,(now-t.lastFrame+partial)/4.0));
                        move=t.prior[i]*(1-f)+v*f;
                    }
                    pose.pushPose();
                    try{
                        float x=w.x()+w.w()/2f,y=w.y()+w.h()/2f;
                        pose.translate(x,y,0);pose.mulPose(Axis.ZP.rotationDegrees(90*w.turn()));pose.translate(-x,-y,0);
                        art.instrument(w,v,move,t.traces.get(i),w.kind()==Kind.NUMBER?formats.computeIfAbsent(v,PanelArt::number):"");
                    }finally{pose.popPose();}
                }
                art.flushText();
            }finally{pose.popPose();}
        }
    }
    private record TextCmd(String s,int color,org.joml.Matrix4f mat){}
    private static final class WorldArt extends PanelArt {
        PoseStack pose;MultiBufferSource buffers;int light;boolean skipMicro;
        final List<TextCmd> texts=new ArrayList<>(24);
        void begin(PoseStack p,MultiBufferSource b,int l,boolean skip){pose=p;buffers=b;light=l;skipMicro=skip;texts.clear();}
        @Override protected boolean lodSkipMicro(){return skipMicro;}
        void flushText(){
            if(texts.isEmpty())return;
            var font=Minecraft.getInstance().font;
            for(int i=0;i<texts.size();i++){
                var t=texts.get(i);
                font.drawInBatch(t.s,0,0,t.color,false,t.mat,buffers,
                    net.minecraft.client.gui.Font.DisplayMode.NORMAL,0,LightTexture.FULL_BRIGHT);
            }
            texts.clear();
        }
        void vertex(VertexConsumer v,float x,float y,float z,float u,float t,int c,int l){
            v.vertex(pose.last().pose(),x,y,z).color(c>>16&255,c>>8&255,c&255,255).uv(u,t)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(l).normal(pose.last().normal(),0,0,1).endVertex();
        }
        void quad(float x,float y,float z,float a,float b,float d,float e,float f,float g,float h,float i,float j,int c,int l){
            var v=buffers.getBuffer(Renderer.MAT);
            vertex(v,x,y,z,0,0,c,l);vertex(v,a,b,d,0,1,c,l);vertex(v,e,f,g,1,1,c,l);vertex(v,h,i,j,1,0,c,l);
        }
        @Override void rect(float x,float y,float w,float h,float z,int c){
            if(w<=0||h<=0)return;
            int l=(z>=.28f||z==.005f)&&c!=INK?LightTexture.FULL_BRIGHT:light;
            quad(x,y,z,x,y+h,z,x+w,y+h,z,x+w,y,z,c,l);
        }
        @Override void plate(float x,float y,float w,float h,float z,int c){
            float a=x+w,b=y+h,base=z>.3f?.24f:.01f;
            quad(x,y,base,x,b,base,x,b,z,x,y,z,DARK,light);
            quad(a,y,z,a,b,z,a,b,base,a,y,base,INK,light);
            quad(x,b,z,a,b,z,a,b,base,x,b,base,INK,light);
            quad(x,y,base,a,y,base,a,y,z,x,y,z,EDGE,light);
            rect(x,y,w,h,z,c);
        }
        @Override void line(float x,float y,float a,float b,float weight,float z,int c){
            float len=(float)Math.hypot(b-y,a-x);if(len==0)return;
            float dx=(b-y)*weight/(2*len),dy=(x-a)*weight/(2*len);
            quad(x+dx,y+dy,z,x-dx,y-dy,z,a-dx,b-dy,z,a+dx,b+dy,z,c,LightTexture.FULL_BRIGHT);
        }
        @Override void text(String s,float x,float y,float w,float h,float z,int c){
            if(s.isEmpty()||w<=0||h<=0)return;
            var font=Minecraft.getInstance().font;int width=font.width(s);
            float scale=Math.min(w/Math.max(1,width),h/font.lineHeight);
            pose.pushPose();
            try{
                pose.translate(x+(w-width*scale)/2,y+(h-font.lineHeight*scale)/2,z);
                pose.scale(scale,scale,scale);
                texts.add(new TextCmd(s,0xff000000|c,new org.joml.Matrix4f(pose.last().pose())));
            }finally{pose.popPose();}
        }
    }
}
