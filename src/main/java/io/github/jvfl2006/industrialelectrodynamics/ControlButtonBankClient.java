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
public final class ControlButtonBankClient {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(ControlButtonBank.TYPE.get(), ctx -> new Renderer());
    }

    static void open(ControlButtonBank.OpenScreen msg) {
        Minecraft.getInstance().setScreen(new ControlButtonBankScreen(msg));
    }

    static void actions(ControlButtonBank.DeviceActions msg) {
        if (Minecraft.getInstance().screen instanceof ControlButtonBankScreen scr) {
            scr.receiveActions(msg);
        }
    }

    private static final class Renderer implements BlockEntityRenderer<ControlButtonBank.Tile> {
        static final RenderType MAT_STEEL = RenderType.entityCutoutNoCull(new ResourceLocation("minecraft", "textures/block/polished_deepslate.png"));
        static final RenderType MAT_IRON = RenderType.entityCutoutNoCull(new ResourceLocation("minecraft", "textures/block/iron_block.png"));
        static final RenderType MAT_WHITE = RenderType.entityCutoutNoCull(new ResourceLocation("minecraft", "textures/block/white_concrete.png"));
        private final WeakHashMap<ControlButtonBank.Tile, float[]> anims = new WeakHashMap<>();

        @Override public void render(ControlButtonBank.Tile t, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            var level = t.getLevel();
            if (level == null) return;
            long now = level.getGameTime();
            var face = t.getBlockState().getValue(BlockStateProperties.FACING);
            float[] a = anims.computeIfAbsent(t, k -> new float[ControlButtonBank.SLOTS]);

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
                box(steel, pose, 0.03f, 0.03f, 0.001f, 0.97f, 0.97f, 0.045f, 0x90a4ae, light);
                var iron = buffers.getBuffer(MAT_IRON);
                box(iron, pose, 0.06f, 0.06f, 0.045f, 0.94f, 0.94f, 0.055f, 0x607d8b, light);
                for (float bx : new float[]{0.08f, 0.87f}) {
                    for (float by : new float[]{0.08f, 0.87f}) {
                        box(iron, pose, bx, by, 0.055f, bx + 0.05f, by + 0.05f, 0.072f, 0xcfd8dc, light);
                    }
                }

                var white = buffers.getBuffer(MAT_WHITE);
                for (int i = 0; i < ControlButtonBank.SLOTS; i++) {
                    int col = i % 2, row = i / 2;
                    float cx = 0.28f + col * 0.44f;
                    float cy = 0.70f - row * 0.44f;
                    var sc = t.slots[i];
                    int accent = PanelLayout.ACCENTS[Math.max(0, Math.min(PanelLayout.ACCENTS.length - 1, sc.colorIdx()))];
                    boolean pressed = t.pressedUntil[i] > now;
                    float target = pressed ? 1f : 0f;
                    a[i] = a[i] + (target - a[i]) * Math.min(1f, 0.25f + partial * 0.15f);

                    // 3D beveled collar
                    box(iron, pose, cx - 0.15f, cy - 0.13f, 0.055f, cx + 0.15f, cy + 0.13f, 0.085f, 0x455a64, light);
                    // FULL_BRIGHT LED halo
                    int ringCol = pressed ? 0xffffff : (sc.device().isEmpty() ? (accent & 0x3f3f3f) : accent);
                    box(white, pose, cx - 0.13f, cy - 0.11f, 0.085f, cx + 0.13f, cy + 0.11f, 0.105f, ringCol, LightTexture.FULL_BRIGHT);
                    // Raised 3D plunger with smooth depression
                    float pz = 0.185f - a[i] * 0.06f;
                    box(white, pose, cx - 0.10f, cy - 0.08f, 0.105f, cx + 0.10f, cy + 0.08f, pz,
                        accent, pressed ? LightTexture.FULL_BRIGHT : light);

                    // Nameplate label above each button
                    String lbl = sc.label();
                    if (lbl.length() > 8) lbl = lbl.substring(0, 8);
                    drawTag(buffers, pose, lbl, cx - 0.14f, cy + 0.185f, 0xe0f2f1);
                }
            } finally {
                pose.popPose();
            }
        }

        private static void drawTag(MultiBufferSource buffers, PoseStack pose, String text, float x, float y, int color) {
            pose.pushPose();
            pose.translate(x, y, 0.06f);
            pose.scale(0.0068f, -0.0068f, 1f);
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
