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
public final class ProtectionRelayClient {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(ProtectionRelay.TYPE.get(), context -> new Renderer());
    }

    static void open(ProtectionRelay.OpenRelay msg) {
        Minecraft.getInstance().setScreen(new ProtectionRelayScreen(msg));
    }

    static void caps(ProtectionRelay.DeviceCaps msg) {
        if (Minecraft.getInstance().screen instanceof ProtectionRelayScreen scr) {
            scr.receiveCaps(msg);
        }
    }

    private static final class Renderer implements BlockEntityRenderer<ProtectionRelay.Tile> {
        static final RenderType MAT = RenderType.entityCutoutNoCull(new ResourceLocation("minecraft", "textures/block/white_concrete.png"));

        @Override public void render(ProtectionRelay.Tile t, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            var level = t.getLevel();
            if (level == null) return;
            long now = level.getGameTime();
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

                // Steel rack faceplate
                box(buf, pose, 0.04f, 0.04f, 0.001f, 0.96f, 0.96f, 0.045f, 0x212c33, light);

                // 4 Rule status LEDs across top (R1..R4)
                for (int i = 0; i < ProtectionRelay.MAX_RULES; i++) {
                    float lx = 0.12f + i * 0.20f;
                    boolean tripRule = (t.trippedMask & (1 << i)) != 0;
                    boolean enabled = t.rules[i].enabled();
                    int col = tripRule ? ((now & 4) != 0 ? 0xff1744 : 0x550011)
                        : enabled ? 0x00ff66 : 0x1a262c;
                    int l = (tripRule || enabled) ? LightTexture.FULL_BRIGHT : light;
                    box(buf, pose, lx, 0.72f, 0.045f, lx + 0.14f, 0.84f, 0.075f, col, l);
                }

                // Central Status Beacon (TRIPPED flashing red / BYPASS amber / ARMED green / DISARMED dark)
                int beaconCol = t.tripped ? ((now & 4) != 0 ? 0xff1744 : 0x660011)
                    : t.bypassed ? 0xffaa00
                    : t.armed ? 0x00ff66 : 0x33444c;
                int beaconLight = (t.tripped || t.bypassed || t.armed) ? LightTexture.FULL_BRIGHT : light;
                box(buf, pose, 0.12f, 0.22f, 0.045f, 0.52f, 0.58f, 0.11f, 0x37474f, light);
                box(buf, pose, 0.16f, 0.26f, 0.11f, 0.48f, 0.54f, 0.14f, beaconCol, beaconLight);

                // Raised physical RESET button on right side
                box(buf, pose, 0.62f, 0.24f, 0.045f, 0.88f, 0.56f, 0.09f, 0x455a64, light);
                box(buf, pose, 0.66f, 0.28f, 0.09f, 0.84f, 0.52f, 0.16f, t.tripped ? 0x00e5ff : 0x607d8b, t.tripped ? LightTexture.FULL_BRIGHT : light);
            } finally {
                pose.popPose();
            }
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
