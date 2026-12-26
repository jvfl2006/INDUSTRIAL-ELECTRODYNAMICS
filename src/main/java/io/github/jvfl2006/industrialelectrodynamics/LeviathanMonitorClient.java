package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import java.util.*;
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
public final class LeviathanMonitorClient {
    private record Key(UUID owner, String device) {}
    private static final class CachedState {
        LeviathanMonitor.LeviathanFrame frame;
        final ArrayDeque<Float> powerHistory = new ArrayDeque<>(32);
    }

    private static final Map<Key, CachedState> STATES = new LinkedHashMap<>(32, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Key, CachedState> e) {
            return size() > 64;
        }
    };

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(LeviathanMonitor.TYPE.get(), context -> new Renderer());
    }

    static void frame(LeviathanMonitor.LeviathanFrame packet) {
        var key = new Key(packet.owner(), packet.device());
        var state = STATES.computeIfAbsent(key, k -> new CachedState());
        state.frame = packet;
        if (state.powerHistory.size() >= 30) state.powerHistory.removeFirst();
        state.powerHistory.addLast(packet.powerW());
    }

    private static final class Renderer implements BlockEntityRenderer<LeviathanMonitor.Tile> {
        static final RenderType MAT = RenderType.entityCutoutNoCull(new ResourceLocation("minecraft", "textures/block/white_concrete.png"));

        @Override public void render(LeviathanMonitor.Tile t, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            var level = t.getLevel();
            if (level == null) return;
            long now = level.getGameTime();
            var face = t.getBlockState().getValue(BlockStateProperties.FACING);

            if (t.cachedLayout == null || now - t.layoutTick >= 10 || now < t.layoutTick) {
                var wall = LeviathanMonitor.collectWall(level, t.getBlockPos(), face);
                t.cachedLayout = ThermalWall.compute(wall.keySet(), new ThermalWall.Cell(0, 0));
                t.layoutTick = now;
            }
            var layout = t.cachedLayout;
            CachedState cached = (t.owner != null && !t.device.isEmpty()) ? STATES.get(new Key(t.owner, t.device)) : null;
            var f = (cached != null && cached.frame != null && now - cached.frame.tick() <= 80) ? cached.frame : null;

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
                float u0 = layout.localU(), u1 = u0 + 1f;
                float v0 = layout.localV(), v1 = v0 + 1f;
                float W = layout.width(), H = layout.height();
                float b = ThermalWall.BEZEL;

                // Dark OLED backing
                rect(buf, pose, 0f, 0f, 1f, 1f, 0.002f, 0x070c10, LightTexture.FULL_BRIGHT);

                // Outer metallic bezel only on exposed wall edges
                if (!layout.left())  rect(buf, pose, 0f, 0f, b, 1f, 0.015f, 0x2a363d, light);
                if (!layout.right()) rect(buf, pose, 1f - b, 0f, 1f, 1f, 0.015f, 0x2a363d, light);
                if (!layout.up())    rect(buf, pose, 0f, 0f, 1f, b, 0.015f, 0x2a363d, light);
                if (!layout.down())  rect(buf, pose, 0f, 1f - b, 1f, 1f, 0.015f, 0x2a363d, light);

                boolean tripped = f != null && (f.flags() & 1) != 0;
                boolean maint = f != null && (f.flags() & 2) != 0;
                boolean brake = f != null && (f.flags() & 4) != 0;
                boolean ventIn = f != null && (f.flags() & 8) != 0;
                boolean ventEx = f != null && (f.flags() & 16) != 0;
                int trimColor = tripped && (now & 4) != 0 ? 0xff1744 : maint ? 0xffaa00 : 0x00d4ff;
                float tW = 0.012f;
                if (!layout.left())  rect(buf, pose, b - tW, layout.up() ? 0f : b - tW, b, layout.down() ? 1f : 1f - b + tW, 0.018f, trimColor, LightTexture.FULL_BRIGHT);
                if (!layout.right()) rect(buf, pose, 1f - b, layout.up() ? 0f : b - tW, 1f - b + tW, layout.down() ? 1f : 1f - b + tW, 0.018f, trimColor, LightTexture.FULL_BRIGHT);
                if (!layout.up())    rect(buf, pose, layout.left() ? 0f : b - tW, b - tW, layout.right() ? 1f : 1f - b + tW, b, 0.018f, trimColor, LightTexture.FULL_BRIGHT);
                if (!layout.down())  rect(buf, pose, layout.left() ? 0f : b - tW, 1f - b, layout.right() ? 1f : 1f - b + tW, 1f - b + tW, 0.018f, trimColor, LightTexture.FULL_BRIGHT);

                float xL = b + 0.03f, xR = W - b - 0.03f, yT = b + 0.03f, yB = H - b - 0.03f;
                float iW = xR - xL, iH = yB - yT;

                // 1. HEADER STRIP (Top 16%)
                float hEnd = yT + iH * 0.16f;
                clipped(buf, pose, xL, yT, xR, hEnd, u0, v0, u1, v1, 0.005f, 0x0d171f);
                int statusCol = f == null ? 0x556670 : tripped ? ((now & 4) != 0 ? 0xff1744 : 0x771122) : maint ? 0xffaa00 : brake ? 0x00d4ff : 0x00ff66;
                clipped(buf, pose, xL + 0.02f, yT + 0.02f, xL + 0.06f, hEnd - 0.02f, u0, v0, u1, v1, 0.012f, statusCol);

                float rpm = f != null ? f.rpm() : 0f;
                float targetRpm = f != null ? f.targetRpm() : 0f;
                boolean overspeed = f != null && targetRpm > 10f && rpm > targetRpm * 1.05f;
                float rpmPct = targetRpm > 1f ? Math.min(1f, rpm / targetRpm) : Math.min(1f, rpm / 1500f);
                // RPM progress bar across header bottom
                clipped(buf, pose, xL + 0.08f, hEnd - 0.05f, xR - 0.04f, hEnd - 0.015f, u0, v0, u1, v1, 0.008f, 0x18252e);
                int rpmBarCol = overspeed ? ((now & 2) != 0 ? 0xff1744 : 0xffaa00) : 0x00e5ff;
                clipped(buf, pose, xL + 0.08f, hEnd - 0.05f, xL + 0.08f + (xR - xL - 0.12f) * rpmPct, hEnd - 0.015f, u0, v0, u1, v1, 0.012f, rpmBarCol);
                if (f != null) {
                    drawNumber(buf, pose, Math.round(rpm), xR - iW * 0.25f, yT + 0.02f, iW * 0.20f, (hEnd - yT) * 0.55f, u0, v0, u1, v1, overspeed ? 0xff2a4b : 0x00ffd5);
                }

                // 2. CENTER SCHEMATIC (Middle 58%)
                float sTop = hEnd + 0.03f, sBot = yT + iH * 0.74f;
                float sH = sBot - sTop, midY = sTop + sH * 0.5f;

                // Pipes & animated steam flow pulses
                float pipeY0 = midY - sH * 0.04f, pipeY1 = midY + sH * 0.04f;
                clipped(buf, pose, xL + iW * 0.12f, pipeY0, xL + iW * 0.88f, pipeY1, u0, v0, u1, v1, 0.006f, 0x1d2b34);
                float flow = f != null ? Math.max(0f, Math.min(1f, f.steamFlow() / 100f)) : 0f;
                if (flow > 0.02f) {
                    float speed = 0.03f + flow * 0.14f;
                    float phase = ((now + partial) * speed) % 1f;
                    int pulseCol = flow > 0.75f ? 0x33f6ff : 0x00a8ff;
                    for (int p = 0; p < 8; p++) {
                        float tPos = (phase + p / 8f) % 1f;
                        float px = xL + iW * (0.13f + tPos * 0.72f);
                        clipped(buf, pose, px, pipeY0 + 0.005f, px + iW * 0.035f, pipeY1 - 0.005f, u0, v0, u1, v1, 0.011f, pulseCol);
                    }
                }

                // INLET TANK (Left)
                drawTank(buf, pose, xL + iW * 0.02f, sTop + sH * 0.10f, xL + iW * 0.12f, sBot - sH * 0.10f,
                    f != null ? f.inletMb() / f.inletCap() : 0f, 0x00a8ff, ventIn, u0, v0, u1, v1);

                // HP CASING + ANIMATED BLADES
                float hpL = xL + iW * 0.19f, hpR = xL + iW * 0.39f;
                int hpCol = f != null ? ThermalWall.colorFor(Math.round(f.steamFlow()), now) : 0x20303a;
                drawCasing(buf, pose, hpL, midY, hpR - hpL, sH * 0.56f, hpCol, rpm, now, partial, u0, v0, u1, v1);

                // CENTRAL SHAFT + COUPLING / BEARING
                float cL = xL + iW * 0.43f, cR = xL + iW * 0.52f;
                clipped(buf, pose, hpR, midY - sH * 0.05f, xL + iW * 0.56f, midY + sH * 0.05f, u0, v0, u1, v1, 0.009f, 0x62737d);
                int cplCol = maint && (now & 4) != 0 ? 0xffaa00 : brake ? 0xff2a4b : 0x3b4d56;
                clipped(buf, pose, cL, midY - sH * 0.16f, cR, midY + sH * 0.16f, u0, v0, u1, v1, 0.012f, cplCol);

                // LP CASING + ANIMATED BLADES (larger)
                float lpL = xL + iW * 0.56f, lpR = xL + iW * 0.81f;
                int lpCol = f != null ? ThermalWall.colorFor(Math.round(f.shaftLoad()), now) : 0x20303a;
                drawCasing(buf, pose, lpL, midY, lpR - lpL, sH * 0.78f, lpCol, rpm, now, partial, u0, v0, u1, v1);

                // EXHAUST TANK (Right)
                drawTank(buf, pose, xL + iW * 0.88f, sTop + sH * 0.10f, xR - iW * 0.02f, sBot - sH * 0.10f,
                    f != null ? f.exhaustMb() / f.exhaustCap() : 0f, 0x00ff88, ventEx, u0, v0, u1, v1);

                // 3. BOTTOM TELEMETRY STRIP (Bottom 23%)
                float bTop = sBot + 0.03f;
                float cardW = (iW - 0.06f) / 4f;
                // Card 1: POWER + 30-sample mini trend graph
                float c0x = xL;
                clipped(buf, pose, c0x, bTop, c0x + cardW, yB, u0, v0, u1, v1, 0.005f, 0x0d171f);
                if (cached != null && !cached.powerHistory.isEmpty()) {
                    float maxP = 1f;
                    for (float pv : cached.powerHistory) maxP = Math.max(maxP, pv);
                    int idx = 0, n = cached.powerHistory.size();
                    float gw = (cardW - 0.04f) / 30f;
                    for (float pv : cached.powerHistory) {
                        float barH = Math.max(0.01f, (pv / maxP) * (yB - bTop) * 0.45f);
                        float bx = c0x + 0.02f + (30 - n + idx) * gw;
                        clipped(buf, pose, bx, yB - 0.02f - barH, bx + gw * 0.8f, yB - 0.02f, u0, v0, u1, v1, 0.010f, 0x00ff66);
                        idx++;
                    }
                }
                if (f != null) {
                    drawNumber(buf, pose, Math.round(f.powerW() / 1000f), c0x + 0.02f, bTop + 0.02f, cardW - 0.04f, (yB - bTop) * 0.36f, u0, v0, u1, v1, 0x00ff88);
                }
                // Card 2: FLOW %
                drawBarCard(buf, pose, xL + cardW + 0.02f, bTop, cardW, yB - bTop, f != null ? f.steamFlow() : -1f, 0x00e5ff, u0, v0, u1, v1);
                // Card 3: LOAD %
                drawBarCard(buf, pose, xL + 2 * (cardW + 0.02f), bTop, cardW, yB - bTop, f != null ? f.shaftLoad() : -1f, 0xffaa00, u0, v0, u1, v1);
                // Card 4: VALVE OPENING %
                drawBarCard(buf, pose, xL + 3 * (cardW + 0.02f), bTop, cardW, yB - bTop, f != null ? f.opening() : -1f, 0xd946ff, u0, v0, u1, v1);
            } finally {
                pose.popPose();
            }
        }

        private static void drawTank(VertexConsumer buf, PoseStack pose, float x0, float y0, float x1, float y1,
                                     float fill, int col, boolean vent, float u0, float v0, float u1, float v1) {
            clipped(buf, pose, x0, y0, x1, y1, u0, v0, u1, v1, 0.007f, 0x16222a);
            float f = Math.max(0f, Math.min(1f, fill));
            if (f > 0.01f) {
                float fy = y1 - (y1 - y0 - 0.04f) * f - 0.02f;
                clipped(buf, pose, x0 + 0.02f, fy, x1 - 0.02f, y1 - 0.02f, u0, v0, u1, v1, 0.011f, col);
            }
            if (vent) {
                clipped(buf, pose, x0 + 0.01f, y0 - 0.05f, x1 - 0.01f, y0 - 0.01f, u0, v0, u1, v1, 0.013f, 0xffaa00);
            }
        }

        private static void drawCasing(VertexConsumer buf, PoseStack pose, float x0, float midY, float w, float h,
                                       int col, float rpm, long now, float partial, float u0, float v0, float u1, float v1) {
            float y0 = midY - h * 0.5f, y1 = midY + h * 0.5f;
            clipped(buf, pose, x0, y0, x0 + w, y1, u0, v0, u1, v1, 0.008f, 0x142028);
            clipped(buf, pose, x0 + 0.015f, y0 + 0.015f, x0 + w - 0.015f, y1 - 0.015f, u0, v0, u1, v1, 0.009f, col & 0x3f3f3f);
            float shift = rpm > 1f ? ((now + partial) * Math.min(0.4f, rpm / 1500f)) % 1f : 0f;
            int blades = 4;
            float bw = (w - 0.06f) / blades;
            for (int i = 0; i < blades; i++) {
                float bx = x0 + 0.03f + i * bw;
                float pulse = 0.5f + 0.5f * (float) Math.sin((shift + i * 0.25f) * Math.PI * 2.0);
                float bh = (h - 0.08f) * (0.45f + 0.5f * pulse);
                clipped(buf, pose, bx, midY - bh * 0.5f, bx + bw * 0.65f, midY + bh * 0.5f, u0, v0, u1, v1, 0.013f, col);
            }
        }

        private static void drawBarCard(VertexConsumer buf, PoseStack pose, float x, float y, float w, float h,
                                        float pct, int col, float u0, float v0, float u1, float v1) {
            clipped(buf, pose, x, y, x + w, y + h, u0, v0, u1, v1, 0.005f, 0x0d171f);
            float barY0 = y + h * 0.58f, barY1 = y + h - 0.03f;
            clipped(buf, pose, x + 0.03f, barY0, x + w - 0.03f, barY1, u0, v0, u1, v1, 0.008f, 0x18252e);
            if (pct >= 0f) {
                float f = Math.max(0f, Math.min(1f, pct / 100f));
                clipped(buf, pose, x + 0.03f, barY0, x + 0.03f + (w - 0.06f) * f, barY1, u0, v0, u1, v1, 0.012f, col);
                drawNumber(buf, pose, Math.round(pct), x + 0.03f, y + 0.02f, w - 0.06f, h * 0.44f, u0, v0, u1, v1, col);
            }
        }

        private static void drawNumber(VertexConsumer buf, PoseStack pose, int val, float x, float y, float w, float h,
                                       float u0, float v0, float u1, float v1, int ink) {
            String s = Integer.toString(Math.max(0, Math.min(99999, val)));
            int len = s.length();
            float unitsW = len * 3f + (len - 1);
            float px = Math.min(w / unitsW, h / 5f);
            float sx = x + (w - unitsW * px) * 0.5f;
            float sy = y + (h - 5f * px) * 0.5f;
            for (int d = 0; d < len; d++) {
                int mask = ThermalWall.DIGITS_3X5[s.charAt(d) - '0'];
                float dx = sx + d * 4f * px;
                for (int r = 0; r < 5; r++) {
                    for (int c = 0; c < 3; c++) {
                        if ((mask & (1 << (14 - (r * 3 + c)))) == 0) continue;
                        clipped(buf, pose, dx + c * px, sy + r * px, dx + (c + 1) * px, sy + (r + 1) * px, u0, v0, u1, v1, 0.016f, ink);
                    }
                }
            }
        }

        private static void clipped(VertexConsumer buf, PoseStack pose, float x0, float y0, float x1, float y1,
                                    float u0, float v0, float u1, float v1, float z, int rgb) {
            float cx0 = Math.max(u0, x0), cx1 = Math.min(u1, x1);
            float cy0 = Math.max(v0, y0), cy1 = Math.min(v1, y1);
            if (cx1 > cx0 && cy1 > cy0) {
                rect(buf, pose, cx0 - u0, cy0 - v0, cx1 - u0, cy1 - v0, z, rgb, LightTexture.FULL_BRIGHT);
            }
        }

        private static void rect(VertexConsumer v, PoseStack pose, float x0, float y0, float x1, float y1, float z, int rgb, int light) {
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
