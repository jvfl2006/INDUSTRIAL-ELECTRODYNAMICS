package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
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
public final class ControlRoomDecorClient {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(ControlRoomDecor.TYPE.get(), ctx -> new Renderer());
    }

    private static final class Renderer implements BlockEntityRenderer<ControlRoomDecor.Tile> {
        static final RenderType MAT = RenderType.entityCutoutNoCull(new ResourceLocation("minecraft", "textures/block/white_concrete.png"));

        @Override public void render(ControlRoomDecor.Tile t, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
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

                switch (t.kind()) {
                    case DESK -> {
                        // Industrial desk console body with recessed cable channel & corner bolts
                        box(buf, pose, 0.0f, 0.0f, -0.98f, 1.0f, 0.72f, -0.02f, 0x263238, light);
                        box(buf, pose, 0.0f, 0.72f, -1.0f, 1.0f, 0.86f, 0.0f, 0x37474f, light);
                        box(buf, pose, 0.05f, 0.86f, -0.90f, 0.95f, 0.90f, -0.10f, 0x1c2529, light);
                        box(buf, pose, 0.05f, 0.55f, -0.02f, 0.95f, 0.62f, 0.02f, 0xffb300, light);
                    }
                    case HAZARD -> {
                        // Yellow/black striped nuclear hazard warning plate
                        box(buf, pose, 0.06f, 0.06f, 0.001f, 0.94f, 0.94f, 0.04f, 0x1a1a1a, light);
                        for (int i = 0; i < 4; i++) {
                            float x0 = 0.10f + i * 0.21f;
                            box(buf, pose, x0, 0.78f, 0.04f, x0 + 0.12f, 0.90f, 0.06f, 0xffca28, LightTexture.FULL_BRIGHT);
                            box(buf, pose, x0, 0.10f, 0.04f, x0 + 0.12f, 0.22f, 0.06f, 0xffca28, LightTexture.FULL_BRIGHT);
                        }
                        // Center trefoil / radiation diamond emblem
                        box(buf, pose, 0.34f, 0.34f, 0.04f, 0.66f, 0.66f, 0.065f, 0xffca28, LightTexture.FULL_BRIGHT);
                        box(buf, pose, 0.44f, 0.44f, 0.065f, 0.56f, 0.56f, 0.08f, 0x111111, light);
                    }
                    case CONDUIT -> {
                        // Ceiling steel cable tray with 3 colored control cable bundles
                        box(buf, pose, 0.0f, 0.66f, -1.0f, 1.0f, 0.72f, 0.0f, 0x455a64, light);
                        box(buf, pose, 0.0f, 0.72f, -1.0f, 0.08f, 0.96f, 0.0f, 0x546e7a, light);
                        box(buf, pose, 0.92f, 0.72f, -1.0f, 1.0f, 0.96f, 0.0f, 0x546e7a, light);
                        box(buf, pose, 0.14f, 0.72f, -0.98f, 0.30f, 0.84f, -0.02f, 0xd32f2f, light);
                        box(buf, pose, 0.42f, 0.72f, -0.98f, 0.58f, 0.84f, -0.02f, 0xfbc02d, light);
                        box(buf, pose, 0.70f, 0.72f, -0.98f, 0.86f, 0.84f, -0.02f, 0x0288d1, light);
                    }
                }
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
