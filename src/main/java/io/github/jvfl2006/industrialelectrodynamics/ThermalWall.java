package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;

/** Pure geometry and thermal color mapping for auto-expanding 15x15 RBMK thermal monitor walls. */
final class ThermalWall {
    static final int GRID = 15, CELLS = GRID * GRID, MAX_SPAN = 16;
    static final float BEZEL = 0.06f;

    record Cell(int u, int v) {}

    record Layout(int minU, int minV, int width, int height, int localU, int localV,
                  boolean left, boolean right, boolean up, boolean down) {}

    static Layout compute(Set<Cell> connected, Cell self) {
        if (connected == null || !connected.contains(self)) {
            return new Layout(self.u, self.v, 1, 1, 0, 0, false, false, false, false);
        }
        int minU = self.u, maxU = self.u, minV = self.v, maxV = self.v;
        for (Cell c : connected) {
            if (c.u < minU) minU = c.u;
            if (c.u > maxU) maxU = c.u;
            if (c.v < minV) minV = c.v;
            if (c.v > maxV) maxV = c.v;
        }
        int w = Math.max(1, maxU - minU + 1);
        int h = Math.max(1, maxV - minV + 1);
        return new Layout(
            minU, minV, w, h,
            self.u - minU, self.v - minV,
            connected.contains(new Cell(self.u - 1, self.v)),
            connected.contains(new Cell(self.u + 1, self.v)),
            connected.contains(new Cell(self.u, self.v - 1)),
            connected.contains(new Cell(self.u, self.v + 1))
        );
    }

    /** Maps a cell percentage (-1 = empty, 0..120 = heat %) to a vivid thermal camera RGB color. */
    static int colorFor(int pct, long tick) {
        if (pct < 0) return 0x0c1216;
        if (pct >= 90) {
            double pulse = 0.5 + 0.5 * Math.sin(tick * 0.45);
            return lerp(0xff1744, 0xfff2cc, (float) pulse);
        }
        if (pct < 15) return lerp(0x0055ff, 0x00e5ff, pct / 15f);
        if (pct < 35) return lerp(0x00e5ff, 0x00ff66, (pct - 15) / 20f);
        if (pct < 55) return lerp(0x00ff66, 0xffe600, (pct - 35) / 20f);
        if (pct < 75) return lerp(0xffe600, 0xff6a00, (pct - 55) / 20f);
        return lerp(0xff6a00, 0xff1744, (pct - 75) / 15f);
    }

    private static int lerp(int c0, int c1, float t) {
        float k = Math.max(0f, Math.min(1f, t));
        int r0 = (c0 >> 16) & 255, g0 = (c0 >> 8) & 255, b0 = c0 & 255;
        int r1 = (c1 >> 16) & 255, g1 = (c1 >> 8) & 255, b1 = c1 & 255;
        int r = Math.round(r0 + (r1 - r0) * k);
        int g = Math.round(g0 + (g1 - g0) * k);
        int b = Math.round(b0 + (b1 - b0) * k);
        return (r << 16) | (g << 8) | b;
    }
}
