package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = IndustrialElectrodynamics.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SignalLampClient {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(SignalLampBlock.TYPE.get(), Renderer::new);
    }

    static void open(SignalLampBlock.OpenScreen msg) {
        Minecraft.getInstance().setScreen(new SignalLampScreen(msg));
    }

    static void info(SignalLampBlock.DeviceInfo msg) {
        if (Minecraft.getInstance().screen instanceof SignalLampScreen scr && scr.pos.equals(msg.pos())) {
            scr.receiveInfo(msg);
        }
    }

    private static final class Renderer implements BlockEntityRenderer<SignalLampBlock.Tile> {
        static final RenderType MAT = RenderType.entityCutoutNoCull(new ResourceLocation("minecraft", "textures/block/white_concrete.png"));
        private final Font font;

        Renderer(BlockEntityRendererProvider.Context ctx) {
            this.font = ctx.getFont();
        }

        @Override public void render(SignalLampBlock.Tile t, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            var level = t.getLevel();
            if (level == null) return;
            long now = level.getGameTime();
            float time = now + partial;
            var face = t.getBlockState().getValue(BlockStateProperties.FACING);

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
                pose.translate(-0.5, -0.5, 0.5);
                var buf = buffers.getBuffer(MAT);

                // Base industrial bezel & 4 corner hex bolts
                box(buf, pose, 0.08f, 0.08f, 0.001f, 0.92f, 0.92f, 0.065f, 0x1e272c, light);
                box(buf, pose, 0.12f, 0.12f, 0.065f, 0.88f, 0.88f, 0.095f, 0x2b363d, light);
                for (float bx : new float[]{0.14f, 0.82f}) {
                    for (float by : new float[]{0.14f, 0.82f}) {
                        box(buf, pose, bx, by, 0.095f, bx + 0.04f, by + 0.04f, 0.12f, 0x90a4ae, light);
                    }
                }

                // Raised-relief central indicator lamp (shifts slightly up if mini buttons are enabled)
                float cy = t.buttonCount > 0 ? 0.60f : 0.52f;
                float rOuter = t.buttonCount > 0 ? 0.22f : 0.26f;

                // Stepped machined reflector collar
                box(buf, pose, 0.5f - rOuter - 0.03f, cy - rOuter - 0.03f, 0.095f,
                    0.5f + rOuter + 0.03f, cy + rOuter + 0.03f, 0.14f, 0x455a64, light);
                box(buf, pose, 0.5f - rOuter, cy - rOuter, 0.14f,
                    0.5f + rOuter, cy + rOuter, 0.175f, 0xb0bec5, light);

                // Compute animation intensity (0..1)
                int baseRgb = SignalLampBlock.COLORS[Math.floorMod(t.colorIdx, SignalLampBlock.COLORS.length)];
                float intensity = 0.0f;
                if (t.lit) {
                    intensity = switch (t.animMode) {
                        case 1 -> 0.45f + 0.55f * (0.5f + 0.5f * (float) Math.sin(time * 0.22)); // PULSE
                        case 2 -> ((now / 12) % 2 == 0) ? 1.0f : 0.15f; // BLINK SLOW
                        case 3 -> ((now / 5) % 2 == 0) ? 1.0f : 0.12f; // BLINK FAST
                        case 4 -> { // STROBE double-flash
                            long m = now % 24;
                            yield (m < 3 || (m >= 6 && m < 9)) ? 1.0f : 0.10f;
                        }
                        default -> 1.0f; // SOLID
                    };
                }

                int rimCol = t.lit ? scaleColor(baseRgb, 0.25f + 0.65f * intensity) : scaleColor(baseRgb, 0.16f);
                int coreCol = t.lit ? scaleColor(baseRgb, 0.45f + 0.55f * intensity) : scaleColor(baseRgb, 0.22f);
                int tipCol = t.lit && intensity > 0.5f ? blendWhite(coreCol, 0.45f * intensity) : coreCol;
                int lampLight = (t.lit && intensity > 0.2f) ? LightTexture.FULL_BRIGHT : light;

                // 3-step domed 3D crystal lens
                float r1 = rOuter * 0.86f, r2 = rOuter * 0.68f, r3 = rOuter * 0.42f;
                box(buf, pose, 0.5f - r1, cy - r1, 0.175f, 0.5f + r1, cy + r1, 0.215f, rimCol, lampLight);
                box(buf, pose, 0.5f - r2, cy - r2, 0.215f, 0.5f + r2, cy + r2, 0.255f, coreCol, lampLight);
                box(buf, pose, 0.5f - r3, cy - r3, 0.255f, 0.5f + r3, cy + r3, 0.285f, tipCol, lampLight);

                // Optional 1-4 integrated mini 3D push-buttons along the lower bezel
                if (t.buttonCount > 0) {
                    float span = 0.72f;
                    float slotW = span / t.buttonCount;
                    float btnW = Math.min(0.14f, slotW * 0.78f);
                    for (int i = 0; i < t.buttonCount; i++) {
                        var mb = t.buttons[i];
                        float cx = 0.14f + slotW * (i + 0.5f);
                        boolean pressed = t.pressedUntil[i] > now;
                        float depth = pressed ? 0.115f : 0.155f;
                        int bCol = SignalLampBlock.COLORS[Math.floorMod(mb.colorIdx(), SignalLampBlock.COLORS.length)];
                        if (!pressed) bCol = scaleColor(bCol, 0.80f);
                        box(buf, pose, cx - btnW * 0.5f - 0.012f, 0.16f, 0.095f,
                            cx + btnW * 0.5f + 0.012f, 0.30f, 0.11f, 0x11171b, light);
                        box(buf, pose, cx - btnW * 0.5f, 0.172f, 0.11f,
                            cx + btnW * 0.5f, 0.288f, depth, bCol, pressed ? LightTexture.FULL_BRIGHT : light);
                    }
                }

                // Crisp label above the lamp
                if (t.label != null && !t.label.isEmpty()) {
                    float ly = t.buttonCount > 0 ? 0.86f : 0.84f;
                    drawCenteredText(pose, buffers, t.label, 0.5f, ly, 0.10f, 0.0058f, t.lit ? 0xffffff : 0xb0bec5);
                }
                if (t.buttonCount > 0) {
                    float span = 0.72f;
                    float slotW = span / t.buttonCount;
                    for (int i = 0; i < t.buttonCount; i++) {
                        var mb = t.buttons[i];
                        if (mb.label() != null && !mb.label().isEmpty()) {
                            float cx = 0.14f + slotW * (i + 0.5f);
                            boolean pressed = t.pressedUntil[i] > now;
                            drawCenteredText(pose, buffers, mb.label(), cx, 0.23f, (pressed ? 0.118f : 0.158f), 0.0038f, 0xf5f7fa);
                        }
                    }
                }
            } finally {
                pose.popPose();
            }
        }

        private void drawCenteredText(PoseStack pose, MultiBufferSource buffers, String text,
                                      float cx, float cy, float cz, float scale, int rgb) {
            pose.pushPose();
            pose.translate(cx, cy, cz);
            pose.scale(scale, -scale, scale);
            int w = font.width(text);
            font.drawInBatch(text, -w * 0.5f, -4f, rgb, false, pose.last().pose(), buffers,
                Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
            pose.popPose();
        }

        private static int scaleColor(int rgb, float f) {
            int r = Math.min(255, Math.max(0, Math.round(((rgb >> 16) & 255) * f)));
            int g = Math.min(255, Math.max(0, Math.round(((rgb >> 8) & 255) * f)));
            int b = Math.min(255, Math.max(0, Math.round((rgb & 255) * f)));
            return (r << 16) | (g << 8) | b;
        }

        private static int blendWhite(int rgb, float f) {
            int r = Math.min(255, Math.round(((rgb >> 16) & 255) * (1 - f) + 255 * f));
            int g = Math.min(255, Math.round(((rgb >> 8) & 255) * (1 - f) + 255 * f));
            int b = Math.min(255, Math.round((rgb & 255) * (1 - f) + 255 * f));
            return (r << 16) | (g << 8) | b;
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
}
