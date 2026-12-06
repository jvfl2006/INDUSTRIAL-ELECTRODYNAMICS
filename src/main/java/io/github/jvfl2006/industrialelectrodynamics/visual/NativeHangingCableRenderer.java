package io.github.jvfl2006.industrialelectrodynamics.visual;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.LightLayer;
import io.github.jvfl2006.industrialelectrodynamics.NativeHangingCableEntity;

/** Same IED mesh emitter, without a Power Grid entity/config reference. */
public final class NativeHangingCableRenderer extends EntityRenderer<NativeHangingCableEntity>{
    public NativeHangingCableRenderer(EntityRendererProvider.Context ctx){super(ctx);}
    @Override public ResourceLocation getTextureLocation(NativeHangingCableEntity entity){
        var v=entity.visual();return v==null?new ResourceLocation("industrialelectrodynamics","textures/special/copper_wire.png"):v.texture();
    }
    @Override public void render(NativeHangingCableEntity entity,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        var v=entity.visual();if(v==null||CableVisualClient.managed(entity.getUUID()))return;
        if(v.routed()){
            var mesh=v.mesh(.5);var pos=entity.position();var world=entity.level();boolean simple=!Minecraft.useFancyGraphics();
            var buffer=buffers.getBuffer(simple?RenderType.entityCutoutNoCull(v.texture()):RenderType.entityCutout(v.texture()));
            for(var column:mesh.columns().values())for(var seg:column){
                var mid=BlockPos.containing(seg.a().lerp(seg.b(),.5));int packed=LightTexture.pack(world.getBrightness(LightLayer.BLOCK,mid),world.getBrightness(LightLayer.SKY,mid));
                var a=seg.a().subtract(pos);var b=seg.b().subtract(pos);
                CableMeshRenderer.renderSegment(pose,buffer,a.x,a.y,a.z,b.x,b.y,b.z,v.cross1(seg,mesh),v.cross2(seg,mesh),packed,v.color()|0xff000000,v.thickness(),entity.getId()/16f,seg.length(),seg.offset(),simple);
            }return;
        }
        var curve=new CableCurve(v.a(),v.b(),v.horizontal(),v.vertical(),v.thickness());
        var pos=entity.position();float step=.5f;boolean simple=!Minecraft.useFancyGraphics();
        var player=Minecraft.getInstance().player;
        if(player!=null){double d=player.position().distanceToSqr(pos);if(d>64*64){step=3;simple=true;}else if(d>32*32)step=1.5f;}
        final boolean model=simple;
        var buffer=buffers.getBuffer(simple?RenderType.entityCutoutNoCull(v.texture()):RenderType.entityCutout(v.texture()));
        var world=entity.level();int color=v.color()|0xff000000;
        curve.runForSegments((x1,y1,z1,x2,y2,z2,offset,length)->{
            var block=BlockPos.containing((x1+x2)*.5+pos.x,(y1+y2)*.5+pos.y,(z1+z2)*.5+pos.z);
            int packed=LightTexture.pack(world.getBrightness(LightLayer.BLOCK,block),world.getBrightness(LightLayer.SKY,block));
            CableMeshRenderer.renderSegment(pose,buffer,x1,y1,z1,x2,y2,z2,curve.cross1,curve.cross2,packed,color,curve.thickness,entity.getId()/16f,(float)length,(float)offset,model);
        },step);
    }
}
