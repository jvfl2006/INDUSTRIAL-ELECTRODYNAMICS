package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import java.util.WeakHashMap;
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
public final class EmergencyScramClient {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(EmergencyScramButton.TYPE.get(), ctx -> new Renderer());
    }

    static void open(EmergencyScramButton.OpenScreen msg) {
        Minecraft.getInstance().setScreen(new EmergencyScramScreen(msg));
    }

    private static final class Renderer implements BlockEntityRenderer<EmergencyScramButton.Tile> {
        static final RenderType MAT_STEEL = RenderType.entityCutoutNoCull(new ResourceLocation("minecraft", "textures/block/polished_deepslate.png"));
        static final RenderType MAT_IRON = RenderType.entityCutoutNoCull(new ResourceLocation("minecraft", "textures/block/iron_block.png"));
        static final RenderType MAT_WHITE = RenderType.entityCutoutNoCull(new ResourceLocation("minecraft", "textures/block/white_concrete.png"));
        private final WeakHashMap<EmergencyScramButton.Tile, Float> anim = new WeakHashMap<>();

        @Override public void render(EmergencyScramButton.Tile t, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            var level = t.getLevel();
            if (level == null) return;
            long now = level.getGameTime();
            var face = t.getBlockState().getValue(BlockStateProperties.FACING);
            float target = t.latched ? 1f : 0f;
            float prev = anim.getOrDefault(t, target);
            float a = prev + (target - prev) * Math.min(1f, 0.22f + partial * 0.14f);
            anim.put(t, a);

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

                var steel = buffers.getBuffer(MAT_STEEL);
                box(steel, pose, 0.04f, 0.04f, 0.001f, 0.96f, 0.96f, 0.045f, 0x90a4ae, light);

                // Yellow/black hazard stripes around the perimeter
                var white = buffers.getBuffer(MAT_WHITE);
                for (int i = 0; i < 4; i++) {
                    float sx = 0.09f + i * 0.22f;
                    box(white, pose, sx, 0.08f, 0.045f, sx + 0.12f, 0.14f, 0.06f, 0xffca28, LightTexture.FULL_BRIGHT);
                    box(white, pose, sx, 0.86f, 0.045f, sx + 0.12f, 0.92f, 0.06f, 0xffca28, LightTexture.FULL_BRIGHT);
                }

                // Protective yellow collar + pulsing red ring when latched
                box(white, pose, 0.18f, 0.18f, 0.045f, 0.82f, 0.82f, 0.08f, 0xffb300, light);
                int haloCol = t.latched ? ((now & 4) != 0 ? 0xff1744 : 0x660011) : 0x330a0a;
                box(white, pose, 0.22f, 0.22f, 0.08f, 0.78f, 0.78f, 0.098f, haloCol, t.latched ? LightTexture.FULL_BRIGHT : light);

                // Metallic stem + layered 3D Mushroom Dome
                var iron = buffers.getBuffer(MAT_IRON);
                float baseZ = 0.17f - a * 0.055f;
                box(iron, pose, 0.41f, 0.41f, 0.095f, 0.59f, 0.59f, baseZ, 0xb0bec5, light);
                box(white, pose, 0.25f, 0.25f, baseZ, 0.75f, 0.75f, baseZ + 0.07f, 0xd50000, t.latched ? LightTexture.FULL_BRIGHT : light);
                box(white, pose, 0.30f, 0.30f, baseZ + 0.07f, 0.70f, 0.70f, baseZ + 0.12f, 0xff1744, t.latched ? LightTexture.FULL_BRIGHT : light);

                drawTag(buffers, pose, t.latched ? "SCRAM!" : "AZ-5", 0.39f, 0.84f, t.latched ? 0xff5252 : 0xffca28);
            } finally {
                pose.popPose();
            }
        }

        private static void drawTag(MultiBufferSource buffers, PoseStack pose, String text, float x, float y, int color) {
            pose.pushPose();
            pose.translate(x, y, 0.065f);
            pose.scale(0.008f, -0.008f, 1f);
            Minecraft.getInstance().font.drawInBatch(text, 0, 0, color, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
            pose.popPose();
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
