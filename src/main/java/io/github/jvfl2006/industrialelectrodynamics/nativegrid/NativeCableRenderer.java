package io.github.jvfl2006.industrialelectrodynamics.nativegrid;

import io.github.jvfl2006.industrialelectrodynamics.IndustrialElectrodynamics;
import io.github.jvfl2006.industrialelectrodynamics.physics.CableProfile;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.List;

/** Native world-pass cable mesh. No EntityRenderer, tracking distance or Power Grid types. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class NativeCableRenderer {
    private static final MultiBufferSource.BufferSource BUFFER=MultiBufferSource.immediate(new BufferBuilder(65536));
    private static ClientLevel world;
    private static List<NativeCableNetwork.Visual> wires=List.of();
    private NativeCableRenderer(){}
    private static void reset(ClientLevel level){if(world!=level){world=level;wires=List.of();}}
    static void accept(NativeCableNetwork.Frame frame){
        var l=Minecraft.getInstance().level;reset(l);
        if(l!=null&&l.dimension().location().equals(frame.dimension()))wires=frame.wires();
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){if(e.phase==TickEvent.Phase.END)reset(Minecraft.getInstance().level);}
    private static Vec3 vec(CableGeometry.Point p){return new Vec3(p.x(),p.y(),p.z());}
    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES)return;
        var mc=Minecraft.getInstance();reset(mc.level);if(world==null||wires.isEmpty())return;
        var cam=e.getCamera().getPosition();var pose=e.getPoseStack().last();
        int radius=mc.options.getEffectiveRenderDistance();int cx=CableGeometry.chunk(cam.x),cz=CableGeometry.chunk(cam.z);
        var v=BUFFER.getBuffer(CablePass.TYPE);
        for(var wire:wires){
            var g=wire.geometry();var a=vec(g.a());var b=vec(g.b());
            var bounds=new AABB(a,b).inflate(.1).expandTowards(0,-g.sag(),0);
            if(!e.getFrustum().isVisible(bounds))continue;
            int segments=Math.max(2,(int)Math.ceil(g.length()/(bounds.getCenter().distanceToSqr(cam)<4096?1:3)));
            boolean insulated=wire.profile().insulated&&!wire.insulationFailed();
            int red=insulated?45:wire.profile().material==CableProfile.Material.COPPER?190:170;
            int green=insulated?45:wire.profile().material==CableProfile.Material.COPPER?105:175;
            int blue=insulated?49:wire.profile().material==CableProfile.Material.COPPER?65:182;
            double r=Math.max(.017,Math.min(.055,.012+Math.sqrt(wire.profile().areaMm2)*.002));
            for(int i=0;i<segments;i++){
                double t0=i/(double)segments,t1=(i+1)/(double)segments;
                if(wire.conductorFailed()&&t0<.54&&t1>.46)continue;
                var mid=g.point((t0+t1)*.5);int x=CableGeometry.chunk(mid.x()),z=CableGeometry.chunk(mid.z());
                if(Math.abs(x-cx)>radius||Math.abs(z-cz)>radius||!world.hasChunk(x,z))continue;
                Vec3[] first=ring(g,t0,r),second=ring(g,t1,r);
                for(int j=0;j<6;j++){
                    int k=(j+1)%6;float shade=.68f+.32f*(float)((Math.cos(j*Math.PI/3)+1)*.5);
                    int rr=(int)(red*shade),gg=(int)(green*shade),bb=(int)(blue*shade);
                    vertex(v,pose,cam,first[j],rr,gg,bb);vertex(v,pose,cam,first[k],rr,gg,bb);
                    vertex(v,pose,cam,second[k],rr,gg,bb);vertex(v,pose,cam,second[j],rr,gg,bb);
                }
            }
        }
        BUFFER.endBatch(CablePass.TYPE);
    }
    private static Vec3[] ring(CableGeometry g,double t,double r){
        var a=g.a();var b=g.b();
        Vec3 tangent=new Vec3(b.x()-a.x(),b.y()-a.y()-4*g.sag()+8*g.sag()*t,b.z()-a.z()).normalize();
        Vec3 axis=Math.abs(tangent.y)<.95?new Vec3(0,1,0):new Vec3(1,0,0);
        Vec3 n=tangent.cross(axis).normalize(),m=tangent.cross(n).normalize(),center=vec(g.point(t));
        var out=new Vec3[6];for(int i=0;i<6;i++)out[i]=center.add(n.scale(r*Math.cos(i*Math.PI/3))).add(m.scale(r*Math.sin(i*Math.PI/3)));
        return out;
    }
    private static void vertex(VertexConsumer v,PoseStack.Pose pose,Vec3 camera,Vec3 p,int r,int g,int b){
        var d=p.subtract(camera);v.vertex(pose.pose(),(float)d.x,(float)d.y,(float)d.z).color(r,g,b,255).endVertex();
    }
    private static final class CablePass extends RenderType{
        private CablePass(){super("ied_native_unused",DefaultVertexFormat.POSITION_COLOR,VertexFormat.Mode.QUADS,256,false,false,()->{},()->{});}
        static final RenderType TYPE=create("ied_native_cable",DefaultVertexFormat.POSITION_COLOR,VertexFormat.Mode.QUADS,65536,false,false,
            CompositeState.builder().setShaderState(POSITION_COLOR_SHADER).setTransparencyState(NO_TRANSPARENCY)
            .setCullState(NO_CULL).setDepthTestState(LEQUAL_DEPTH_TEST).setOutputState(MAIN_TARGET).createCompositeState(false));
    }
}
