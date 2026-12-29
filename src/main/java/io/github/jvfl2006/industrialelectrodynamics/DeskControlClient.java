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
        static final RenderType MAT_STEEL = RenderType.entityCutoutNoCull(new ResourceLocation("minecraft", "textures/block/polished_deepslate.png"));
        static final RenderType MAT_IRON = RenderType.entityCutoutNoCull(new ResourceLocation("minecraft", "textures/block/iron_block.png"));
        static final RenderType MAT_WHITE = RenderType.entityCutoutNoCull(new ResourceLocation("minecraft", "textures/block/white_concrete.png"));
        private final WeakHashMap<DeskControlBlock.Tile, Float> animProgress = new WeakHashMap<>();

        @Override public void render(DeskControlBlock.Tile t, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            var level = t.getLevel();
            if (level == null) return;
            var face = t.getBlockState().getValue(BlockStateProperties.FACING);
            boolean lit = t.isLit();
            int accent = PanelLayout.ACCENTS[Math.max(0, Math.min(PanelLayout.ACCENTS.length - 1, t.colorIdx))];

            // Smooth client-side interpolation
            float target = lit ? 1f : 0f;
            float prev = animProgress.getOrDefault(t, target);
            float anim = prev + (target - prev) * Math.min(1f, 0.18f + partial * 0.12f);
            animProgress.put(t, anim);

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

                // Textured steel baseplate + metallic trim + 4 corner hex bolts
                var steel = buffers.getBuffer(MAT_STEEL);
                box(steel, pose, 0.04f, 0.04f, 0.001f, 0.96f, 0.96f, 0.045f, 0x90a4ae, light);
                var iron = buffers.getBuffer(MAT_IRON);
                box(iron, pose, 0.07f, 0.07f, 0.045f, 0.93f, 0.93f, 0.055f, 0x607d8b, light);
                for (float bx : new float[]{0.09f, 0.86f}) {
                    for (float by : new float[]{0.09f, 0.86f}) {
                        box(iron, pose, bx, by, 0.055f, bx + 0.05f, by + 0.05f, 0.075f, 0xcfd8dc, light);
                    }
                }

                var white = buffers.getBuffer(MAT_WHITE);
                if (t.isLever()) {
                    // Recessed vertical guide channel + metallic rail
                    box(white, pose, 0.43f, 0.16f, 0.055f, 0.57f, 0.70f, 0.068f, 0x10161a, light);
                    box(iron, pose, 0.40f, 0.15f, 0.055f, 0.43f, 0.71f, 0.075f, 0x90a4ae, light);
                    box(iron, pose, 0.57f, 0.15f, 0.055f, 0.60f, 0.71f, 0.075f, 0x90a4ae, light);

                    // Top OFF / ON indicator lenses with bezel
                    box(iron, pose, 0.16f, 0.74f, 0.055f, 0.38f, 0.86f, 0.075f, 0x455a64, light);
                    box(white, pose, 0.18f, 0.76f, 0.075f, 0.36f, 0.84f, 0.092f,
                        !lit ? 0xffaa00 : 0x261d0e, !lit ? LightTexture.FULL_BRIGHT : light);

                    box(iron, pose, 0.62f, 0.74f, 0.055f, 0.84f, 0.86f, 0.075f, 0x455a64, light);
                    box(white, pose, 0.64f, 0.76f, 0.075f, 0.82f, 0.84f, 0.092f,
                        lit ? accent : 0x102026, lit ? LightTexture.FULL_BRIGHT : light);

                    // Articulated pivot + stepped steel shaft + T-bar ergonomic grip
                    pose.pushPose();
                    pose.translate(0.50, 0.43, 0.075);
                    float pitch = -38f + anim * 76f; // swings smoothly from UP (-38) to DOWN (+38) or vice versa
                    pose.mulPose(Axis.XP.rotationDegrees(pitch));
                    // Pivot hub
                    box(iron, pose, -0.075f, -0.075f, -0.02f, 0.075f, 0.075f, 0.09f, 0xb0bec5, light);
                    // Stepped steel arm
                    box(iron, pose, -0.032f, -0.032f, 0.07f, 0.032f, 0.032f, 0.25f, 0xcfd8dc, light);
                    // T-bar handle + metallic end caps + colored illuminated center grip
                    box(iron, pose, -0.17f, -0.045f, 0.23f, 0.17f, 0.045f, 0.31f, 0x78909c, light);
                    box(white, pose, -0.12f, -0.052f, 0.225f, 0.12f, 0.052f, 0.32f, accent, lit ? LightTexture.FULL_BRIGHT : light);
                    pose.popPose();

                    drawTag(buffers, pose, "OFF", 0.21f, 0.91f, 0x90a4ae);
                    drawTag(buffers, pose, "ON", 0.68f, 0.91f, lit ? accent : 0x90a4ae);
                } else {
                    // Beveled 2-tier metallic collar + illuminated halo + smooth depressing plunger
                    box(iron, pose, 0.18f, 0.18f, 0.055f, 0.82f, 0.82f, 0.085f, 0x455a64, light);
                    box(steel, pose, 0.22f, 0.22f, 0.085f, 0.78f, 0.78f, 0.105f, 0x263238, light);
                    int ringCol = lit ? accent : (accent & 0x3f3f3f);
                    box(white, pose, 0.25f, 0.25f, 0.105f, 0.75f, 0.75f, 0.125f, ringCol, lit ? LightTexture.FULL_BRIGHT : light);
                    float depth = 0.225f - anim * 0.075f;
                    box(white, pose, 0.30f, 0.30f, 0.125f, 0.70f, 0.70f, depth, accent, lit ? LightTexture.FULL_BRIGHT : light);
                }
            } finally {
                pose.popPose();
            }
        }

        private static void drawTag(MultiBufferSource buffers, PoseStack pose, String text, float x, float y, int color) {
            pose.pushPose();
            pose.translate(x, y, 0.06f);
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
