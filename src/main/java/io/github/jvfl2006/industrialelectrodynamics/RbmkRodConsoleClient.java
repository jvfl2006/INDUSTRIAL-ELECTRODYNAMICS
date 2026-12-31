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

    private static final RenderType MAT = RenderType.entityCutoutNoCull(new ResourceLocation("minecraft", "textures/block/white_concrete.png"));
    private record TextCmd(String text, float x, float y, float w, float h, float z, int rgb) {}

    private static final class Renderer implements BlockEntityRenderer<RbmkRodConsoleBlock.Tile> {
        private final List<TextCmd> texts = new ArrayList<>(64);
        @Override public int getViewDistance() { return 48; }

        @Override
        public void render(RbmkRodConsoleBlock.Tile t, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            var level = t.getLevel();
            if (level == null) return;
            Direction face = t.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
            Map<ThermalWall.Cell, RbmkRodConsoleBlock.Tile> wall = RbmkRodConsoleBlock.collectWall(level, t.getBlockPos(), face);
            ThermalWall.Layout layout = ThermalWall.compute(wall.keySet(), new ThermalWall.Cell(0, 0));
            // Render entire multiblock console cleanly from the top-left master cell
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
                // Shift so (0,0) is bottom-left of full wall and (W, H) is top-right
                pose.translate(0, -(H - 1f), 0);

                texts.clear();
                var buf = buffers.getBuffer(MAT);

                // Dark graphite console chassis + machined outer bezel
                quad(buf, pose, 0, 0, 0.002f, W, H, 0x0b1015, light);
                quad(buf, pose, 0, H - 0.04f, 0.008f, W, H, 0x263238, light);
                quad(buf, pose, 0, 0, 0.008f, W, 0.04f, 0x263238, light);
                quad(buf, pose, 0, 0, 0.008f, 0.04f, H, 0x263238, light);
                quad(buf, pose, W - 0.04f, 0, 0.008f, W, H, 0x263238, light);

                // Top Header Bar (y: 0.90*H .. 0.98*H)
                quad(buf, pose, 0.04f * W, 0.90f * H, 0.010f, 0.96f * W, 0.975f * H, 0x131b22, light);
                String modeStr = switch (t.activeGroup) {
                    case 1 -> "GRP 1";
                    case 2 -> "GRP 2";
                    case 3 -> "GRP 3";
                    case 4 -> "GRP 4";
                    case 5 -> "SEL";
                    default -> "ALL";
                };
                texts.add(new TextCmd("RBMK ROD CONTROL [" + modeStr + "]", 0.06f * W, 0.91f * H, 0.65f * W, 0.055f * H, 0.016f, 0x00e5ff));
                int lockCol = t.lockedBySecurity ? 0xff1744 : 0x00e676;
                quad(buf, pose, 0.74f * W, 0.915f * H, 0.014f, 0.94f * W, 0.96f * H, lockCol, LightTexture.FULL_BRIGHT);
                texts.add(new TextCmd(t.lockedBySecurity ? "LOCKED" : "READY", 0.74f * W, 0.915f * H, 0.20f * W, 0.045f * H, 0.018f, 0x05080a));

                // 15x15 Reactor Matrix (y: 0.23*H .. 0.89*H)
                float gridH = 0.66f * H;
                float gridW = Math.min(0.92f * W, gridH);
                float leftX = 0.5f * W - gridW / 2f;
                float topY = 0.89f * H;
                float cw = gridW / 15f, ch = gridH / 15f;
                float pad = Math.min(cw, ch) * 0.08f;

                for (int r = 0; r < 15; r++) {
                    for (int c = 0; c < 15; c++) {
                        int idx = r * 15 + c;
                        float cx0 = leftX + c * cw + pad;
                        float cy0 = topY - (r + 1) * ch + pad;
                        float cx1 = leftX + (c + 1) * cw - pad;
                        float cy1 = topY - r * ch - pad;
                        byte type = t.colTypes[idx];
                        if (type == RbmkRodConsoleBlock.COL_EMPTY) {
                            quad(buf, pose, cx0, cy0, 0.008f, cx1, cy1, 0x0f161c, light);
                            continue;
                        }
                        if (type == RbmkRodConsoleBlock.COL_ROD) {
                            boolean inActive = t.activeGroup == 0
                                || (t.activeGroup >= 1 && t.activeGroup <= 4 && (t.groupMask[idx] & (1 << (t.activeGroup - 1))) != 0)
                                || (t.activeGroup == 5 && t.selected[idx] != 0);
                            boolean sel = t.selected[idx] != 0;
                            int frameCol = sel ? 0xffea00 : (inActive ? 0x00e5ff : 0x37474f);
                            quad(buf, pose, cx0, cy0, 0.010f, cx1, cy1, frameCol, sel || inActive ? LightTexture.FULL_BRIGHT : light);
                            float inset = Math.min(cw, ch) * 0.08f;
                            quad(buf, pose, cx0 + inset, cy0 + inset, 0.013f, cx1 - inset, cy1 - inset, 0x0a0f14, light);
                            float lvl = (t.colLevels[idx] & 0xFF) / 100f;
                            if (lvl > 0.005f) {
                                float fillY = (cy0 + inset) + ((cy1 - inset) - (cy0 + inset)) * lvl;
                                int barCol = t.scramActive ? 0xff1744 : (sel ? 0xffea00 : (inActive ? 0x00e676 : 0x0091ea));
                                quad(buf, pose, cx0 + inset, cy0 + inset, 0.016f, cx1 - inset, fillY, barCol, LightTexture.FULL_BRIGHT);
                            }
                            if (W >= 2f) {
                                texts.add(new TextCmd(String.valueOf(t.colLevels[idx] & 0xFF), cx0, cy0, cx1 - cx0, cy1 - cy0, 0.020f, 0xffffff));
                            }
                        } else if (type == RbmkRodConsoleBlock.COL_FUEL) {
                            int heat = t.colHeats[idx] & 0xFF;
                            int fCol = heat > 65 ? 0xd50000 : (heat > 35 ? 0xff9100 : 0x2e7d32);
                            quad(buf, pose, cx0, cy0, 0.011f, cx1, cy1, fCol, LightTexture.FULL_BRIGHT);
                        } else if (type == RbmkRodConsoleBlock.COL_BOILER) {
                            quad(buf, pose, cx0, cy0, 0.011f, cx1, cy1, 0x0277bd, LightTexture.FULL_BRIGHT);
                        } else {
                            quad(buf, pose, cx0, cy0, 0.010f, cx1, cy1, 0x37474f, light);
                        }
                    }
                }

                // Bottom 3D Control Dock (y: 0.04*H .. 0.19*H)
                String[] btns = {"<", ">", "0%", "25%", "50%", "75%", "100%", "-5%", "+5%", "AZ-5"};
                float[] x0s = {0.04f, 0.13f, 0.22f, 0.31f, 0.40f, 0.49f, 0.58f, 0.67f, 0.76f, 0.85f};
                float[] x1s = {0.12f, 0.21f, 0.30f, 0.39f, 0.48f, 0.57f, 0.66f, 0.75f, 0.84f, 0.96f};
                for (int i = 0; i < btns.length; i++) {
                    boolean isAz5 = i == 9;
                    int bg = isAz5 ? 0xc62828 : (i < 2 ? 0x263238 : 0x1a262f);
                    int trim = isAz5 ? 0xff5252 : 0x00acc1;
                    float bx0 = x0s[i] * W, bx1 = x1s[i] * W, by0 = 0.045f * H, by1 = 0.185f * H;
                    quad(buf, pose, bx0, by0, 0.012f, bx1, by1, bg, isAz5 ? LightTexture.FULL_BRIGHT : light);
                    quad(buf, pose, bx0, by1 - 0.012f * H, 0.015f, bx1, by1, trim, LightTexture.FULL_BRIGHT);
                    texts.add(new TextCmd(btns[i], bx0, by0, bx1 - bx0, by1 - by0, 0.018f, isAz5 ? 0xffffff : 0xeceff1));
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
