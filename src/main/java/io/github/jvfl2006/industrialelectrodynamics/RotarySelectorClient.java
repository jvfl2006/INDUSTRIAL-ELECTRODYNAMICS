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
public final class RotarySelectorClient {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(RotarySelectorSwitch.TYPE.get(), ctx -> new Renderer());
    }

    static void open(RotarySelectorSwitch.OpenScreen msg) {
        if (Minecraft.getInstance().screen instanceof RotarySelectorScreen scr && scr.pos.equals(msg.pos())) {
            scr.updateInfo(msg);
        } else {
            Minecraft.getInstance().setScreen(new RotarySelectorScreen(msg));
        }
    }

    private static final class Renderer implements BlockEntityRenderer<RotarySelectorSwitch.Tile> {
        static final RenderType MAT_STEEL = RenderType.entityCutoutNoCull(new ResourceLocation("minecraft", "textures/block/polished_deepslate.png"));
        static final RenderType MAT_IRON = RenderType.entityCutoutNoCull(new ResourceLocation("minecraft", "textures/block/iron_block.png"));
        static final RenderType MAT_WHITE = RenderType.entityCutoutNoCull(new ResourceLocation("minecraft", "textures/block/white_concrete.png"));
        private final WeakHashMap<RotarySelectorSwitch.Tile, Float> animPos = new WeakHashMap<>();

        @Override public void render(RotarySelectorSwitch.Tile t, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            var level = t.getLevel();
            if (level == null) return;
            var face = t.getBlockState().getValue(BlockStateProperties.FACING);
            int accent = PanelLayout.ACCENTS[Math.max(0, Math.min(PanelLayout.ACCENTS.length - 1, t.colorIdx))];

            float target = (float) t.position;
            float prev = animPos.getOrDefault(t, target);
            float cur = prev + (target - prev) * Math.min(1f, 0.20f + partial * 0.14f);
            animPos.put(t, cur);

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
                var iron = buffers.getBuffer(MAT_IRON);
                box(iron, pose, 0.07f, 0.07f, 0.045f, 0.93f, 0.93f, 0.055f, 0x607d8b, light);
                for (float bx : new float[]{0.09f, 0.86f}) {
                    for (float by : new float[]{0.09f, 0.86f}) {
                        box(iron, pose, bx, by, 0.055f, bx + 0.05f, by + 0.05f, 0.072f, 0xcfd8dc, light);
                    }
                }

                // 5 Arc LED position markers (-70 .. +70 deg around center 0.5, 0.44)
                var white = buffers.getBuffer(MAT_WHITE);
                for (int i = 0; i < RotarySelectorSwitch.POSITIONS; i++) {
                    float deg = -70f + i * 35f;
                    double rad = Math.toRadians(deg);
                    float lx = 0.50f + (float) Math.sin(rad) * 0.30f;
                    float ly = 0.42f + (float) Math.cos(rad) * 0.30f;
                    boolean on = i == t.position;
                    box(white, pose, lx - 0.03f, ly - 0.03f, 0.055f, lx + 0.03f, ly + 0.03f, 0.085f,
                        on ? accent : 0x1e2a30, on ? LightTexture.FULL_BRIGHT : light);
                }

                // Stepped 3D Dial Base + Rotating Pointer Bar
                box(iron, pose, 0.33f, 0.25f, 0.055f, 0.67f, 0.59f, 0.095f, 0x455a64, light);
                pose.pushPose();
                pose.translate(0.50, 0.42, 0.095);
                float dialDeg = 70f - cur * 35f; // +70 left -> -70 right
                pose.mulPose(Axis.ZP.rotationDegrees(dialDeg));
                box(steel, pose, -0.10f, -0.10f, 0f, 0.10f, 0.10f, 0.06f, 0x37474f, light);
                box(white, pose, -0.03f, -0.08f, 0.06f, 0.03f, 0.14f, 0.12f, 0xe0f2f1, LightTexture.FULL_BRIGHT);
                box(white, pose, -0.015f, 0.08f, 0.12f, 0.015f, 0.16f, 0.14f, accent, LightTexture.FULL_BRIGHT);
                pose.popPose();

                // Active step readout at bottom
                String curLbl = t.labels[t.position];
                drawTag(buffers, pose, curLbl, 0.40f, 0.19f, accent);
            } finally {
                pose.popPose();
            }
        }

        private static void drawTag(MultiBufferSource buffers, PoseStack pose, String text, float x, float y, int color) {
            pose.pushPose();
            pose.translate(x, y, 0.06f);
            pose.scale(0.009f, -0.009f, 1f);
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
