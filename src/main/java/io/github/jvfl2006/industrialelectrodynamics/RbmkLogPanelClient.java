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
public final class RbmkLogPanelClient {
    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(RbmkLogPanelBlock.TYPE.get(), ctx -> new Renderer());
    }

    private static final RenderType MAT = RenderType.entityCutoutNoCull(new ResourceLocation("minecraft", "textures/block/white_concrete.png"));
    private record TextCmd(String text, float x, float y, float w, float h, float z, int rgb, boolean center) {}

    private static final class Renderer implements BlockEntityRenderer<RbmkLogPanelBlock.Tile> {
        private final List<TextCmd> texts = new ArrayList<>(48);
        @Override public int getViewDistance() { return 48; }
        @Override public boolean shouldRenderOffScreen(RbmkLogPanelBlock.Tile t) { return true; }

        @Override
        public void render(RbmkLogPanelBlock.Tile t, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            var level = t.getLevel();
            if (level == null) return;
            Direction face = t.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
            Map<ThermalWall.Cell, RbmkLogPanelBlock.Tile> wall = RbmkLogPanelBlock.collectWall(level, t.getBlockPos(), face);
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

                // CRT dark phosphor chassis + bezel
                quad(buf, pose, 0, 0, 0.002f, W, H, 0x050b0e, light);
                quad(buf, pose, 0, H - 0.035f, 0.008f, W, H, 0x263238, light);
                quad(buf, pose, 0, 0, 0.008f, W, 0.035f, 0x263238, light);
                quad(buf, pose, 0, 0, 0.008f, 0.035f, H, 0x263238, light);
                quad(buf, pose, W - 0.035f, 0, 0.008f, W, H, 0x263238, light);

                // Header bar + clickable filter/pause/clear buttons
                quad(buf, pose, 0.03f * W, 0.86f * H, 0.010f, 0.97f * W, 0.96f * H, 0x0d181e, light);
                texts.add(new TextCmd("RBMK EVENT LOG", 0.05f * W, 0.87f * H, 0.50f * W, 0.08f * H, 0.015f, 0x00e5ff, false));

                quad(buf, pose, 0.58f * W, 0.87f * H, 0.012f, 0.73f * W, 0.95f * H, t.filterWarnCrit ? 0xff8f00 : 0x1a2c35, LightTexture.FULL_BRIGHT);
                texts.add(new TextCmd(t.filterWarnCrit ? "WARN+" : "ALL", 0.58f * W, 0.87f * H, 0.15f * W, 0.08f * H, 0.016f, 0xffffff, true));

                quad(buf, pose, 0.74f * W, 0.87f * H, 0.012f, 0.86f * W, 0.95f * H, t.paused ? 0xc62828 : 0x00695c, LightTexture.FULL_BRIGHT);
                texts.add(new TextCmd(t.paused ? "PAUSE" : "LIVE", 0.74f * W, 0.87f * H, 0.12f * W, 0.08f * H, 0.016f, 0xffffff, true));

                quad(buf, pose, 0.87f * W, 0.87f * H, 0.012f, 0.96f * W, 0.95f * H, 0x263238, light);
                texts.add(new TextCmd("CLR", 0.87f * W, 0.87f * H, 0.09f * W, 0.08f * H, 0.016f, 0xeceff1, true));

                // Visible log lines (newest at bottom)
                List<RbmkLogPanelBlock.LogEntry> visible = new ArrayList<>();
                for (RbmkLogPanelBlock.LogEntry e : t.logs) {
                    if (!t.filterWarnCrit || e.level() > 0) visible.add(e);
                }
                int maxLines = Math.max(6, Math.min(20, (int) (H * 7)));
                int start = Math.max(0, visible.size() - maxLines);
                float areaTop = 0.83f * H, areaBot = 0.05f * H;
                float lineH = (areaTop - areaBot) / maxLines;
                for (int i = start; i < visible.size(); i++) {
                    RbmkLogPanelBlock.LogEntry e = visible.get(i);
                    int row = i - start;
                    float y0 = areaTop - (row + 1) * lineH;
                    int col = e.level() == 2 ? 0xff1744 : (e.level() == 1 ? 0xffab00 : 0x00e676);
                    if (e.level() == 2) {
                        quad(buf, pose, 0.04f * W, y0, 0.008f, 0.96f * W, y0 + lineH * 0.92f, 0x2a080c, light);
                    }
                    texts.add(new TextCmd(e.text(), 0.05f * W, y0, 0.90f * W, lineH * 0.90f, 0.015f, col, false));
                }

                // Pass 2: batched text rendering
                var font = Minecraft.getInstance().font;
                for (int i = 0; i < texts.size(); i++) {
                    TextCmd tc = texts.get(i);
                    int tw = Math.max(1, font.width(tc.text));
                    float sc = Math.min(tc.w / tw, tc.h / font.lineHeight) * 0.85f;
                    float tx = tc.center ? (tc.x + (tc.w - tw * sc) / 2f) : tc.x;
                    pose.pushPose();
                    pose.translate(tx, tc.y + tc.h - (tc.h - font.lineHeight * sc) / 2f, tc.z);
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
