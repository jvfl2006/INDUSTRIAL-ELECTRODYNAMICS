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
    private record Key(UUID owner, String device, int mode, int maxScale) {}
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
        FRAMES.put(new Key(packet.owner(), packet.device(), packet.mode(), packet.maxScale()),
            new CachedFrame(packet.tick(), packet.grid()));
    }

    static void openConfig(ThermalMonitor.OpenConfig packet) {
        Minecraft.getInstance().setScreen(new ThermalMonitorScreen(packet));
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
            var cfg = t.config;

            CachedFrame cached = (t.owner != null && !t.device.isEmpty())
                ? FRAMES.get(new Key(t.owner, t.device, cfg.mode().ordinal(), cfg.maxScale()))
                : null;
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
                quad(buf, pose, 0f, 0f, 1f, 1f, 0.002f, 0x060a0d, LightTexture.FULL_BRIGHT);

                float b = ThermalWall.BEZEL;
                if (!layout.left())  quad(buf, pose, 0f, 0f, b, 1f, 0.015f, 0x2a363d, light);
                if (!layout.right()) quad(buf, pose, 1f - b, 0f, 1f, 1f, 0.015f, 0x2a363d, light);
                if (!layout.up())    quad(buf, pose, 0f, 0f, 1f, b, 0.015f, 0x2a363d, light);
                if (!layout.down())  quad(buf, pose, 0f, 1f - b, 1f, 1f, 0.015f, 0x2a363d, light);

                int trimColor = cfg.palette() == ThermalWall.Palette.CHERENKOV ? 0x33f6ff
                    : cfg.palette() == ThermalWall.Palette.FLIR ? 0xd91e85 : 0x00d4ff;
                float tW = 0.012f;
                if (!layout.left())  quad(buf, pose, b - tW, layout.up() ? 0f : b - tW, b, layout.down() ? 1f : 1f - b + tW, 0.018f, trimColor, LightTexture.FULL_BRIGHT);
                if (!layout.right()) quad(buf, pose, 1f - b, layout.up() ? 0f : b - tW, 1f - b + tW, layout.down() ? 1f : 1f - b + tW, 0.018f, trimColor, LightTexture.FULL_BRIGHT);
                if (!layout.up())    quad(buf, pose, layout.left() ? 0f : b - tW, b - tW, layout.right() ? 1f : 1f - b + tW, b, 0.018f, trimColor, LightTexture.FULL_BRIGHT);
                if (!layout.down())  quad(buf, pose, layout.left() ? 0f : b - tW, 1f - b, layout.right() ? 1f : 1f - b + tW, 1f - b + tW, 0.018f, trimColor, LightTexture.FULL_BRIGHT);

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

                        int pct = fresh ? cached.grid()[row * ThermalWall.GRID + col] : -1;
                        int rgb = fresh ? ThermalWall.colorFor(pct, cfg, now) : 0x0e161b;
                        quad(buf, pose, cx0 - u0, cy0 - v0, cx1 - u0, cy1 - v0, 0.010f, rgb, LightTexture.FULL_BRIGHT);

                        if (fresh && cfg.showNumbers() && pct >= 0) {
                            int ink = ThermalWall.isBright(rgb) ? 0x080c10 : 0xf4f9ff;
                            drawMiniNumber(buf, pose, pct, x0, y0, x1 - x0, y1 - y0, u0, v0, u1, v1, ink);
                        }
                    }
                }
            } finally {
                pose.popPose();
            }
        }

        private static void drawMiniNumber(VertexConsumer buf, PoseStack pose, int val,
                                           float cellX, float cellY, float cellW, float cellH,
                                           float u0, float v0, float u1, float v1, int ink) {
            String s = Integer.toString(Math.min(999, Math.max(0, val)));
            int len = s.length();
            float totalUnitsW = len * 3f + (len - 1);
            float px = Math.min(cellW * 0.68f / totalUnitsW, cellH * 0.55f / 5f);
            float startX = cellX + (cellW - totalUnitsW * px) * 0.5f;
            float startY = cellY + (cellH - 5f * px) * 0.5f;
            for (int d = 0; d < len; d++) {
                int mask = ThermalWall.DIGITS_3X5[s.charAt(d) - '0'];
                float dx = startX + d * 4f * px;
                for (int r = 0; r < 5; r++) {
                    for (int c = 0; c < 3; c++) {
                        if ((mask & (1 << (14 - (r * 3 + c)))) == 0) continue;
                        float qx0 = Math.max(u0, dx + c * px);
                        float qx1 = Math.min(u1, dx + (c + 1) * px);
                        float qy0 = Math.max(v0, startY + r * px);
                        float qy1 = Math.min(v1, startY + (r + 1) * px);
                        if (qx1 > qx0 && qy1 > qy0) {
                            quad(buf, pose, qx0 - u0, qy0 - v0, qx1 - u0, qy1 - v0, 0.016f, ink, LightTexture.FULL_BRIGHT);
                        }
                    }
                }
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
