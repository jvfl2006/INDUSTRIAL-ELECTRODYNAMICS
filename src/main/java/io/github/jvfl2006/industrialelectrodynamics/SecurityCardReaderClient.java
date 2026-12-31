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
public final class SecurityCardReaderClient {
    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(SecurityCardReaderBlock.TYPE.get(), ctx -> new Renderer());
    }

    static void openScreen(SecurityCardReaderBlock.OpenScreen msg) {
        Minecraft.getInstance().setScreen(new SecurityCardReaderScreen(msg));
    }

    private static final RenderType MAT = RenderType.entityCutoutNoCull(new ResourceLocation("minecraft", "textures/block/white_concrete.png"));

    private static final class Renderer implements BlockEntityRenderer<SecurityCardReaderBlock.Tile> {
        @Override public int getViewDistance() { return 48; }

        @Override
        public void render(SecurityCardReaderBlock.Tile t, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            var level = t.getLevel();
            if (level == null) return;
            long now = level.getGameTime();
            boolean rejected = t.rejectUntil > now;
            boolean hasCard = t.clientHasCard;
            float target = hasCard ? 1f : 0f;
            t.clientAnim += (target - t.clientAnim) * Math.min(1f, 0.22f + partial * 0.1f);
            if (Math.abs(target - t.clientAnim) < 0.005f) t.clientAnim = target;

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

                // Machined chamfered housing + 4 corner hex bolts
                box(buf, pose, 0.14f, 0.08f, 0.001f, 0.86f, 0.92f, 0.045f, 0x161d22, light);
                box(buf, pose, 0.17f, 0.11f, 0.045f, 0.83f, 0.89f, 0.075f, 0x222c33, light);
                for (float bx : new float[]{0.19f, 0.77f}) {
                    for (float by : new float[]{0.13f, 0.83f}) {
                        box(buf, pose, bx, by, 0.075f, bx + 0.04f, by + 0.04f, 0.090f, 0x78909c, light);
                    }
                }

                // Top status annunciator: 3 small chrome-ringed pilot LEDs (CARD | 2FA | AUTH)
                box(buf, pose, 0.24f, 0.73f, 0.075f, 0.76f, 0.84f, 0.090f, 0x12181c, light);
                boolean authOk = hasCard && (t.mode == KeypadSecurity.MODE_SUBSTITUTE || t.clientPartnerUnlocked);
                int cardLed = rejected ? 0xff1744 : (hasCard ? 0x00e5ff : 0x1e2c33);
                int twoFaLed = t.mode == KeypadSecurity.MODE_COMPLEMENT_2FA
                    ? (t.clientPartnerUnlocked ? 0x00e676 : ((now & 8) != 0 ? 0xffab00 : 0x442b00))
                    : 0x1e2c33;
                int authLed = rejected ? 0xff1744 : (authOk ? 0x00e676 : 0xb71c1c);
                pilotLed(buf, pose, 0.34f, 0.785f, 0.090f, cardLed, hasCard || rejected, light);
                pilotLed(buf, pose, 0.50f, 0.785f, 0.090f, twoFaLed, t.mode == KeypadSecurity.MODE_COMPLEMENT_2FA, light);
                pilotLed(buf, pose, 0.66f, 0.785f, 0.090f, authLed, true, light);

                // Vertical card reader slot bezel + illuminated entry guide
                box(buf, pose, 0.30f, 0.20f, 0.075f, 0.70f, 0.66f, 0.115f, 0x37474f, light);
                box(buf, pose, 0.45f, 0.24f, 0.115f, 0.55f, 0.62f, 0.125f, 0x0c1114, light);
                int guideCol = rejected ? 0xff1744 : (authOk ? 0x00e676 : 0x00e5ff);
                box(buf, pose, 0.42f, 0.24f, 0.116f, 0.44f, 0.62f, 0.128f, guideCol, LightTexture.FULL_BRIGHT);
                box(buf, pose, 0.56f, 0.24f, 0.116f, 0.58f, 0.62f, 0.128f, guideCol, LightTexture.FULL_BRIGHT);

                // Animated 3D Security Keycard sliding into the slot
                if (t.clientAnim > 0.01f) {
                    float zSlide = 0.27f - t.clientAnim * 0.155f; // slides inward from z=0.27 to z=0.115
                    box(buf, pose, 0.482f, 0.27f, zSlide, 0.518f, 0.59f, zSlide + 0.16f, 0xeceff1, light);
                    // Gold EMV chip & cyan security band on card edge
                    box(buf, pose, 0.480f, 0.42f, zSlide + 0.04f, 0.520f, 0.49f, zSlide + 0.10f, 0xffca28, light);
                    box(buf, pose, 0.480f, 0.28f, zSlide + 0.145f, 0.520f, 0.58f, zSlide + 0.162f, authOk ? 0x00e676 : 0x00e5ff, LightTexture.FULL_BRIGHT);
                }
            } finally {
                pose.popPose();
            }
        }
    }

    private static void pilotLed(VertexConsumer buf, PoseStack pose, float cx, float cy, float z, int rgb, boolean lit, int light) {
        box(buf, pose, cx - 0.036f, cy - 0.036f, z, cx + 0.036f, cy + 0.036f, z + 0.008f, 0x90a4ae, light);
        box(buf, pose, cx - 0.024f, cy - 0.024f, z + 0.008f, cx + 0.024f, cy + 0.024f, z + 0.018f, rgb, lit ? LightTexture.FULL_BRIGHT : light);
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
