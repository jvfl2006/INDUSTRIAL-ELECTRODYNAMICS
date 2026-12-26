package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import io.github.jvfl2006.industrialelectrodynamics.LeviathanMonitor.Widget;
import io.github.jvfl2006.industrialelectrodynamics.LeviathanMonitor.WidgetType;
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
        for (String m : new String[]{"rpm", "power_w", "opening", "steam_flow", "shaft_load"}) {
            var q = state.histories.computeIfAbsent(m, k -> new ArrayDeque<>(32));
            if (q.size() >= 30) q.removeFirst();
            q.addLast(packet.metric(m));
        }
    }

    static void openEditor(LeviathanMonitor.OpenEditor msg) {
        Minecraft.getInstance().setScreen(new LeviathanMonitorScreen(msg));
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

                // Dark OLED backing + exposed outer bezels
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
                    // Clipped card background in local block space
                    float cx0 = Math.max(0f, wx0 - u0), cy0 = Math.max(0f, wy0 - v0);
                    float cx1 = Math.min(1f, wx1 - u0), cy1 = Math.min(1f, wy1 - v0);
                    rect(buf, pose, cx0, cy0, cx1, cy1, 0.005f, 0x0e161d, LightTexture.FULL_BRIGHT);
                    rect(buf, pose, cx0, cy0, cx1, Math.min(cy1, cy0 + 0.012f), 0.007f, accent, LightTexture.FULL_BRIGHT);

                    switch (w.type) {
                        case SCHEMATIC -> renderSchematic(buf, pose, u0, v0, wx0, wy0, wx1, wy1, f, now, partial, accent);
                        case READOUT -> {
                            // Label & formatted value inside the tile that owns the widget center
                            float mx = (wx0 + wx1) * 0.5f, my = (wy0 + wy1) * 0.5f;
                            if (mx >= u0 && mx < u1 && my >= v0 && my < v1) {
                                float val = f != null ? f.metric(w.target) : 0f;
                                String txt = formatMetric(w.target, val);
                                drawText(font, buffers, pose, w.label, wx0 - u0 + 0.02f, wy0 - v0 + 0.02f, 0.011f, 0x90a4ae);
                                drawText(font, buffers, pose, txt, wx0 - u0 + 0.02f, (wy0 + wy1) * 0.5f - v0 - 0.01f, 0.014f, accent);
                            }
                        }
                        case GAUGE -> {
                            float val = f != null ? f.metric(w.target) : 0f;
                            float frac = w.max > w.min ? Math.max(0f, Math.min(1f, (val - w.min) / (w.max - w.min))) : 0f;
                            float gx0 = cx0 + 0.02f, gx1 = cx1 - 0.02f;
                            float gy0 = Math.min(cy1 - 0.02f, cy0 + (cy1 - cy0) * 0.58f), gy1 = cy1 - 0.02f;
                            if (gx1 > gx0 && gy1 > gy0) {
                                rect(buf, pose, gx0, gy0, gx1, gy1, 0.007f, 0x1a262f, LightTexture.FULL_BRIGHT);
                                float fx1 = wx0 + (wx1 - wx0) * frac - u0;
                                float cfx0 = Math.max(gx0, cx0 + 0.02f), cfx1 = Math.min(gx1, fx1);
                                if (cfx1 > cfx0) rect(buf, pose, cfx0, gy0, cfx1, gy1, 0.009f, accent, LightTexture.FULL_BRIGHT);
                            }
                            float mx = (wx0 + wx1) * 0.5f, my = (wy0 + wy1) * 0.5f;
                            if (mx >= u0 && mx < u1 && my >= v0 && my < v1) {
                                drawText(font, buffers, pose, w.label + ": " + formatMetric(w.target, val),
                                    wx0 - u0 + 0.02f, wy0 - v0 + 0.02f, 0.010f, 0xe0f2f1);
                            }
                        }
                        case GRAPH -> {
                            if (cached != null) {
                                var hist = cached.histories.get(w.target.toLowerCase(Locale.ROOT));
                                if (hist != null && hist.size() > 1) {
                                    int n = hist.size(), idx = 0;
                                    float spanX = wx1 - wx0 - 0.04f, spanY = wy1 - wy0 - 0.06f;
                                    for (float v : hist) {
                                        float frac = w.max > w.min ? Math.max(0.05f, Math.min(1f, (v - w.min) / (w.max - w.min))) : 0.1f;
                                        float bx0 = wx0 + 0.02f + (idx / (float) n) * spanX - u0;
                                        float bx1 = bx0 + Math.max(0.012f, spanX / (float) n * 0.75f);
                                        float by1 = wy1 - 0.02f - v0;
                                        float by0 = by1 - frac * spanY;
                                        if (bx1 > 0f && bx0 < 1f && by1 > 0f && by0 < 1f) {
                                            rect(buf, pose, Math.max(0f, bx0), Math.max(0f, by0), Math.min(1f, bx1), Math.min(1f, by1), 0.008f, accent, LightTexture.FULL_BRIGHT);
                                        }
                                        idx++;
                                    }
                                }
                            }
                            float mx = (wx0 + wx1) * 0.5f, my = (wy0 + wy1) * 0.5f;
                            if (mx >= u0 && mx < u1 && my >= v0 && my < v1) {
                                drawText(font, buffers, pose, w.label, wx0 - u0 + 0.02f, wy0 - v0 + 0.02f, 0.010f, 0x90a4ae);
                            }
                        }
                        case BUTTON -> {
                            // 3D Raised Relief Push Button with collar, LED ring, and depressing plunger!
                            boolean depressed = w.pressedUntil > now;
                            float mx = (wx0 + wx1) * 0.5f, my = (wy0 + wy1) * 0.5f;
                            if (mx >= u0 && mx < u1 && my >= v0 && my < v1) {
                                float lx = mx - u0, ly = my - v0;
                                float bw = Math.min(0.28f, (wx1 - wx0) * 0.36f);
                                float bh = Math.min(0.18f, (wy1 - wy0) * 0.34f);
                                // Metal bezel collar
                                box3d(buf, pose, lx - bw, ly - bh, 0.006f, lx + bw, ly + bh, 0.035f, 0x37474f, light);
                                // LED halo
                                box3d(buf, pose, lx - bw * 0.85f, ly - bh * 0.85f, 0.035f, lx + bw * 0.85f, ly + bh * 0.85f, 0.048f,
                                    depressed ? 0xffffff : accent, LightTexture.FULL_BRIGHT);
                                // Raised 3D plunger
                                float pz = depressed ? 0.055f : 0.095f;
                                box3d(buf, pose, lx - bw * 0.68f, ly - bh * 0.68f, 0.048f, lx + bw * 0.68f, ly + bh * 0.68f, pz,
                                    accent, depressed ? LightTexture.FULL_BRIGHT : light);
                                drawText(font, buffers, pose, w.label, wx0 - u0 + 0.02f, wy0 - v0 + 0.02f, 0.0095f, 0xe0f2f1);
                            }
                        }
                        case LEVER -> {
                            // 3D Raised Relief Selector Lever with rotating handle!
                            float mx = (wx0 + wx1) * 0.5f, my = (wy0 + wy1) * 0.5f;
                            if (mx >= u0 && mx < u1 && my >= v0 && my < v1) {
                                float lx = mx - u0, ly = my - v0;
                                box3d(buf, pose, lx - 0.08f, ly - 0.08f, 0.006f, lx + 0.08f, ly + 0.08f, 0.04f, 0x37474f, light);
                                // ON / OFF LEDs
                                box3d(buf, pose, lx - 0.07f, ly - 0.07f, 0.04f, lx - 0.02f, ly - 0.03f, 0.05f,
                                    !w.active ? 0xffaa00 : 0x221808, !w.active ? LightTexture.FULL_BRIGHT : light);
                                box3d(buf, pose, lx + 0.02f, ly - 0.07f, 0.04f, lx + 0.07f, ly - 0.03f, 0.05f,
                                    w.active ? 0x00ff66 : 0x0c2414, w.active ? LightTexture.FULL_BRIGHT : light);
                                pose.pushPose();
                                pose.translate(lx, ly + 0.02f, 0.04f);
                                pose.mulPose(Axis.ZP.rotationDegrees(w.active ? -32f : 32f));
                                box3d(buf, pose, -0.018f, -0.09f, 0f, 0.018f, 0.02f, 0.07f, 0xb0bec5, light);
                                box3d(buf, pose, -0.038f, -0.13f, 0.01f, 0.038f, -0.07f, 0.09f, accent, w.active ? LightTexture.FULL_BRIGHT : light);
                                pose.popPose();
                                drawText(font, buffers, pose, w.label, wx0 - u0 + 0.02f, wy0 - v0 + 0.02f, 0.0095f, 0xe0f2f1);
                            }
                        }
                    }
                }
            } finally {
                pose.popPose();
            }
        }

        private static void renderSchematic(VertexConsumer buf, PoseStack pose, float u0, float v0,
                                            float wx0, float wy0, float wx1, float wy1,
                                            LeviathanMonitor.LeviathanFrame f, long now, float partial, int accent) {
            float mx = (wx0 + wx1) * 0.5f, my = (wy0 + wy1) * 0.5f;
            if (mx < u0 || mx >= u1Clip(u0) || my < v0 || my >= u1Clip(v0)) return;
            float lx = mx - u0, ly = my - v0;
            float sx = Math.min(0.45f, (wx1 - wx0) * 0.44f);
            float sy = Math.min(0.20f, (wy1 - wy0) * 0.36f);
            float rpmFrac = f != null ? Math.min(1f, Math.max(0f, f.rpm() / 3600f)) : 0f;
            float phase = (now + partial) * (0.08f + rpmFrac * 0.5f);
            boolean tripped = f != null && (f.flags() & 1) != 0;
            int rotorCol = tripped ? 0xff1744 : accent;

            // Shaft + Coupling
            rect(buf, pose, lx - sx, ly - sy * 0.14f, lx + sx, ly + sy * 0.14f, 0.008f, 0x546e7a, LightTexture.FULL_BRIGHT);
            rect(buf, pose, lx - sx * 0.12f, ly - sy * 0.38f, lx + sx * 0.12f, ly + sy * 0.38f, 0.011f, 0xb0bec5, LightTexture.FULL_BRIGHT);
            // HP Rotor blades (left)
            for (int i = 0; i < 3; i++) {
                float bx = lx - sx * (0.72f - i * 0.18f);
                float h = sy * (0.55f + 0.18f * (float) Math.sin(phase + i));
                rect(buf, pose, bx - sx * 0.05f, ly - h, bx + sx * 0.05f, ly + h, 0.012f, rotorCol, LightTexture.FULL_BRIGHT);
            }
            // LP Rotor blades (right)
            for (int i = 0; i < 3; i++) {
                float bx = lx + sx * (0.36f + i * 0.18f);
                float h = sy * (0.70f + 0.20f * (float) Math.cos(phase + i));
                rect(buf, pose, bx - sx * 0.05f, ly - h, bx + sx * 0.05f, ly + h, 0.012f, rotorCol, LightTexture.FULL_BRIGHT);
            }
        }

        private static float u1Clip(float u0) { return u0 + 1f; }

        private static String formatMetric(String m, float v) {
            String k = m == null ? "" : m.toLowerCase(Locale.ROOT);
            if (k.contains("power")) return String.format(Locale.ROOT, "%.1f kW", v / 1000f);
            if (k.contains("rpm")) return String.format(Locale.ROOT, "%.0f RPM", v);
            if (k.contains("opening") || k.contains("load") || k.contains("flow")) return String.format(Locale.ROOT, "%.0f%%", v);
            if (k.contains("_mb")) return String.format(Locale.ROOT, "%.0f mB", v);
            if (k.equals("tripped") || k.equals("shaft_brake") || k.equals("maintenance")) return v >= 0.5f ? "ON" : "OFF";
            return String.format(Locale.ROOT, "%.1f", v);
        }

        private static void drawText(Font font, MultiBufferSource buffers, PoseStack pose, String text,
                                     float x, float y, float scale, int color) {
            pose.pushPose();
            pose.translate(x, y, 0.014f);
            pose.scale(scale, scale, 1f);
            font.drawInBatch(text, 0, 0, color, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
            pose.popPose();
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

        private static void box3d(VertexConsumer v, PoseStack pose, float x0, float y0, float z0, float x1, float y1, float z1, int rgb, int light) {
            int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
            var mat = pose.last().pose();
            var n = pose.last().normal();
            quad(v, mat, n, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b, light);
            quad(v, mat, n, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, r, g, b, light);
            quad(v, mat, n, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r, g, b, light);
            quad(v, mat, n, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r, g, b, light);
            quad(v, mat, n, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, r, g, b, light);
        }

        private static void quad(VertexConsumer v, org.joml.Matrix4f mat, org.joml.Matrix3f norm,
                                 float x0, float y0, float z0, float x1, float y1, float z1,
                                 float x2, float y2, float z2, float x3, float y3, float z3,
                                 int r, int g, int b, int light) {
            v.vertex(mat, x0, y0, z0).color(r, g, b, 255).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(norm, 0, 0, 1).endVertex();
            v.vertex(mat, x1, y1, z1).color(r, g, b, 255).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(norm, 0, 0, 1).endVertex();
            v.vertex(mat, x2, y2, z2).color(r, g, b, 255).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(norm, 0, 0, 1).endVertex();
            v.vertex(mat, x3, y3, z3).color(r, g, b, 255).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(norm, 0, 0, 1).endVertex();
        }
    }
}
