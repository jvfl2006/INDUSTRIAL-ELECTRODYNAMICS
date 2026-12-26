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
public final class IndustrialSirenClient {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(IndustrialSiren.TYPE.get(), context -> new Renderer());
    }

    static void open(IndustrialSiren.OpenSiren msg) {
        if (Minecraft.getInstance().screen instanceof IndustrialSirenScreen scr && scr.pos.equals(msg.pos())) {
            scr.updateInfo(msg);
        } else {
            Minecraft.getInstance().setScreen(new IndustrialSirenScreen(msg));
        }
    }

    private static final class Renderer implements BlockEntityRenderer<IndustrialSiren.Tile> {
        static final RenderType MAT = RenderType.entityCutoutNoCull(new ResourceLocation("minecraft", "textures/block/white_concrete.png"));

        @Override public void render(IndustrialSiren.Tile t, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            var level = t.getLevel();
            if (level == null) return;
            long now = level.getGameTime();
            var face = t.getBlockState().getValue(BlockStateProperties.FACING);
            int accent = PanelLayout.ACCENTS[Math.max(0, Math.min(PanelLayout.ACCENTS.length - 1, t.colorIdx))];
            boolean flash = t.active && ((now & 4) != 0);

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

                // Heavy steel mounting base
                box(buf, pose, 0.14f, 0.14f, 0.001f, 0.86f, 0.86f, 0.08f, 0x263238, light);
                // Protective metal cage corners
                for (float cx : new float[]{0.22f, 0.72f}) {
                    for (float cy : new float[]{0.22f, 0.72f}) {
                        box(buf, pose, cx, cy, 0.08f, cx + 0.06f, cy + 0.06f, 0.36f, 0x546e7a, light);
                    }
                }
                // Glowing dome
                int domeCol = flash ? accent : (t.active ? (accent & 0x5f5f5f) : (accent & 0x2f2f2f));
                int domeLight = t.active ? LightTexture.FULL_BRIGHT : light;
                box(buf, pose, 0.28f, 0.28f, 0.08f, 0.72f, 0.72f, 0.32f, domeCol, domeLight);
                // Top cap
                box(buf, pose, 0.24f, 0.24f, 0.32f, 0.76f, 0.76f, 0.37f, 0x37474f, light);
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
