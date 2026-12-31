package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import io.github.jvfl2006.industrialelectrodynamics.LeviathanMonitor.Widget;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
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
        long clientTick = Long.MIN_VALUE;
        long lastHistoryTick = Long.MIN_VALUE;
        final Map<String, ArrayDeque<Float>> histories = new HashMap<>();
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
        var level = Minecraft.getInstance().level;
        state.clientTick = level != null ? level.getGameTime() : 0L;
        if (packet.tick() != state.lastHistoryTick) {
            state.lastHistoryTick = packet.tick();
            for (String m : new String[]{"rpm", "target_rpm", "power_w", "opening", "steam_flow", "shaft_load", "inlet_mb", "exhaust_mb"}) {
                var q = state.histories.computeIfAbsent(m, k -> new ArrayDeque<>(32));
                if (q.size() >= 30) q.removeFirst();
                q.addLast(packet.metric(m));
            }
        }
    }

    static void openEditor(LeviathanMonitor.OpenEditor msg) {
        Minecraft.getInstance().setScreen(new LeviathanMonitorScreen(msg));
    }

    private static final class Renderer implements BlockEntityRenderer<LeviathanMonitor.Tile> {
        static final RenderType MAT = RenderType.entityCutoutNoCull(new ResourceLocation("minecraft", "textures/block/white_concrete.png"));
        @Override public int getViewDistance() { return 48; }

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
            var f = (cached != null && cached.frame != null && (now - cached.clientTick <= 200 || now < cached.clientTick)) ? cached.frame : null;
            var ws = t.widgets.isEmpty() ? LeviathanMonitor.defaultWidgets() : t.widgets;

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

                // Dark OLED backing + exposed outer metallic bezels
                rect(buf, pose, 0f, 0f, 1f, 1f, 0.002f, 0x070c10, LightTexture.FULL_BRIGHT);
                if (!layout.left())  rect(buf, pose, 0f, 0f, b, 1f, 0.016f, 0x263238, light);
                if (!layout.right()) rect(buf, pose, 1f - b, 0f, 1f, 1f, 0.016f, 0x263238, light);
                if (!layout.up())    rect(buf, pose, 0f, 0f, 1f, b, 0.016f, 0x263238, light);
                if (!layout.down())  rect(buf, pose, 0f, 1f - b, 1f, 1f, 0.016f, 0x263238, light);

                boolean tripped = f != null && (f.flags() & 1) != 0;
                boolean maint = f != null && (f.flags() & 2) != 0;
                int trimColor = tripped && (now & 4) != 0 ? 0xff1744 : maint ? 0xffaa00 : 0x00d4ff;
                float tW = 0.012f;
                if (!layout.left())  rect(buf, pose, b - tW, layout.up() ? 0f : b - tW, b, layout.down() ? 1f : 1f - b + tW, 0.019f, trimColor, LightTexture.FULL_BRIGHT);
                if (!layout.right()) rect(buf, pose, 1f - b, layout.up() ? 0f : b - tW, 1f - b + tW, layout.down() ? 1f : 1f - b + tW, 0.019f, trimColor, LightTexture.FULL_BRIGHT);
                if (!layout.up())    rect(buf, pose, layout.left() ? 0f : b - tW, b - tW, layout.right() ? 1f : 1f - b + tW, b, 0.019f, trimColor, LightTexture.FULL_BRIGHT);
                if (!layout.down())  rect(buf, pose, layout.left() ? 0f : b - tW, 1f - b, layout.right() ? 1f : 1f - b + tW, 1f - b + tW, 0.019f, trimColor, LightTexture.FULL_BRIGHT);

                var font = Minecraft.getInstance().font;
                for (Widget w : ws) {
                    float wx0 = w.x * W, wy0 = w.y * H;
                    float wx1 = (w.x + w.w) * W, wy1 = (w.y + w.h) * H;
                    if (wx1 <= u0 || wx0 >= u1 || wy1 <= v0 || wy0 >= v1) continue;

                    int accent = PanelLayout.ACCENTS[Math.max(0, Math.min(PanelLayout.ACCENTS.length - 1, w.colorIdx))];
                    // Card background + top accent bar (clipped cleanly across multiblock tiles)
                    clippedRect(buf, pose, u0, v0, wx0, wy0, wx1, wy1, 0.004f, 0x0d151c, LightTexture.FULL_BRIGHT);
                    clippedRect(buf, pose, u0, v0, wx0, wy0, wx1, Math.min(wy1, wy0 + 0.015f), 0.006f, accent, LightTexture.FULL_BRIGHT);

                    switch (w.type) {
                        case STATUS -> {
                            float val = f != null ? f.metric(w.metric) : 0f;
                            boolean on = val >= 0.5f;
                            int ledCol = on ? accent : 0x1a262f;
                            float lx0 = wx0 + 0.03f, ly0 = wy0 + 0.035f;
                            float lx1 = Math.min(wx0 + 0.09f, wx1 - 0.02f), ly1 = wy1 - 0.025f;
                            clippedRect(buf, pose, u0, v0, lx0, ly0, lx1, ly1, 0.008f, ledCol, LightTexture.FULL_BRIGHT);
                            drawLabelAt(font, buffers, pose, u0, v0, wx0 + 0.11f, (wy0 + wy1) * 0.5f - 0.035f,
                                0.0085f, w.label, on ? 0xffffff : 0x78909c);
                        }
                        case SCHEMATIC -> renderSchematic(buf, font, buffers, pose, u0, v0, wx0, wy0, wx1, wy1, f, now, partial, accent);
                        case READOUT -> {
                            float val = f != null ? f.metric(w.metric) : 0f;
                            String txt = formatMetric(w.metric, val);
                            drawLabelAt(font, buffers, pose, u0, v0, wx0 + 0.03f, wy0 + 0.03f, 0.0085f, w.label, 0x90a4ae);
                            drawLabelAt(font, buffers, pose, u0, v0, wx0 + 0.03f, (wy0 + wy1) * 0.5f - 0.01f, 0.012f, txt, accent);
                        }
                        case GAUGE -> {
                            float val = f != null ? f.metric(w.metric) : 0f;
                            float frac = w.max > w.min ? Math.max(0f, Math.min(1f, (val - w.min) / (w.max - w.min))) : 0f;
                            float gx0 = wx0 + 0.03f, gx1 = wx1 - 0.03f;
                            float gy0 = wy0 + (wy1 - wy0) * 0.56f, gy1 = wy1 - 0.03f;
                            clippedRect(buf, pose, u0, v0, gx0, gy0, gx1, gy1, 0.007f, 0x1a262f, LightTexture.FULL_BRIGHT);
                            if (frac > 0.005f) {
                                clippedRect(buf, pose, u0, v0, gx0, gy0, gx0 + (gx1 - gx0) * frac, gy1, 0.009f, accent, LightTexture.FULL_BRIGHT);
                            }
                            drawLabelAt(font, buffers, pose, u0, v0, wx0 + 0.03f, wy0 + 0.03f,
                                0.0085f, w.label + ": " + formatMetric(w.metric, val), 0xe0f2f1);
                        }
                        case GRAPH -> {
                            float gx0 = wx0 + 0.03f, gx1 = wx1 - 0.03f;
                            float gy0 = wy0 + 0.08f, gy1 = wy1 - 0.03f;
                            clippedRect(buf, pose, u0, v0, gx0, gy0, gx1, gy1, 0.006f, 0x091015, LightTexture.FULL_BRIGHT);
                            if (cached != null) {
                                var hist = cached.histories.get(w.metric.toLowerCase(Locale.ROOT));
                                if (hist != null && hist.size() > 1) {
                                    int n = hist.size(), idx = 0;
                                    float spanX = gx1 - gx0, spanY = gy1 - gy0;
                                    for (float v : hist) {
                                        float frac = w.max > w.min ? Math.max(0.04f, Math.min(1f, (v - w.min) / (w.max - w.min))) : 0.08f;
                                        float bx0 = gx0 + (idx / (float) n) * spanX;
                                        float bx1 = bx0 + Math.max(0.015f, spanX / (float) n * 0.78f);
                                        float by0 = gy1 - frac * spanY;
                                        clippedRect(buf, pose, u0, v0, bx0, by0, bx1, gy1, 0.008f, accent, LightTexture.FULL_BRIGHT);
                                        idx++;
                                    }
                                }
                            }
                            float curVal = f != null ? f.metric(w.metric) : 0f;
                            drawLabelAt(font, buffers, pose, u0, v0, wx0 + 0.03f, wy0 + 0.025f,
                                0.0085f, w.label + " (" + formatMetric(w.metric, curVal) + ")", 0x90a4ae);
                        }
                    }
                }
            } finally {
                pose.popPose();
            }
        }

        /** Full-span animated Leviathan schematic across all multiblock tiles using global clipped coordinates. */
        private static void renderSchematic(VertexConsumer buf, Font font, MultiBufferSource buffers, PoseStack pose,
                                            float u0, float v0, float wx0, float wy0, float wx1, float wy1,
                                            LeviathanMonitor.LeviathanFrame f, long now, float partial, int accent) {
            float spanW = wx1 - wx0, spanH = wy1 - wy0;
            float cy = (wy0 + wy1) * 0.52f;
            float rpm = f != null ? f.rpm() : 0f;
            float openPct = f != null ? f.opening() : 0f;
            float steamPct = f != null ? f.steamFlow() : 0f;
            boolean tripped = f != null && (f.flags() & 1) != 0;
            boolean brake = f != null && (f.flags() & 4) != 0;
            boolean ventIn = f != null && (f.flags() & 8) != 0;
            boolean ventEx = f != null && (f.flags() & 16) != 0;

            float rpmFrac = Math.min(1f, Math.max(0f, rpm / 3600f));
            float phase = (now + partial) * (rpm > 1f ? (0.10f + rpmFrac * 0.65f) : 0f);
            int bladeCol = tripped ? 0xff1744 : rpm > 50f ? accent : 0x546e7a;
            int steamCol = steamPct > 5f ? 0x00e5ff : 0x1e333b;

            // Main Turbine Shaft spanning full width
            float shaftX0 = wx0 + spanW * 0.06f, shaftX1 = wx0 + spanW * 0.94f;
            clippedRect(buf, pose, u0, v0, shaftX0, cy - spanH * 0.05f, shaftX1, cy + spanH * 0.05f, 0.007f, 0x607d8b, LightTexture.FULL_BRIGHT);

            // Bearings (left & right)
            clippedRect(buf, pose, u0, v0, shaftX0, cy - spanH * 0.16f, shaftX0 + spanW * 0.03f, cy + spanH * 0.16f, 0.009f, 0x90a4ae, LightTexture.FULL_BRIGHT);
            clippedRect(buf, pose, u0, v0, shaftX1 - spanW * 0.03f, cy - spanH * 0.16f, shaftX1, cy + spanH * 0.16f, 0.009f, 0x90a4ae, LightTexture.FULL_BRIGHT);

            // HP Casing & 4 Animated Rotor Stages (left half: 12%..42%)
            float hpX0 = wx0 + spanW * 0.12f, hpX1 = wx0 + spanW * 0.42f;
            float hpY0 = cy - spanH * 0.28f, hpY1 = cy + spanH * 0.28f;
            clippedRect(buf, pose, u0, v0, hpX0, hpY0, hpX1, hpY1, 0.006f, 0x16242f, LightTexture.FULL_BRIGHT);
            for (int i = 0; i < 4; i++) {
                float rx = hpX0 + (hpX1 - hpX0) * (0.14f + i * 0.24f);
                float halfH = spanH * (0.14f + i * 0.025f) * (0.75f + 0.25f * (float) Math.sin(phase + i * 1.1f));
                clippedRect(buf, pose, u0, v0, rx - spanW * 0.018f, cy - halfH, rx + spanW * 0.018f, cy + halfH, 0.010f, bladeCol, LightTexture.FULL_BRIGHT);
            }

            // Inlet Pipe + Animated Steam Flow into HP Stage
            float inX = hpX0 + spanW * 0.05f;
            clippedRect(buf, pose, u0, v0, inX - spanW * 0.02f, wy0 + spanH * 0.08f, inX + spanW * 0.02f, hpY0, 0.008f, 0x263238, LightTexture.FULL_BRIGHT);
            if (openPct > 1f) {
                float flowOffset = ((now + partial) * 0.08f) % 1f;
                float fy = wy0 + spanH * 0.08f + (hpY0 - (wy0 + spanH * 0.08f)) * flowOffset;
                clippedRect(buf, pose, u0, v0, inX - spanW * 0.014f, fy, inX + spanW * 0.014f, Math.min(hpY0, fy + spanH * 0.08f), 0.011f, steamCol, LightTexture.FULL_BRIGHT);
            }
            if (ventIn) {
                clippedRect(buf, pose, u0, v0, inX - spanW * 0.03f, wy0 + spanH * 0.04f, inX + spanW * 0.03f, wy0 + spanH * 0.09f, 0.012f, 0x00e5ff, LightTexture.FULL_BRIGHT);
            }

            // Central Coupling (+ Brake Clamp indicator)
            float cplX = wx0 + spanW * 0.48f;
            int cplCol = brake ? 0xffaa00 : 0xb0bec5;
            clippedRect(buf, pose, u0, v0, cplX - spanW * 0.03f, cy - spanH * 0.14f, cplX + spanW * 0.03f, cy + spanH * 0.14f, 0.010f, cplCol, LightTexture.FULL_BRIGHT);

            // LP Casing & 5 Animated Rotor Stages (right half: 54%..90%)
            float lpX0 = wx0 + spanW * 0.54f, lpX1 = wx0 + spanW * 0.90f;
            float lpY0 = cy - spanH * 0.36f, lpY1 = cy + spanH * 0.36f;
            clippedRect(buf, pose, u0, v0, lpX0, lpY0, lpX1, lpY1, 0.006f, 0x16242f, LightTexture.FULL_BRIGHT);
            for (int i = 0; i < 5; i++) {
                float rx = lpX0 + (lpX1 - lpX0) * (0.10f + i * 0.20f);
                float halfH = spanH * (0.20f + i * 0.03f) * (0.75f + 0.25f * (float) Math.cos(phase + i * 0.9f));
                clippedRect(buf, pose, u0, v0, rx - spanW * 0.016f, cy - halfH, rx + spanW * 0.016f, cy + halfH, 0.010f, bladeCol, LightTexture.FULL_BRIGHT);
            }

            // 3 Exhaust Outlets under LP Stage
            for (int i = 0; i < 3; i++) {
                float ex = lpX0 + (lpX1 - lpX0) * (0.20f + i * 0.30f);
                clippedRect(buf, pose, u0, v0, ex - spanW * 0.02f, lpY1, ex + spanW * 0.02f, wy1 - spanH * 0.04f, 0.008f, steamCol, LightTexture.FULL_BRIGHT);
            }
            if (ventEx) {
                clippedRect(buf, pose, u0, v0, lpX0 + spanW * 0.14f, wy0 + spanH * 0.04f, lpX0 + spanW * 0.20f, wy0 + spanH * 0.10f, 0.012f, 0x00e5ff, LightTexture.FULL_BRIGHT);
            }

            // Labels placed across the schematic
            drawLabelAt(font, buffers, pose, u0, v0, wx0 + 0.04f, wy0 + 0.03f, 0.0085f,
                tripped ? "LEVIATHAN [TRIPPED]" : brake ? "LEVIATHAN [BRAKE]" : "LEVIATHAN TURBINE",
                tripped ? 0xff5252 : brake ? 0xffca28 : 0xe0f2f1);
            drawLabelAt(font, buffers, pose, u0, v0, hpX0 + 0.03f, hpY0 + 0.02f, 0.0075f, "HP STAGE", 0x90a4ae);
            drawLabelAt(font, buffers, pose, u0, v0, cplX - 0.06f, cy + spanH * 0.18f, 0.0070f, "CPL", 0xb0bec5);
            drawLabelAt(font, buffers, pose, u0, v0, lpX0 + 0.03f, lpY0 + 0.02f, 0.0075f, "LP STAGE", 0x90a4ae);
        }

        private static String formatMetric(String m, float v) {
            String k = m == null ? "" : m.toLowerCase(Locale.ROOT);
            if (k.contains("power")) {
                return Math.abs(v) >= 1_000_000f
                    ? String.format(Locale.ROOT, "%.2f MW", v / 1_000_000f)
                    : String.format(Locale.ROOT, "%.1f kW", v / 1000f);
            }
            if (k.contains("rpm")) return String.format(Locale.ROOT, "%.0f RPM", v);
            if (k.contains("opening") || k.contains("load") || k.contains("flow")) return String.format(Locale.ROOT, "%.0f%%", v);
            if (k.contains("_mb")) return String.format(Locale.ROOT, "%.0f mB", v);
            if (k.equals("tripped") || k.equals("shaft_brake") || k.equals("maintenance") || k.startsWith("vent_")) {
                return v >= 0.5f ? "ON" : "OFF";
            }
            return String.format(Locale.ROOT, "%.1f", v);
        }

        private static void drawLabelAt(Font font, MultiBufferSource buffers, PoseStack pose,
                                        float u0, float v0, float gx, float gy, float scale, String text, int color) {
            if (gx < u0 || gx >= u0 + 1f || gy < v0 || gy >= v0 + 1f) return;
            pose.pushPose();
            pose.translate(gx - u0, gy - v0, 0.015f);
            pose.scale(scale, scale, 1f);
            font.drawInBatch(text, 0, 0, color, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
            pose.popPose();
        }

        private static void clippedRect(VertexConsumer v, PoseStack pose, float u0, float v0,
                                        float gx0, float gy0, float gx1, float gy1, float z, int rgb, int light) {
            float lx0 = Math.max(0f, gx0 - u0), ly0 = Math.max(0f, gy0 - v0);
            float lx1 = Math.min(1f, gx1 - u0), ly1 = Math.min(1f, gy1 - v0);
            rect(v, pose, lx0, ly0, lx1, ly1, z, rgb, light);
        }

        private static void rect(VertexConsumer v, PoseStack pose, float x0, float y0, float x1, float y1, float z, int rgb, int light) {
            if (x1 <= x0 || y1 <= y0) return;
            int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
            var mat = pose.last().pose();
            var norm = pose.last().normal();
            v.vertex(mat, x0, y1, z).color(r, g, b, 255).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(norm, 0, 0, 1).endVertex();
            v.vertex(mat, x1, y1, z).color(r, g, b, 255).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(norm, 0, 0, 1).endVertex();
            v.vertex(mat, x1, y0, z).color(r, g, b, 255).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(norm, 0, 0, 1).endVertex();
            v.vertex(mat, x0, y0, z).color(r, g, b, 255).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(norm, 0, 0, 1).endVertex();
        }
    }
}
