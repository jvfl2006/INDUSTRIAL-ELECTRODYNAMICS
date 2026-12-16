package io.github.jvfl2006.industrialelectrodynamics.visual;

import java.util.*;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.MultiBufferSource;
import com.mojang.blaze3d.vertex.BufferBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import io.github.jvfl2006.industrialelectrodynamics.IndustrialElectrodynamics;

/** Terrain-stage rendering, independent of entity tracking. Cached CPU meshes.
 * The render pass intentionally avoids internal chunk compiler/shader mixins. */
@Mod.EventBusSubscriber(modid=IndustrialElectrodynamics.MOD_ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.FORGE)
public final class CableVisualClient {
    private record Cached(CableVisual visual,CableVisual.Mesh near,CableVisual.Mesh far){}
    private static final Map<UUID,Cached> VALUES=new HashMap<>();
    private static final Map<Long,Set<UUID>> COLUMNS=new HashMap<>();
    private static final MultiBufferSource.BufferSource BUFFER=MultiBufferSource.immediate(new BufferBuilder(262144));
    private static ClientLevel level;
    private static void align(ClientLevel l){if(level!=l){VALUES.clear();COLUMNS.clear();level=l;}}
    private static void remove(UUID id){
        var c=VALUES.remove(id);if(c==null)return;
        var keys=new HashSet<>(c.near.columns().keySet());keys.addAll(c.far.columns().keySet());
        for(long k:keys){var ids=COLUMNS.get(k);if(ids!=null){ids.remove(id);if(ids.isEmpty())COLUMNS.remove(k);}}
    }
    public static void accept(CableVisualNetwork.Delta d){
        var l=Minecraft.getInstance().level;if(l==null||!l.dimension().location().equals(d.dimension()))return;
        align(l);d.remove().forEach(CableVisualClient::remove);
        for(var v:d.add()){
            var old=VALUES.get(v.id());if(old!=null&&old.visual.equals(v))continue;
            remove(v.id());var near=v.mesh(.5);var far=v.mesh(2);
            if(near.columns().isEmpty())continue;
            VALUES.put(v.id(),new Cached(v,near,far));
            var keys=new HashSet<>(near.columns().keySet());keys.addAll(far.columns().keySet());
            for(long k:keys)COLUMNS.computeIfAbsent(k,x->new HashSet<>()).add(v.id());
        }
    }
    public static boolean managed(UUID id){return level==Minecraft.getInstance().level&&VALUES.containsKey(id);}
    @SubscribeEvent public static void unload(LevelEvent.Unload e){if(e.getLevel()==level)align(null);}
    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES)return;
        var mc=Minecraft.getInstance();var l=mc.level;align(l);if(l==null||VALUES.isEmpty())return;
        var cam=e.getCamera().getPosition();var ps=e.getPoseStack();
        int range=mc.options.getEffectiveRenderDistance(),cx=(int)Math.floor(cam.x/16),cz=(int)Math.floor(cam.z/16);
        // Choose one complete LOD per cable, preventing gaps where columns meet.
        var lod=new HashMap<UUID,Boolean>();
        for(int x=cx-range;x<=cx+range;x++)for(int z=cz-range;z<=cz+range;z++){
            if(!l.hasChunk(x,z))continue;
            long key=ChunkPos.asLong(x,z);var ids=COLUMNS.get(key);if(ids==null)continue;
            for(var id:ids){
                var c=VALUES.get(id);if(c==null)continue;
                var v=c.visual;boolean far=lod.computeIfAbsent(id,k->v.a().lerp(v.b(),.5).distanceToSqr(cam)>96*96);
                var mesh=far?c.far:c.near;var segments=mesh.columns().get(key);if(segments==null)continue;
                boolean simple=far||!Minecraft.useFancyGraphics();
                var type=simple?RenderType.entityCutoutNoCull(v.texture()):RenderType.entityCutout(v.texture());
                for(var seg:segments){
                    if(!e.getFrustum().isVisible(new AABB(seg.a(),seg.b()).inflate(v.thickness()+.1)))continue;
                    var pos=BlockPos.containing(seg.a().lerp(seg.b(),.5));
                    int light=LightTexture.pack(l.getBrightness(LightLayer.BLOCK,pos),l.getBrightness(LightLayer.SKY,pos));
                    var a=seg.a().subtract(cam);var b=seg.b().subtract(cam);
                    var buf=BUFFER.getBuffer(type);
                    CableMeshRenderer.renderSegment(ps,buf,a.x,a.y,a.z,b.x,b.y,b.z,v.cross1(seg,mesh),v.cross2(seg,mesh),
                        light,v.renderColor(),v.thickness(),0,seg.length(),seg.offset(),simple);
                    io.github.jvfl2006.industrialelectrodynamics.NativeCableClientSmoke.drawn(v.id(),v.renderColor());
                }
            }
        }
        BUFFER.endBatch();
    }
}
