package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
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
public final class IndustrialKeypadClient {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(IndustrialKeypad.TYPE.get(), ctx -> new Renderer());
    }

    static void open(IndustrialKeypad.OpenScreen msg) {
        if (Minecraft.getInstance().screen instanceof IndustrialKeypadScreen scr && scr.pos.equals(msg.pos())) {
            scr.updateInfo(msg);
        } else {
            Minecraft.getInstance().setScreen(new IndustrialKeypadScreen(msg));
        }
    }

    private static final class Renderer implements BlockEntityRenderer<IndustrialKeypad.Tile> {
        static final RenderType MAT = RenderType.entityCutoutNoCull(new ResourceLocation("minecraft", "textures/block/white_concrete.png"));

        @Override public void render(IndustrialKeypad.Tile t, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            var level = t.getLevel();
            if (level == null) return;
            long now = level.getGameTime();
            var face = t.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
            Direction left = face.getCounterClockWise(), right = face.getClockWise();
            boolean joinLeft = level.getBlockState(t.getBlockPos().relative(left)).is(IndustrialKeypad.BLOCK.get())
                && level.getBlockState(t.getBlockPos().relative(left)).getValue(BlockStateProperties.HORIZONTAL_FACING) == face;
            boolean joinRight = level.getBlockState(t.getBlockPos().relative(right)).is(IndustrialKeypad.BLOCK.get())
                && level.getBlockState(t.getBlockPos().relative(right)).getValue(BlockStateProperties.HORIZONTAL_FACING) == face;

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

                // Seamless multiblock faceplate (extends to edges when joined)
                float xMin = joinLeft ? 0.0f : 0.04f;
                float xMax = joinRight ? 1.0f : 0.96f;
                box(buf, pose, xMin, 0.04f, 0.001f, xMax, 0.96f, 0.045f, 0x1e272c, light);

                // Top 7-segment style FULL_BRIGHT LED display
                boolean activeStatus = t.statusUntil > now;
                int dispCol = (activeStatus && t.statusMode == 1) ? 0x00ff66
                    : (activeStatus && t.statusMode == 2) ? 0xff1744
                    : !t.buffer.isEmpty() ? 0x00e5ff : 0x14333b;
                int dispLight = (activeStatus || !t.buffer.isEmpty()) ? LightTexture.FULL_BRIGHT : light;
                box(buf, pose, xMin + 0.04f, 0.76f, 0.045f, xMax - 0.04f, 0.91f, 0.075f, 0x0f1418, light);
                box(buf, pose, xMin + 0.07f, 0.79f, 0.075f, xMax - 0.07f, 0.88f, 0.095f, dispCol, dispLight);

                // 3x4 Physical 3D Key Matrix
                int[] keys = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 0, 11};
                for (int row = 0; row < 4; row++) {
                    for (int col = 0; col < 3; col++) {
                        int k = keys[row * 3 + col];
                        float kx0 = 0.14f + col * 0.25f;
                        float ky0 = 0.56f - row * 0.16f;
                        boolean depressed = (t.keyUntil > now && t.lastKey == k);
                        float depth = depressed ? 0.065f : 0.115f;
                        int kCol = (k == 10) ? 0xc62828 : (k == 11) ? 0x2e7d32 : 0x455a64;
                        int kLight = depressed ? LightTexture.FULL_BRIGHT : light;
                        box(buf, pose, kx0, ky0, 0.045f, kx0 + 0.20f, ky0 + 0.12f, depth, kCol, kLight);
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
