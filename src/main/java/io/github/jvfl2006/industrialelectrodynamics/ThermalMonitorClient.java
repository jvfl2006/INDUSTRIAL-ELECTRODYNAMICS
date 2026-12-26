package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = IndustrialElectrodynamics.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ThermalMonitorClient {
    private record Key(UUID owner, String device) {}
    private record CachedFrame(long tick, byte[] grid) {}

    private static final Map<Key, CachedFrame> FRAMES = new LinkedHashMap<>(64, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Key, CachedFrame> e) {
            return size() > 128;
        }
    };

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(ThermalMonitor.TYPE.get(), context -> new Renderer());
    }

    static void frame(ThermalMonitor.ThermalFrame packet) {
        if (packet.grid().length != ThermalWall.CELLS) return;
        FRAMES.put(new Key(packet.owner(), packet.device()), new CachedFrame(packet.tick(), packet.grid()));
    }

    private static final class Renderer implements BlockEntityRenderer<ThermalMonitor.Tile> {
        static final RenderType MAT = RenderType.entityCutoutNoCull(new ResourceLocation("minecraft", "textures/block/white_concrete.png"));

        @Override public void render(ThermalMonitor.Tile t, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            var level = t.getLevel();
            if (level == null) return;
            long now = level.getGameTime();
            var face = t.getBlockState().getValue(BlockStateProperties.FACING);

            if (t.cachedLayout == null || now - t.layoutTick >= 10 || now < t.layoutTick) {
                var wall = ThermalMonitor.collectWall(level, t.getBlockPos(), face);
                t.cachedLayout = ThermalWall.compute(wall.keySet(), new ThermalWall.Cell(0, 0));
                t.layoutTick = now;
            }
            var layout = t.cachedLayout;

            CachedFrame cached = (t.owner != null && !t.device.isEmpty()) ? FRAMES.get(new Key(t.owner, t.device)) : null;
            boolean fresh = cached != null && now - cached.tick() <= 80;

            pose.pushPose();
            try {
                pose.translate(0.5, 0.5, 0.5);
                switch (face) {
                    case NORTH -> pose.mulPose(Axis.YP.rotationDegrees(180));
                    case EAST -> pose.mulPose(Axis.YP.rotationDegrees(90));
                    case WEST -> pose.mulPose(Axis.YP.rotationDegrees(-90));
                    case UP -> pose.mulPose(Axis.XP.rotationDegrees(-90));
                    case DOWN -> pose.mulPose(Axis.XP.rotationDegrees(90));
                    default -> {}
                }
                pose.translate(-0.5, 0.5, 0.501);
                pose.scale(1f, -1f, 1f);

                var buf = buffers.getBuffer(MAT);
                // Dark OLED screen base
                quad(buf, pose, 0f, 0f, 1f, 1f, 0.002f, 0x060a0d, LightTexture.FULL_BRIGHT);

                // Outer metallic bezel only on exposed wall edges
                float b = ThermalWall.BEZEL;
                if (!layout.left())  quad(buf, pose, 0f, 0f, b, 1f, 0.015f, 0x2a363d, light);
                if (!layout.right()) quad(buf, pose, 1f - b, 0f, 1f, 1f, 0.015f, 0x2a363d, light);
                if (!layout.up())    quad(buf, pose, 0f, 0f, 1f, b, 0.015f, 0x2a363d, light);
                if (!layout.down())  quad(buf, pose, 0f, 1f - b, 1f, 1f, 0.015f, 0x2a363d, light);

                // Subtle cyan inner trim on outer edges
                float tW = 0.012f;
                if (!layout.left())  quad(buf, pose, b - tW, layout.up() ? 0f : b - tW, b, layout.down() ? 1f : 1f - b + tW, 0.018f, 0x00d4ff, LightTexture.FULL_BRIGHT);
                if (!layout.right()) quad(buf, pose, 1f - b, layout.up() ? 0f : b - tW, 1f - b + tW, layout.down() ? 1f : 1f - b + tW, 0.018f, 0x00d4ff, LightTexture.FULL_BRIGHT);
                if (!layout.up())    quad(buf, pose, layout.left() ? 0f : b - tW, b - tW, layout.right() ? 1f : 1f - b + tW, b, 0.018f, 0x00d4ff, LightTexture.FULL_BRIGHT);
                if (!layout.down())  quad(buf, pose, layout.left() ? 0f : b - tW, 1f - b, layout.right() ? 1f : 1f - b + tW, 1f - b + tW, 0.018f, 0x00d4ff, LightTexture.FULL_BRIGHT);

                float availW = layout.width() - 2f * b;
                float availH = layout.height() - 2f * b;
                float cellW = availW / ThermalWall.GRID;
                float cellH = availH / ThermalWall.GRID;
                float gap = Math.min(cellW, cellH) * 0.10f;

                float u0 = layout.localU(), u1 = u0 + 1f;
                float v0 = layout.localV(), v1 = v0 + 1f;

                for (int row = 0; row < ThermalWall.GRID; row++) {
                    float y0 = b + row * cellH + gap * 0.5f;
                    float y1 = b + (row + 1) * cellH - gap * 0.5f;
                    float cy0 = Math.max(v0, y0), cy1 = Math.min(v1, y1);
                    if (cy1 <= cy0) continue;

                    for (int col = 0; col < ThermalWall.GRID; col++) {
                        float x0 = b + col * cellW + gap * 0.5f;
                        float x1 = b + (col + 1) * cellW - gap * 0.5f;
                        float cx0 = Math.max(u0, x0), cx1 = Math.min(u1, x1);
                        if (cx1 <= cx0) continue;

                        int rgb = fresh
                            ? ThermalWall.colorFor(cached.grid()[row * ThermalWall.GRID + col], now)
                            : 0x0e161b;
                        quad(buf, pose, cx0 - u0, cy0 - v0, cx1 - u0, cy1 - v0, 0.010f, rgb, LightTexture.FULL_BRIGHT);
                    }
                }
            } finally {
                pose.popPose();
            }
        }

        private static void quad(VertexConsumer v, PoseStack pose, float x0, float y0, float x1, float y1, float z, int rgb, int light) {
            int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
            var mat = pose.last().pose();
            var norm = pose.last().normal();
            v.vertex(mat, x0, y0, z).color(r, g, b, 255).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(norm, 0, 0, 1).endVertex();
            v.vertex(mat, x0, y1, z).color(r, g, b, 255).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(norm, 0, 0, 1).endVertex();
            v.vertex(mat, x1, y1, z).color(r, g, b, 255).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(norm, 0, 0, 1).endVertex();
            v.vertex(mat, x1, y0, z).color(r, g, b, 255).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(norm, 0, 0, 1).endVertex();
        }
    }
}
