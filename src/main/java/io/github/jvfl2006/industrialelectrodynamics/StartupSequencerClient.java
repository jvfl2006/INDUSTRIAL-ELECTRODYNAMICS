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
        @Override public int getViewDistance() { return 48; }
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

                // Chamfered industrial steel chassis + recessed brushed faceplate
                box(buf, pose, 0.02f, 0.02f, 0.001f, 0.98f, 0.98f, 0.032f, 0x161d22, light);
                box(buf, pose, 0.05f, 0.05f, 0.032f, 0.95f, 0.95f, 0.048f, 0x222c33, light);
                box(buf, pose, 0.05f, 0.935f, 0.048f, 0.95f, 0.95f, 0.054f, 0x455a64, light);
                box(buf, pose, 0.05f, 0.05f, 0.048f, 0.95f, 0.065f, 0.054f, 0x10161a, light);

                // 4 corner hex bolts with dark screw slots
                for (float bx : new float[]{0.075f, 0.885f}) {
                    for (float by : new float[]{0.075f, 0.885f}) {
                        box(buf, pose, bx, by, 0.048f, bx + 0.04f, by + 0.04f, 0.062f, 0x78909c, light);
                        box(buf, pose, bx + 0.008f, by + 0.017f, 0.062f, bx + 0.032f, by + 0.023f, 0.065f, 0x1a2228, light);
                    }
                }

                // Top Annunciator Bank: 3 small chrome-ringed pilot LEDs (LOTO | PERMISSIVE | RELEASED)
                box(buf, pose, 0.18f, 0.78f, 0.048f, 0.82f, 0.90f, 0.064f, 0x13191e, light);
                box(buf, pose, 0.19f, 0.74f, 0.048f, 0.81f, 0.765f, 0.056f, 0x37474f, light);
                int testStep = (int) ((now / 4) % 3);
                int lotoCol = lampTest ? (testStep == 0 ? 0xffab00 : 0x263238) : (t.lotoLockout && (now & 8) != 0 ? 0xaa00ff : 0x261a33);
                int permCol = lampTest ? (testStep == 1 ? 0x00ff66 : 0x263238) : (t.masterPermissive ? 0x00e676 : 0xff1744);
                int relCol = lampTest ? (testStep == 2 ? 0x00e5ff : 0x263238) : (t.masterPermissive && t.masterReleased ? 0x00e5ff : (t.masterPermissive && (now & 8) != 0 ? 0xffaa00 : 0x1a2428));
                pilotLed(buf, pose, 0.27f, 0.84f, 0.064f, lotoCol, lampTest || t.lotoLockout, light);
                pilotLed(buf, pose, 0.50f, 0.84f, 0.064f, permCol, true, light);
                pilotLed(buf, pose, 0.73f, 0.84f, 0.064f, relCol, lampTest || t.masterPermissive, light);

                // Left Upper: Recessed LAMP TEST tactile pushbutton
                box(buf, pose, 0.12f, 0.48f, 0.048f, 0.36f, 0.66f, 0.066f, 0x455a64, light);
                box(buf, pose, 0.14f, 0.50f, 0.066f, 0.34f, 0.64f, 0.072f, 0x12181c, light);
                float testZ = lampTest ? 0.088f : 0.106f;
                box(buf, pose, 0.16f, 0.52f, 0.072f, 0.32f, 0.62f, testZ, lampTest ? 0x00e5ff : 0x007c8c, lampTest ? LightTexture.FULL_BRIGHT : light);
                box(buf, pose, 0.17f, 0.60f, testZ, 0.31f, 0.615f, testZ + 0.004f, 0xb2ebf2, light);

                // Left Lower: Shrouded Emergency SCRAM / RESET Button with hazard collar
                box(buf, pose, 0.10f, 0.13f, 0.048f, 0.38f, 0.39f, 0.064f, 0x1a1d20, light);
                box(buf, pose, 0.10f, 0.355f, 0.064f, 0.24f, 0.39f, 0.072f, 0xffca28, light);
                box(buf, pose, 0.24f, 0.13f, 0.064f, 0.38f, 0.165f, 0.072f, 0xffca28, light);
                box(buf, pose, 0.13f, 0.16f, 0.064f, 0.35f, 0.36f, 0.078f, 0x263238, light);
                box(buf, pose, 0.16f, 0.19f, 0.078f, 0.32f, 0.33f, 0.125f, 0xc62828, LightTexture.FULL_BRIGHT);
                box(buf, pose, 0.175f, 0.205f, 0.125f, 0.305f, 0.315f, 0.132f, 0xff5252, LightTexture.FULL_BRIGHT);

                // Right Side: Machined Key Switch Escutcheon + Fine-Stemmed Rotating Key
                box(buf, pose, 0.50f, 0.15f, 0.048f, 0.88f, 0.64f, 0.064f, 0x161d22, light);
                box(buf, pose, 0.53f, 0.18f, 0.064f, 0.85f, 0.61f, 0.072f, 0x2a363d, light);
                // Key cylinder hub + position tick marks
                box(buf, pose, 0.63f, 0.33f, 0.072f, 0.75f, 0.45f, 0.088f, 0x607d8b, light);
                box(buf, pose, 0.60f, 0.47f, 0.072f, 0.62f, 0.50f, 0.076f, 0xffab00, LightTexture.FULL_BRIGHT);
                box(buf, pose, 0.76f, 0.47f, 0.072f, 0.78f, 0.50f, 0.076f, 0x00e676, LightTexture.FULL_BRIGHT);

                // Fine-stemmed rotating metal key
                pose.pushPose();
                pose.translate(0.69, 0.39, 0.09);
                float keyAngle = (t.masterPermissive && t.masterReleased) ? -38f : 38f;
                pose.mulPose(Axis.ZP.rotationDegrees(keyAngle));
                box(buf, pose, -0.014f, -0.055f, 0.0f, 0.014f, 0.065f, 0.055f, 0xcfd8dc, light);
                box(buf, pose, -0.048f, 0.055f, 0.006f, 0.048f, 0.115f, 0.048f, 0x90a4ae, light);
                box(buf, pose, -0.020f, 0.075f, 0.048f, 0.020f, 0.098f, 0.054f,
                    (t.masterPermissive && t.masterReleased) ? 0x00ff66 : 0xffaa00, LightTexture.FULL_BRIGHT);
                pose.popPose();

                // Open-frame hinged safety guard (does NOT obscure key behind a solid yellow slab)
                pose.pushPose();
                pose.translate(0.50, 0.63, 0.08);
                boolean coverOpen = t.masterPermissive || t.masterReleased;
                pose.mulPose(Axis.XP.rotationDegrees(coverOpen ? -80f : 0f));
                int frameCol = coverOpen ? 0x455a64 : 0x37474f;
                int stripeCol = coverOpen ? 0x00e676 : 0xffca28;
                box(buf, pose, 0.02f, -0.45f, 0.065f, 0.05f, 0.0f, 0.085f, frameCol, light);
                box(buf, pose, 0.33f, -0.45f, 0.065f, 0.36f, 0.0f, 0.085f, frameCol, light);
                box(buf, pose, 0.02f, -0.04f, 0.065f, 0.36f, 0.0f, 0.085f, stripeCol, light);
                box(buf, pose, 0.02f, -0.45f, 0.065f, 0.36f, -0.41f, 0.085f, stripeCol, light);
                pose.popPose();
            } finally {
                pose.popPose();
            }
        }
    }

    private static final class StageRenderer implements BlockEntityRenderer<StartupSequencer.StageTile> {
        @Override public int getViewDistance() { return 48; }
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

                // Machined modular chassis + side bus connectors with copper pins
                box(buf, pose, 0.03f, 0.03f, 0.001f, 0.97f, 0.97f, 0.032f, 0x161d22, light);
                box(buf, pose, 0.06f, 0.06f, 0.032f, 0.94f, 0.94f, 0.048f, 0x222c33, light);
                box(buf, pose, 0.00f, 0.42f, 0.01f, 0.03f, 0.58f, 0.038f, 0x455a64, light);
                box(buf, pose, 0.97f, 0.42f, 0.01f, 1.00f, 0.58f, 0.038f, 0x455a64, light);
                box(buf, pose, 0.00f, 0.47f, 0.018f, 0.03f, 0.53f, 0.030f, 0xd4a04a, light);
                box(buf, pose, 0.97f, 0.47f, 0.018f, 1.00f, 0.53f, 0.030f, 0xd4a04a, light);

                // 4 corner bolts
                for (float bx : new float[]{0.08f, 0.88f}) {
                    for (float by : new float[]{0.08f, 0.88f}) {
                        box(buf, pose, bx, by, 0.048f, bx + 0.035f, by + 0.035f, 0.060f, 0x78909c, light);
                    }
                }

                // Top 3-LED Pilot Annunciator Bank (FAULT | STAB | READY/OK)
                box(buf, pose, 0.18f, 0.72f, 0.048f, 0.82f, 0.86f, 0.064f, 0x12181c, light);
                int idx = (int) ((now / 4 + t.stageIdx) % 3);
                boolean faultLit = lampTest ? idx == 0 : t.cachedState == StageState.CONDITION_FAILED;
                boolean stabLit = lampTest ? idx == 1 : t.cachedState == StageState.STABILIZING && (now & 8) != 0;
                boolean okLit = lampTest ? idx == 2 : (t.cachedState == StageState.CONFIRMED || (t.cachedState == StageState.READY_FOR_CONFIRM && (now & 4) != 0));
                int okCol = t.cachedState == StageState.READY_FOR_CONFIRM && !lampTest ? 0x00e5ff : 0x00e676;
                pilotLed(buf, pose, 0.28f, 0.79f, 0.064f, faultLit ? 0xff1744 : 0x331116, faultLit, light);
                pilotLed(buf, pose, 0.50f, 0.79f, 0.064f, stabLit ? 0xffaa00 : 0x33260d, stabLit, light);
                pilotLed(buf, pose, 0.72f, 0.79f, 0.064f, okLit ? okCol : 0x102820, okLit, light);

                // Central Recessed CONFIRM Pushbutton with brushed steel shroud
                boolean ready = t.cachedState == StageState.READY_FOR_CONFIRM;
                boolean ok = t.cachedState == StageState.CONFIRMED;
                int btnCol = ok ? 0x2e7d32 : ready ? 0x00acc1 : 0x37474f;
                int btnLight = (ok || ready) ? LightTexture.FULL_BRIGHT : light;
                box(buf, pose, 0.26f, 0.20f, 0.048f, 0.74f, 0.58f, 0.072f, 0x455a64, light);
                box(buf, pose, 0.29f, 0.23f, 0.072f, 0.71f, 0.55f, 0.080f, 0x12181c, light);
                float depth = depressed ? 0.098f : 0.138f;
                box(buf, pose, 0.33f, 0.27f, 0.080f, 0.67f, 0.51f, depth, btnCol, btnLight);
                box(buf, pose, 0.35f, 0.48f, depth, 0.65f, 0.50f, depth + 0.005f, ok ? 0x69f0ae : (ready ? 0x84ffff : 0x78909c), light);

                // Bottom interlock bus trace
                int busCol = ok ? 0x00e676 : (ready ? 0x00e5ff : 0x263238);
                box(buf, pose, 0.22f, 0.10f, 0.048f, 0.78f, 0.14f, 0.056f, busCol, (ok || ready) ? LightTexture.FULL_BRIGHT : light);
            } finally {
                pose.popPose();
            }
        }
    }

    private static void pilotLed(VertexConsumer buf, PoseStack pose, float cx, float cy, float z, int rgb, boolean lit, int light) {
        box(buf, pose, cx - 0.042f, cy - 0.042f, z, cx + 0.042f, cy + 0.042f, z + 0.010f, 0x90a4ae, light);
        box(buf, pose, cx - 0.028f, cy - 0.028f, z + 0.010f, cx + 0.028f, cy + 0.028f, z + 0.022f, rgb, lit ? LightTexture.FULL_BRIGHT : light);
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
