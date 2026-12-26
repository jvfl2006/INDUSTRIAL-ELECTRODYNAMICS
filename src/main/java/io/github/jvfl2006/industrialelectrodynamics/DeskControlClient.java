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
public final class DeskControlClient {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(DeskControlBlock.TYPE.get(), context -> new Renderer());
    }

    static void open(DeskControlBlock.OpenScreen msg) {
        if (Minecraft.getInstance().screen instanceof DeskControlScreen scr && scr.pos.equals(msg.pos())) {
            scr.updateInfo(msg);
        } else {
            Minecraft.getInstance().setScreen(new DeskControlScreen(msg));
        }
    }

    private static final class Renderer implements BlockEntityRenderer<DeskControlBlock.Tile> {
        static final RenderType MAT = RenderType.entityCutoutNoCull(new ResourceLocation("minecraft", "textures/block/white_concrete.png"));

        @Override public void render(DeskControlBlock.Tile t, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            var level = t.getLevel();
            if (level == null) return;
            var face = t.getBlockState().getValue(BlockStateProperties.FACING);
            boolean lit = t.isLit();
            int accent = PanelLayout.ACCENTS[Math.max(0, Math.min(PanelLayout.ACCENTS.length - 1, t.colorIdx))];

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

                // Base metal faceplate + 4 corner bolts
                box(buf, pose, 0.06f, 0.06f, 0.001f, 0.94f, 0.94f, 0.04f, 0x263238, light);
                for (float bx : new float[]{0.11f, 0.84f}) {
                    for (float by : new float[]{0.11f, 0.84f}) {
                        box(buf, pose, bx, by, 0.04f, bx + 0.05f, by + 0.05f, 0.06f, 0x78909c, light);
                    }
                }

                if (t.isLever()) {
                    // Dual status LEDs at top: left = OFF (amber), right = ON (accent)
                    box(buf, pose, 0.22f, 0.72f, 0.04f, 0.36f, 0.82f, 0.065f, !lit ? 0xffaa00 : 0x2a2010, !lit ? LightTexture.FULL_BRIGHT : light);
                    box(buf, pose, 0.64f, 0.72f, 0.04f, 0.78f, 0.82f, 0.065f, lit ? accent : 0x162228, lit ? LightTexture.FULL_BRIGHT : light);

                    // Pivot housing
                    box(buf, pose, 0.36f, 0.26f, 0.04f, 0.64f, 0.54f, 0.09f, 0x37474f, light);

                    // Rotating 3D handle
                    pose.pushPose();
                    pose.translate(0.5, 0.40, 0.07);
                    pose.mulPose(Axis.ZP.rotationDegrees(lit ? -35f : 35f));
                    // Steel shaft
                    box(buf, pose, -0.035f, -0.03f, 0.0f, 0.035f, 0.24f, 0.08f, 0xb0bec5, light);
                    // Colored grip knob
                    box(buf, pose, -0.075f, 0.18f, -0.02f, 0.075f, 0.30f, 0.12f, accent, lit ? LightTexture.FULL_BRIGHT : light);
                    pose.popPose();
                } else {
                    // Protective yellow/dark industrial collar
                    box(buf, pose, 0.22f, 0.22f, 0.04f, 0.78f, 0.78f, 0.085f, 0x37474f, light);
                    // Illuminated LED ring around plunger
                    int ringCol = lit ? accent : (accent & 0x3f3f3f);
                    int ringLight = lit ? LightTexture.FULL_BRIGHT : light;
                    box(buf, pose, 0.26f, 0.26f, 0.085f, 0.74f, 0.74f, 0.105f, ringCol, ringLight);
                    // 3D plunger that physically depresses when pressed
                    float depth = lit ? 0.12f : 0.20f;
                    box(buf, pose, 0.32f, 0.32f, 0.085f, 0.68f, 0.68f, depth, accent, lit ? LightTexture.FULL_BRIGHT : light);
                }
            } finally {
                pose.popPose();
            }
        }

        private static void box(VertexConsumer v, PoseStack pose, float x0, float y0, float z0, float x1, float y1, float z1, int rgb, int light) {
            int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
            var mat = pose.last().pose();
            var n = pose.last().normal();
            // Front (+Z)
            quad(v, mat, n, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b, light);
            // Top (+Y)
            quad(v, mat, n, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, r, g, b, light);
            // Bottom (-Y)
            quad(v, mat, n, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r, g, b, light);
            // Left (-X)
            quad(v, mat, n, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r, g, b, light);
            // Right (+X)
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
