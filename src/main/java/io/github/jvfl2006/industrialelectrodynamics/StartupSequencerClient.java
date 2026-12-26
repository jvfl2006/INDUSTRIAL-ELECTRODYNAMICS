package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import io.github.jvfl2006.industrialelectrodynamics.StartupSequencerLogic.StageState;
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
public final class StartupSequencerClient {
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(StartupSequencer.MASTER_TYPE.get(), ctx -> new MasterRenderer());
        e.registerBlockEntityRenderer(StartupSequencer.STAGE_TYPE.get(), ctx -> new StageRenderer());
    }

    static void openMaster(StartupSequencer.OpenMaster msg) {
        Minecraft.getInstance().setScreen(new StartupSequencerMasterScreen(msg));
    }

    static void openStage(StartupSequencer.OpenStage msg) {
        Minecraft.getInstance().setScreen(new StartupSequencerStageScreen(msg));
    }

    static void stageCaps(StartupSequencer.StageDeviceCaps msg) {
        if (Minecraft.getInstance().screen instanceof StartupSequencerStageScreen scr) {
            scr.receiveCaps(msg);
        }
    }

    private static final RenderType MAT = RenderType.entityCutoutNoCull(new ResourceLocation("minecraft", "textures/block/white_concrete.png"));

    private static void applyFacing(PoseStack pose, net.minecraft.core.Direction face) {
        pose.translate(0.5, 0.5, 0.5);
        switch (face) {
            case NORTH -> pose.mulPose(Axis.YP.rotationDegrees(180));
            case EAST -> pose.mulPose(Axis.YP.rotationDegrees(90));
            case WEST -> pose.mulPose(Axis.YP.rotationDegrees(-90));
            default -> {}
        }
        pose.translate(-0.5, -0.5, 0.5);
    }

    private static final class MasterRenderer implements BlockEntityRenderer<StartupSequencer.MasterTile> {
        @Override public void render(StartupSequencer.MasterTile t, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            var level = t.getLevel();
            if (level == null) return;
            long now = level.getGameTime();
            boolean lampTest = t.lampTestUntil > now;
            var face = t.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);

            pose.pushPose();
            try {
                applyFacing(pose, face);
                var buf = buffers.getBuffer(MAT);

                // Heavy industrial steel faceplate + 4 corner bolts
                box(buf, pose, 0.03f, 0.03f, 0.001f, 0.97f, 0.97f, 0.045f, 0x1e272c, light);
                for (float bx : new float[]{0.07f, 0.89f}) {
                    for (float by : new float[]{0.07f, 0.89f}) {
                        box(buf, pose, bx, by, 0.045f, bx + 0.04f, by + 0.04f, 0.065f, 0x78909c, light);
                    }
                }

                // Top MASTER PERMISSIVE Beacon (FULL_BRIGHT)
                int beaconCol;
                if (lampTest) {
                    beaconCol = ((now / 4) % 3 == 0) ? 0x00ff66 : ((now / 4) % 3 == 1) ? 0xffaa00 : 0xff1744;
                } else if (t.lotoLockout) {
                    beaconCol = (now & 8) != 0 ? 0xaa00ff : 0xffab00;
                } else if (t.masterPermissive && t.masterReleased) {
                    beaconCol = 0x00ff66;
                } else if (t.masterPermissive) {
                    beaconCol = (now & 8) != 0 ? 0xffaa00 : 0x664400;
                } else {
                    beaconCol = 0xff1744;
                }
                box(buf, pose, 0.22f, 0.76f, 0.045f, 0.78f, 0.92f, 0.095f, 0x37474f, light);
                box(buf, pose, 0.26f, 0.79f, 0.095f, 0.74f, 0.89f, 0.14f, beaconCol, LightTexture.FULL_BRIGHT);

                // Left Upper: LAMP TEST 3D Button
                box(buf, pose, 0.10f, 0.48f, 0.045f, 0.38f, 0.68f, 0.08f, 0x37474f, light);
                box(buf, pose, 0.14f, 0.51f, 0.08f, 0.34f, 0.65f, lampTest ? 0.10f : 0.14f,
                    lampTest ? 0x00e5ff : 0x00838f, lampTest ? LightTexture.FULL_BRIGHT : light);

                // Left Lower: RESET / SCRAM LOCK 3D Button (yellow safety collar + red plunger)
                box(buf, pose, 0.10f, 0.14f, 0.045f, 0.38f, 0.38f, 0.08f, 0xffca28, light);
                box(buf, pose, 0.14f, 0.18f, 0.08f, 0.34f, 0.34f, 0.14f, 0xd50000, LightTexture.FULL_BRIGHT);

                // Right Side: MASTER RELEASE Key Switch + Hinged Protective Cover
                box(buf, pose, 0.50f, 0.16f, 0.045f, 0.90f, 0.64f, 0.085f, 0x263238, light);

                // Rotating key cylinder
                pose.pushPose();
                pose.translate(0.70, 0.40, 0.09);
                float keyAngle = (t.masterPermissive && t.masterReleased) ? -35f : 35f;
                pose.mulPose(Axis.ZP.rotationDegrees(keyAngle));
                box(buf, pose, -0.04f, -0.10f, 0.0f, 0.04f, 0.12f, 0.08f, 0xcfd8dc, light);
                box(buf, pose, -0.08f, 0.06f, 0.01f, 0.08f, 0.16f, 0.07f,
                    (t.masterPermissive && t.masterReleased) ? 0x00ff66 : 0xffaa00, LightTexture.FULL_BRIGHT);
                pose.popPose();

                // Hinged safety cover (opens upward 75 deg when permissive is ready or released)
                pose.pushPose();
                pose.translate(0.50, 0.64, 0.09);
                boolean coverOpen = t.masterPermissive || t.masterReleased;
                pose.mulPose(Axis.XP.rotationDegrees(coverOpen ? -75f : 0f));
                box(buf, pose, 0.02f, -0.46f, 0.08f, 0.38f, 0.0f, 0.11f,
                    coverOpen ? 0x4caf50 : 0xffa000, light);
                pose.popPose();
            } finally {
                pose.popPose();
            }
        }
    }

    private static final class StageRenderer implements BlockEntityRenderer<StartupSequencer.StageTile> {
        @Override public void render(StartupSequencer.StageTile t, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            var level = t.getLevel();
            if (level == null) return;
            long now = level.getGameTime();
            boolean lampTest = t.lampTestUntil > now;
            boolean depressed = t.pressedUntil > now;
            var face = t.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);

            pose.pushPose();
            try {
                applyFacing(pose, face);
                var buf = buffers.getBuffer(MAT);

                // Modular faceplate + side bus connectors
                box(buf, pose, 0.04f, 0.04f, 0.001f, 0.96f, 0.96f, 0.045f, 0x222d33, light);
                box(buf, pose, 0.00f, 0.42f, 0.01f, 0.04f, 0.58f, 0.04f, 0x546e7a, light);
                box(buf, pose, 0.96f, 0.42f, 0.01f, 1.00f, 0.58f, 0.04f, 0x546e7a, light);

                // Top 5-state FULL_BRIGHT Status LED Bar
                int ledCol;
                int ledLight = LightTexture.FULL_BRIGHT;
                if (lampTest) {
                    int idx = (int) ((now / 4 + t.stageIdx) % 3);
                    ledCol = idx == 0 ? 0xff1744 : idx == 1 ? 0xffaa00 : 0x00ff66;
                } else {
                    switch (t.cachedState) {
                        case CONFIRMED -> ledCol = 0x00ff66;
                        case READY_FOR_CONFIRM -> ledCol = (now & 4) != 0 ? 0x00e5ff : 0x004d60;
                        case STABILIZING -> ledCol = (now & 8) != 0 ? 0xffaa00 : 0x664400;
                        case CONDITION_FAILED -> ledCol = 0xff1744;
                        default -> { ledCol = 0x263238; ledLight = light; }
                    }
                }
                box(buf, pose, 0.14f, 0.72f, 0.045f, 0.86f, 0.88f, 0.08f, 0x37474f, light);
                box(buf, pose, 0.18f, 0.75f, 0.08f, 0.82f, 0.85f, 0.12f, ledCol, ledLight);

                // Central 3D Physical CONFIRM STEP Push Button
                boolean ready = t.cachedState == StageState.READY_FOR_CONFIRM;
                boolean ok = t.cachedState == StageState.CONFIRMED;
                int btnCol = ok ? 0x2e7d32 : ready ? 0x00e5ff : 0x455a64;
                int btnLight = (ok || ready) ? LightTexture.FULL_BRIGHT : light;
                box(buf, pose, 0.24f, 0.16f, 0.045f, 0.76f, 0.60f, 0.085f, 0x37474f, light);
                float depth = depressed ? 0.11f : 0.18f;
                box(buf, pose, 0.30f, 0.22f, 0.085f, 0.70f, 0.54f, depth, btnCol, btnLight);
            } finally {
                pose.popPose();
            }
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
