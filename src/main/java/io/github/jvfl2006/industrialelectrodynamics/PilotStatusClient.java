package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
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
public final class PilotStatusClient {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(PilotStatusBank.TYPE.get(), ctx -> new Renderer());
    }

    static void open(PilotStatusBank.OpenScreen msg) {
        Minecraft.getInstance().setScreen(new PilotStatusScreen(msg));
    }

    static void metrics(PilotStatusBank.DeviceMetrics msg) {
        if (Minecraft.getInstance().screen instanceof PilotStatusScreen scr) {
            scr.receiveMetrics(msg);
        }
    }

    private static final class Renderer implements BlockEntityRenderer<PilotStatusBank.Tile> {
        static final RenderType MAT_STEEL = RenderType.entityCutoutNoCull(new ResourceLocation("minecraft", "textures/block/polished_deepslate.png"));
        static final RenderType MAT_IRON = RenderType.entityCutoutNoCull(new ResourceLocation("minecraft", "textures/block/iron_block.png"));
        static final RenderType MAT_WHITE = RenderType.entityCutoutNoCull(new ResourceLocation("minecraft", "textures/block/white_concrete.png"));

        @Override public void render(PilotStatusBank.Tile t, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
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

                var steel = buffers.getBuffer(MAT_STEEL);
                box(steel, pose, 0.04f, 0.16f, 0.001f, 0.96f, 0.84f, 0.045f, 0x90a4ae, light);
                var iron = buffers.getBuffer(MAT_IRON);
                box(iron, pose, 0.06f, 0.18f, 0.045f, 0.94f, 0.82f, 0.055f, 0x607d8b, light);

                var white = buffers.getBuffer(MAT_WHITE);
                for (int i = 0; i < PilotStatusBank.LAMPS; i++) {
                    float lx = 0.17f + i * 0.22f;
                    float ly = 0.56f;
                    var lc = t.lamps[i];
                    int accent = PanelLayout.ACCENTS[Math.max(0, Math.min(PanelLayout.ACCENTS.length - 1, lc.colorIdx()))];
                    boolean active = (t.litMask & (1 << i)) != 0;
                    boolean lit = active && (!lc.blink() || (now & 4) != 0);

                    // Raised metallic socket + 2-tier 3D dome lens
                    box(iron, pose, lx - 0.08f, ly - 0.08f, 0.055f, lx + 0.08f, ly + 0.08f, 0.085f, 0x455a64, light);
                    int col = lit ? accent : (accent & 0x2a2a2a);
                    int lgt = lit ? LightTexture.FULL_BRIGHT : light;
                    box(white, pose, lx - 0.06f, ly - 0.06f, 0.085f, lx + 0.06f, ly + 0.06f, 0.135f, col, lgt);
                    box(white, pose, lx - 0.04f, ly - 0.04f, 0.135f, lx + 0.04f, ly + 0.04f, 0.160f, col, lgt);

                    String lbl = lc.label();
                    if (lbl.length() > 6) lbl = lbl.substring(0, 6);
                    drawTag(buffers, pose, lbl, lx - 0.07f, 0.34f, active ? accent : 0xb0bec5);
                }
            } finally {
                pose.popPose();
            }
        }

        private static void drawTag(MultiBufferSource buffers, PoseStack pose, String text, float x, float y, int color) {
            pose.pushPose();
            pose.translate(x, y, 0.06f);
            pose.scale(0.0062f, -0.0062f, 1f);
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
