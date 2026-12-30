package io.github.jvfl2006.industrialelectrodynamics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;

/**
 * Zero-allocation, single-atlas 3D renderer for the 3x4x3 Heavy Three-Phase Synchronizer.
 * Coordinates are in block-pixels (16 px = 1m): X=[0..48], Y=[0..64], Z=[0..48], Z=0 is front face.
 */
final class HeavySynchronizerRenderer {
    private static final int FULL_BRIGHT = 0xF000F0;
    private static final float[] SIN24 = new float[24];
    private static final float[] COS24 = new float[24];
    static {
        for (int i = 0; i < 24; i++) {
            double rad = (i * 15.0) * Math.PI / 180.0;
            SIN24[i] = (float) Math.sin(rad);
            COS24[i] = (float) Math.cos(rad);
        }
    }

    private HeavySynchronizerRenderer() {}

    static void render(IedDeviceBlockEntity e, float partial, PoseStack ps, MultiBufferSource b, int light, int overlay) {
        boolean trip = e.getBlockState().getValue(EquipmentMotionProperties.TRIPPED);
        float motion = e.visualMotion(partial);

        boolean measured = false, armed = false, ready = false, closed = false;
        float needleDeg = 0f, fanAngle = 0f, loadPct = 0f;
        if (e instanceof NativeCabinetEntity cab) {
            measured = cab.syncMeasured();
            armed = cab.syncArmed();
            ready = cab.syncReady();
            closed = cab.syncClosed();
            needleDeg = cab.visualSyncNeedle(partial);
            fanAngle = cab.visualFanAngle(partial);
            loadPct = cab.syncLoadPct();
        }

        // 1. Base plinth, corner anchor feet & copper earth busbar (Y: 0..8)
        cube(ps, b, light, overlay, "black", 0.5, 0, 0.5, 47.5, 3, 47.5);
        cube(ps, b, light, overlay, "steel", 0, 0, 0, 5, 4.5, 5);
        cube(ps, b, light, overlay, "steel", 43, 0, 0, 48, 4.5, 5);
        cube(ps, b, light, overlay, "steel", 0, 0, 43, 5, 4.5, 48);
        cube(ps, b, light, overlay, "steel", 43, 0, 43, 48, 4.5, 48);
        cube(ps, b, light, overlay, "copper", 1, 3, 0.5, 47, 4.2, 47.5);
        cube(ps, b, light, overlay, "steel", 2, 4.2, 2, 46, 8, 46);
        for (int i = 0; i < 4; i++) {
            double x0 = 17 + i * 7.2;
            cube(ps, b, light, overlay, "black", x0, 4.8, 1.5, x0 + 5.5, 7.2, 2.2);
        }

        // 2. Main armored body & structural ribs (Y: 8..42)
        cube(ps, b, light, overlay, "steel", 3, 8, 3, 45, 42, 45);
        cube(ps, b, light, overlay, "black", 2.2, 8, 2.5, 4.5, 42, 45.5);
        cube(ps, b, light, overlay, "black", 43.5, 8, 2.5, 45.8, 42, 45.5);
        cube(ps, b, light, overlay, "black", 15.2, 8, 2.5, 16.6, 42, 45.5);
        cube(ps, b, light, overlay, "black", 31.4, 8, 2.5, 32.8, 42, 45.5);
        cube(ps, b, light, overlay, "amber", 16.8, 39.2, 2.6, 31.2, 40.6, 3.2);

        // Side cooling louver banks (left X=1.8..3, right X=45..46.2)
        for (int f = 0; f < 10; f++) {
            double fy = 12 + f * 2.6;
            cube(ps, b, light, overlay, "black", 1.8, fy, 10, 3.1, fy + 1.2, 38);
            cube(ps, b, light, overlay, "black", 44.9, fy, 10, 46.2, fy + 1.2, 38);
        }

        // Top dual exhaust fans (Y: 42.2)
        for (int fi = 0; fi < 2; fi++) {
            double fx = fi == 0 ? 15.5 : 32.5;
            cube(ps, b, light, overlay, "black", fx - 4.5, 41.8, 19.5, fx + 4.5, 42.5, 28.5);
            ps.pushPose();
            ps.translate(fx / 16.0, 42.6 / 16.0, 24.0 / 16.0);
            ps.mulPose(Axis.YP.rotationDegrees(fanAngle));
            for (int k = 0; k < 4; k++) {
                ps.mulPose(Axis.YP.rotationDegrees(90));
                cube(ps, b, light, overlay, "silver", -0.7, -0.15, 0.7, 0.7, 0.15, 3.8);
            }
            cube(ps, b, light, overlay, "steel", -0.9, -0.2, -0.9, 0.9, 0.2, 0.9);
            ps.popPose();
        }

        // 3. Three SF6 / Vacuum interrupter chambers & animated pistons (Y: 28..42, Z: 14..22)
        for (int p = 0; p < 3; p++) {
            double px = 10 + p * 14;
            cube(ps, b, light, overlay, "black", px - 3.2, 41.5, 16, px + 3.2, 43.2, 24);
            cube(ps, b, light, overlay, "copper", px - 2.6, 43.2, 17, px + 2.6, 44.2, 23);
            ps.pushPose();
            ps.translate(0, (-2.8 + 3.2 * motion) / 16.0, 0);
            cube(ps, b, light, overlay, "silver", px - 1.3, 44.0, 18.5, px + 1.3, 47.8, 21.5);
            ps.popPose();
        }

        // 4. Front-left 6-pole HV junction lugs & rising copper busbars (matches master block terminals)
        cube(ps, b, light, overlay, "black", 1, 2.5, 0.8, 15, 14.5, 3.1);
        for (int col = 0; col < 3; col++) {
            double tx = 3 + 5 * col;
            cube(ps, b, light, overlay, "copper", tx - 1.1, 11.0, 0.2, tx + 1.1, 13.0, 2.8);
            cube(ps, b, light, overlay, "copper", tx - 1.1, 4.0, 0.2, tx + 1.1, 6.0, 2.8);
            double bx = 8 + col * 16;
            cube(ps, b, light, overlay, "copper", bx - 0.8, 42.0, 10.2, bx + 0.8, 44.5, 11.8);
            cube(ps, b, light, overlay, "copper", bx - 0.8, 42.0, 36.2, bx + 0.8, 44.5, 37.8);
        }

        // 5. Front Control Console (X: 17..43, Y: 8.5..38.5, Z: 1.5..3.0)
        cube(ps, b, light, overlay, "black", 17.5, 9, 1.8, 42.5, 38.5, 3.1);
        cube(ps, b, light, overlay, "steel", 18.2, 9.5, 1.5, 41.8, 38.0, 2.1);

        // 5a. Giant Synchroscope Dial (center X=30, Y=29.5, radius=6.8 px)
        double scx = 30.0, scy = 29.5;
        cube(ps, b, light, overlay, "black", scx - 7.6, scy - 7.6, 1.1, scx + 7.6, scy + 7.6, 1.7);
        for (int i = 0; i < 24; i++) {
            double lx = scx + 6.4 * SIN24[i];
            double ly = scy + 6.4 * COS24[i];
            String col = i == 0 ? "green" : (i == 1 || i == 23) ? "amber" : "red";
            boolean lit = measured && (i == 0 ? ready : (i == 1 || i == 23 ? Math.abs(needleDeg) < 22f : Math.abs(needleDeg) >= 22f));
            cube(ps, b, lit ? FULL_BRIGHT : light, overlay, lit ? col : "black", lx - 0.55, ly - 0.55, 0.85, lx + 0.55, ly + 0.55, 1.2);
        }
        // Rotating 3D needle
        ps.pushPose();
        ps.translate(scx / 16.0, scy / 16.0, 0.75 / 16.0);
        ps.mulPose(Axis.ZP.rotationDegrees(-needleDeg));
        cube(ps, b, measured ? FULL_BRIGHT : light, overlay, ready ? "green" : "amber", -0.45, -0.8, -0.15, 0.45, 5.6, 0.2);
        cube(ps, b, light, overlay, "silver", -0.9, -0.9, -0.25, 0.9, 0.9, 0.25);
        ps.popPose();

        // 3 Synchronism lamps (dark at 0 deg, bright when out of phase)
        boolean lampOut = measured && !closed && Math.abs(needleDeg) > 10f;
        for (int l = 0; l < 3; l++) {
            double lx = 25.5 + l * 4.5;
            cube(ps, b, lampOut ? FULL_BRIGHT : light, overlay, lampOut ? "amber" : "black", lx - 0.9, 19.8, 0.9, lx + 0.9, 21.4, 1.6);
        }

        // 5b. Status Beacons & Load/Temp Bar
        String statusMat = trip ? "red" : closed ? "green" : ready ? "green" : armed ? "amber" : "blue";
        cube(ps, b, FULL_BRIGHT, overlay, statusMat, 20.5, 15.6, 0.95, 39.5, 18.2, 1.6);
        int loadBars = Math.min(6, Math.max(0, (int) Math.ceil(loadPct / 18.0)));
        for (int bi = 0; bi < 6; bi++) {
            double bx = 20.5 + bi * 3.2;
            boolean on = bi < loadBars;
            String bMat = bi >= 5 ? "red" : bi >= 3 ? "amber" : "green";
            cube(ps, b, on ? FULL_BRIGHT : light, overlay, on ? bMat : "black", bx, 14.0, 1.0, bx + 2.4, 15.1, 1.6);
        }

        // 5c. Physical 3D Console Buttons & Rotary Selector (Y: 10.2..13.2)
        cube(ps, b, armed ? FULL_BRIGHT : light, overlay, "amber", 20.5, 10.8, 0.6, 23.2, 13.0, 1.6);
        cube(ps, b, ready ? FULL_BRIGHT : light, overlay, "green", 24.5, 10.8, 0.6, 27.2, 13.0, 1.6);
        cube(ps, b, trip ? FULL_BRIGHT : light, overlay, "red", 28.5, 10.8, 0.6, 31.2, 13.0, 1.6);
        cube(ps, b, light, overlay, "blue", 32.5, 10.8, 0.7, 35.0, 12.8, 1.6);
        // Rotary selector switch (OFF / MAN / AUTO)
        ps.pushPose();
        ps.translate(38.2 / 16.0, 11.9 / 16.0, 0.9 / 16.0);
        ps.mulPose(Axis.ZP.rotationDegrees(armed ? 35f : closed ? 0f : -35f));
        cube(ps, b, light, overlay, "silver", -0.45, -1.2, -0.4, 0.45, 1.4, 0.4);
        ps.popPose();

        // 6. Six Giant HV Porcelain Bushings on top (Y: 44..64)
        for (int col = 0; col < 3; col++) {
            double bx = 8 + col * 16;
            bushing(ps, b, light, overlay, bx, 11.0); // BUS A, B, C
            bushing(ps, b, light, overlay, bx, 37.0); // GEN A, B, C
        }
    }

    private static void bushing(PoseStack ps, MultiBufferSource b, int light, int overlay, double cx, double cz) {
        cube(ps, b, light, overlay, "steel", cx - 2.2, 42.0, cz - 2.2, cx + 2.2, 45.0, cz + 2.2);
        cube(ps, b, light, overlay, "blue", cx - 1.4, 45.0, cz - 1.4, cx + 1.4, 60.5, cz + 1.4);
        for (int s = 0; s < 6; s++) {
            double sy = 46.5 + s * 2.3;
            cube(ps, b, light, overlay, "silver", cx - 2.6, sy, cz - 2.6, cx + 2.6, sy + 0.85, cz + 2.6);
        }
        cube(ps, b, light, overlay, "copper", cx - 1.6, 60.5, cz - 1.6, cx + 1.6, 63.5, cz + 1.6);
    }

    private static void cube(PoseStack ps, MultiBufferSource b, int light, int overlay, String mat,
                             double x0, double y0, double z0, double x1, double y1, double z1) {
        MechanicalRenderers.cube(ps, b, light, overlay, mat, x0, y0, z0, x1, y1, z1);
    }
}
