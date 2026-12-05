/*
 * Copyright 2025 patryk3211
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
// Adapted from the pinned legacy hanging-wire renderer. Uses IED curve/mesh
// emission and the existing cable appearance; no fallback once chunk mesh arrives.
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
import io.github.jvfl2006.industrialelectrodynamics.IedHangingCableEntity;
import org.patryk3211.powergrid.collections.ModdedConfigs;

public final class IedHangingCableRenderer extends EntityRenderer<IedHangingCableEntity>{
    public IedHangingCableRenderer(EntityRendererProvider.Context ctx){super(ctx);}
    @Override public ResourceLocation getTextureLocation(IedHangingCableEntity entity){
        var entry=entity.getWireEntry();
        return entry==null?new ResourceLocation("powergrid","textures/special/copper_wire.png"):entry.texture();
    }
    @Override public void render(IedHangingCableEntity entity,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        if(CableVisualClient.managed(entity.getUUID())||entity.isOverheated()||entity.terminalPos1==null||entity.terminalPos2==null)return;
        var entry=entity.getWireEntry();if(entry==null)return;
        var curve=new CableCurve(entity.terminalPos1,entity.terminalPos2,entry.horizontalCoefficient(),entry.verticalCoefficient(),entry.wireThickness());
        var pos=entity.position();float step=.5f;
        boolean simple=!Minecraft.useFancyGraphics();
        var player=Minecraft.getInstance().player;
        if(ModdedConfigs.client().wireLOD.get()&&player!=null){
            double d=player.position().distanceToSqr(pos);
            if(d>64*64){step=3;simple=true;}else if(d>32*32)step=1.5f;
        }
        final boolean model=simple;
        var buffer=buffers.getBuffer(simple?RenderType.entityCutoutNoCull(getTextureLocation(entity)):RenderType.entityCutout(getTextureLocation(entity)));
        var world=entity.level();int color=entity.getColor()|0xff000000;
        float thicknessOffset=entity.getId()/16f;
        curve.runForSegments((x1,y1,z1,x2,y2,z2,offset,length)->{
            var block=BlockPos.containing((x1+x2)*.5+pos.x,(y1+y2)*.5+pos.y,(z1+z2)*.5+pos.z);
            int packed=LightTexture.pack(world.getBrightness(LightLayer.BLOCK,block),world.getBrightness(LightLayer.SKY,block));
            CableMeshRenderer.renderSegment(pose,buffer,x1,y1,z1,x2,y2,z2,curve.cross1,curve.cross2,packed,color,curve.thickness,thicknessOffset,(float)length,(float)offset,model);
        },step);
    }
}
