package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import java.util.*;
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

@Mod.EventBusSubscriber(modid = IndustrialElectrodynamics.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class RbmkRodConsoleClient {
    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(RbmkRodConsoleBlock.TYPE.get(), ctx -> new Renderer());
    }

    static void openScreen(RbmkRodConsoleBlock.OpenScreen msg) {
        Minecraft.getInstance().setScreen(new RbmkRodConsoleScreen(msg));
    }

    static final int[] HBM_ROD_COLORS = {0xff3d3d, 0xffd600, 0x00e676, 0x29b6f6, 0xd500f9};
    private static final RenderType MAT = RenderType.entityCutoutNoCull(new ResourceLocation("minecraft", "textures/block/white_concrete.png"));
    private record TextCmd(String text, float x, float y, float w, float h, float z, int rgb) {}

    private static final class Renderer implements BlockEntityRenderer<RbmkRodConsoleBlock.Tile> {
        private final List<TextCmd> texts = new ArrayList<>(64);
        @Override public int getViewDistance() { return 48; }
        @Override public boolean shouldRenderOffScreen(RbmkRodConsoleBlock.Tile t) { return true; }

        @Override
        public void render(RbmkRodConsoleBlock.Tile t, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            var level = t.getLevel();
            if (level == null) return;
            Direction face = t.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
            Map<ThermalWall.Cell, RbmkRodConsoleBlock.Tile> wall = RbmkRodConsoleBlock.collectWall(level, t.getBlockPos(), face);
            ThermalWall.Layout layout = ThermalWall.compute(wall.keySet(), new ThermalWall.Cell(0, 0));
            if (layout.localU() != 0 || layout.localV() != 0) return;

            float W = layout.width(), H = layout.height();
            pose.pushPose();
            try {
                pose.translate(0.5, 0.5, 0.5);
                switch (face) {
                    case NORTH -> pose.mulPose(Axis.YP.rotationDegrees(180));
                    case EAST -> pose.mulPose(Axis.YP.rotationDegrees(90));
                    case WEST -> pose.mulPose(Axis.YP.rotationDegrees(-90));
                    default -> {}
                }
                pose.translate(-0.5, -0.5, 0.502);
                pose.translate(0, -(H - 1f), 0);

                texts.clear();
                var buf = buffers.getBuffer(MAT);

                // Dark graphite chassis + machined outer bezel
                quad(buf, pose, 0, 0, 0.002f, W, H, 0x0b1015, light);
                quad(buf, pose, 0, H - 0.04f, 0.008f, W, H, 0x263238, light);
                quad(buf, pose, 0, 0, 0.008f, W, 0.04f, 0x263238, light);
                quad(buf, pose, 0, 0, 0.008f, 0.04f, H, 0x263238, light);
                quad(buf, pose, W - 0.04f, 0, 0.008f, W, H, 0x263238, light);

                // Top Header Bar (y: 0.90*H .. 0.98*H)
                quad(buf, pose, 0.04f * W, 0.90f * H, 0.010f, 0.96f * W, 0.975f * H, 0x131b22, light);
                int selCount = RbmkRodConsoleBlock.countSelected(t.selected);
                texts.add(new TextCmd("RBMK ROD SELECTOR  [SEL: " + selCount + "]", 0.06f * W, 0.91f * H, 0.66f * W, 0.055f * H, 0.016f, 0x00e5ff));
                int lockCol = t.lockedBySecurity ? 0xff1744 : 0x00e676;
                quad(buf, pose, 0.74f * W, 0.915f * H, 0.014f, 0.94f * W, 0.96f * H, lockCol, LightTexture.FULL_BRIGHT);
                texts.add(new TextCmd(t.lockedBySecurity ? "LOCKED" : "READY", 0.74f * W, 0.915f * H, 0.20f * W, 0.045f * H, 0.018f, 0x05080a));

                // 15x15 Matrix (y: 0.04*H .. 0.88*H) — Rods highlighted, non-rods minimized
                float gridH = 0.84f * H;
                float gridW = Math.min(0.92f * W, gridH);
                float leftX = 0.5f * W - gridW / 2f;
                float topY = 0.88f * H;
                float cw = gridW / 15f, ch = gridH / 15f;
                float pad = Math.min(cw, ch) * 0.07f;

                for (int r = 0; r < 15; r++) {
                    for (int c = 0; c < 15; c++) {
                        int idx = r * 15 + c;
                        float cx0 = leftX + c * cw + pad;
                        float cy0 = topY - (r + 1) * ch + pad;
                        float cx1 = leftX + (c + 1) * cw - pad;
                        float cy1 = topY - r * ch - pad;
                        byte type = t.colTypes[idx];
                        if (type == RbmkRodConsoleBlock.COL_EMPTY) {
                            continue;
                        }
                        if (type == RbmkRodConsoleBlock.COL_ROD) {
                            boolean sel = t.selected[idx] != 0;
                            int gCol = HBM_ROD_COLORS[Math.max(0, Math.min(4, t.rodColors[idx]))];
                            int frameCol = sel ? 0xffea00 : dimRgb(gCol, 0.55f);
                            quad(buf, pose, cx0, cy0, 0.010f, cx1, cy1, frameCol, LightTexture.FULL_BRIGHT);
                            float inset = Math.min(cw, ch) * (sel ? 0.13f : 0.08f);
                            float iy0 = cy0 + inset, iy1 = cy1 - inset;
                            quad(buf, pose, cx0 + inset, iy0, 0.013f, cx1 - inset, iy1, sel ? 0x221b00 : 0x0a0f14, LightTexture.FULL_BRIGHT);
                            float lvl = (t.colLevels[idx] & 0xFF) / 100f;
                            float minStrip = (iy1 - iy0) * 0.16f;
                            float fillY = iy0 + Math.max(minStrip, (iy1 - iy0) * lvl);
                            quad(buf, pose, cx0 + inset, iy0, 0.016f, cx1 - inset, fillY, gCol, LightTexture.FULL_BRIGHT);
                            if (sel) {
                                float pip = Math.min(cw, ch) * 0.16f;
                                quad(buf, pose, cx0, cy1 - pip, 0.018f, cx0 + pip, cy1, 0xfff59d, LightTexture.FULL_BRIGHT);
                                quad(buf, pose, cx1 - pip, cy1 - pip, 0.018f, cx1, cy1, 0xfff59d, LightTexture.FULL_BRIGHT);
                            }
                            if (W >= 2f) {
                                texts.add(new TextCmd(String.valueOf(t.colLevels[idx] & 0xFF), cx0, cy0, cx1 - cx0, cy1 - cy0, 0.020f, sel ? 0xfff59d : 0xffffff));
                            }
                        } else {
                            // Subtle minimized non-rod reference marker centered in cell
                            float mx0 = cx0 + (cx1 - cx0) * 0.30f, mx1 = cx1 - (cx1 - cx0) * 0.30f;
                            float my0 = cy0 + (cy1 - cy0) * 0.30f, my1 = cy1 - (cy1 - cy0) * 0.30f;
                            int refCol = switch (type) {
                                case RbmkRodConsoleBlock.COL_FUEL -> (t.colHeats[idx] & 0xFF) > 65 ? 0xb71c1c : ((t.colHeats[idx] & 0xFF) > 35 ? 0x7a3800 : 0x1b4d20);
                                case RbmkRodConsoleBlock.COL_BOILER -> 0x01436b;
                                default -> 0x1c2730;
                            };
                            quad(buf, pose, mx0, my0, 0.010f, mx1, my1, refCol, LightTexture.FULL_BRIGHT);
                        }
                    }
                }

                // Pass 2: batched text rendering
                var font = Minecraft.getInstance().font;
                for (int i = 0; i < texts.size(); i++) {
                    TextCmd tc = texts.get(i);
                    int tw = Math.max(1, font.width(tc.text));
                    float sc = Math.min(tc.w / tw, tc.h / font.lineHeight) * 0.85f;
                    pose.pushPose();
                    pose.translate(tc.x + (tc.w - tw * sc) / 2f, tc.y + tc.h - (tc.h - font.lineHeight * sc) / 2f, tc.z);
                    pose.scale(sc, -sc, sc);
                    font.drawInBatch(tc.text, 0, 0, 0xff000000 | tc.rgb, false, pose.last().pose(), buffers,
                        net.minecraft.client.gui.Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
                    pose.popPose();
                }
                texts.clear();
            } finally {
                pose.popPose();
            }
        }
    }

    private static int dimRgb(int rgb, float factor) {
        int r = Math.round(((rgb >> 16) & 255) * factor);
        int g = Math.round(((rgb >> 8) & 255) * factor);
        int b = Math.round((rgb & 255) * factor);
        return (r << 16) | (g << 8) | b;
    }

    private static void quad(VertexConsumer v, PoseStack pose, float x0, float y0, float z, float x1, float y1, int rgb, int light) {
        int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
        var mat = pose.last().pose();
        var n = pose.last().normal();
        v.vertex(mat, x0, y0, z).color(r, g, b, 255).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0, 0, 1).endVertex();
        v.vertex(mat, x1, y0, z).color(r, g, b, 255).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0, 0, 1).endVertex();
        v.vertex(mat, x1, y1, z).color(r, g, b, 255).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0, 0, 1).endVertex();
        v.vertex(mat, x0, y1, z).color(r, g, b, 255).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0, 0, 1).endVertex();
    }
}
