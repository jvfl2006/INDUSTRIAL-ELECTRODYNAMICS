package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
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
public final class RbmkRodRotorClient {
    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(RbmkRodRotorBlock.TYPE.get(), ctx -> new Renderer());
    }

    static void openGrab(RbmkRodRotorBlock.OpenGrab msg) {
        Minecraft.getInstance().setScreen(new RbmkRodRotorGrabScreen(msg));
    }

    private static final RenderType MAT = RenderType.entityCutoutNoCull(new ResourceLocation("minecraft", "textures/block/white_concrete.png"));

    private static final class Renderer implements BlockEntityRenderer<RbmkRodRotorBlock.Tile> {
        @Override public int getViewDistance() { return 48; }

        @Override
        public void render(RbmkRodRotorBlock.Tile t, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            var level = t.getLevel();
            if (level == null) return;

            float targetAngle = 135f - (t.targetPct / 100f) * 270f;
            t.clientAngle += (targetAngle - t.clientAngle) * Math.min(1f, 0.35f + partial * 0.15f);
            if (Math.abs(targetAngle - t.clientAngle) < 0.2f) t.clientAngle = targetAngle;

            var face = t.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
            pose.pushPose();
            try {
                pose.translate(0.5, 0.5, 0.5);
                switch (face) {
                    case NORTH -> pose.mulPose(Axis.YP.rotationDegrees(180));
                    case EAST -> pose.mulPose(Axis.YP.rotationDegrees(90));
                    case WEST -> pose.mulPose(Axis.YP.rotationDegrees(-90));
                    default -> {}
                }
                pose.translate(-0.5, -0.5, 0.5);
                var buf = buffers.getBuffer(MAT);

                // Machined chamfered steel housing + 4 corner bolts
                box(buf, pose, 0.04f, 0.04f, 0.001f, 0.96f, 0.96f, 0.036f, 0x1e2830, light);
                box(buf, pose, 0.08f, 0.08f, 0.036f, 0.92f, 0.92f, 0.056f, 0x2c3942, light);
                for (float bx : new float[]{0.10f, 0.86f}) {
                    for (float by : new float[]{0.10f, 0.86f}) {
                        box(buf, pose, bx, by, 0.056f, bx + 0.04f, by + 0.04f, 0.070f, 0x90a4ae, light);
                    }
                }

                // Top Status Pilot LEDs (LINK | AUTH | SEL)
                boolean linked = t.consoleMasterPos != null;
                boolean authOk = !t.lockedBySecurity;
                boolean hasSel = t.selectedCount > 0;
                pilotLed(buf, pose, 0.30f, 0.86f, 0.056f, linked ? 0x00e5ff : 0x182830, linked, light);
                pilotLed(buf, pose, 0.50f, 0.86f, 0.056f, authOk ? 0x00e676 : 0xff1744, true, light);
                pilotLed(buf, pose, 0.70f, 0.86f, 0.056f, hasSel ? 0xffea00 : 0x332b0d, hasSel, light);

                // Dial Scale Plate + 11 radial ticks (-135 deg to +135 deg)
                box(buf, pose, 0.22f, 0.28f, 0.056f, 0.78f, 0.78f, 0.072f, 0x11171c, light);
                for (int i = 0; i <= 10; i++) {
                    double rad = Math.toRadians(225 - i * 27.0);
                    float cx = 0.50f + 0.23f * (float) Math.cos(rad);
                    float cy = 0.53f + 0.23f * (float) Math.sin(rad);
                    int tickCol = (i == 0 || i >= 9) ? 0xff1744 : 0xcfd8dc;
                    box(buf, pose, cx - 0.015f, cy - 0.015f, 0.072f, cx + 0.015f, cy + 0.015f, 0.080f, tickCol, LightTexture.FULL_BRIGHT);
                }

                // Rotating 3D Handwheel / Rotary Knob
                pose.pushPose();
                pose.translate(0.50, 0.53, 0.085);
                pose.mulPose(Axis.ZP.rotationDegrees(t.clientAngle));
                box(buf, pose, -0.13f, -0.13f, 0.0f, 0.13f, 0.13f, 0.065f, 0x455a64, LightTexture.FULL_BRIGHT);
                box(buf, pose, -0.05f, -0.05f, 0.065f, 0.05f, 0.05f, 0.105f, 0x90a4ae, LightTexture.FULL_BRIGHT);
                box(buf, pose, -0.022f, 0.02f, 0.065f, 0.022f, 0.18f, 0.095f, 0xeceff1, LightTexture.FULL_BRIGHT);
                box(buf, pose, -0.018f, 0.11f, 0.095f, 0.018f, 0.185f, 0.110f, 0x00e5ff, LightTexture.FULL_BRIGHT);
                pose.popPose();

                // Bottom Digital Readout Box
                box(buf, pose, 0.26f, 0.10f, 0.056f, 0.74f, 0.22f, 0.072f, 0x080d11, light);
                var font = Minecraft.getInstance().font;
                String txt = t.targetPct + "% [" + t.selectedCount + "]";
                int tw = Math.max(1, font.width(txt));
                float sc = Math.min(0.44f / tw, 0.09f / font.lineHeight);
                pose.pushPose();
                pose.translate(0.50f - (tw * sc) / 2f, 0.16f + (font.lineHeight * sc) / 2f, 0.076f);
                pose.scale(sc, -sc, sc);
                font.drawInBatch(txt, 0, 0, authOk ? 0xff00e5ff : 0xffff5252, false, pose.last().pose(), buffers,
                    net.minecraft.client.gui.Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
                pose.popPose();
            } finally {
                pose.popPose();
            }
        }
    }

    private static void pilotLed(VertexConsumer buf, PoseStack pose, float cx, float cy, float z, int rgb, boolean lit, int light) {
        box(buf, pose, cx - 0.032f, cy - 0.032f, z, cx + 0.032f, cy + 0.032f, z + 0.008f, 0x90a4ae, light);
        box(buf, pose, cx - 0.020f, cy - 0.020f, z + 0.008f, cx + 0.020f, cy + 0.020f, z + 0.016f, rgb, lit ? LightTexture.FULL_BRIGHT : light);
    }

    private static void box(VertexConsumer v, PoseStack pose, float x0, float y0, float z0, float x1, float y1, float z1, int rgb, int light) {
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
