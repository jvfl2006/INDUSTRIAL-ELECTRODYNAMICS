package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;

/** Pure geometry, configuration, palettes, and 3x5 digit bitmaps for 15x15 RBMK monitor walls. */
final class ThermalWall {
    static final int GRID = 15, CELLS = GRID * GRID, MAX_SPAN = 16;
    static final float BEZEL = 0.06f;
    static final byte COL_EMPTY = 0, COL_ROD = 1, COL_FUEL = 2, COL_BOILER = 3, COL_OTHER = 4;

    static byte classifyColumnType(String typeName) {
        if (typeName == null || typeName.isEmpty()) return COL_EMPTY;
        String u = typeName.trim().toUpperCase(Locale.ROOT);
        if ("BLANK".equals(u) || "NONE".equals(u) || "EMPTY".equals(u)) return COL_EMPTY;
        if (u.contains("CONTROL")) return COL_ROD;
        if (u.contains("FUEL") || u.contains("BREEDER")) return COL_FUEL;
        if (u.contains("BOILER")) return COL_BOILER;
        return COL_OTHER;
    }

    enum Mode { HEAT, FLUX, XENON, RODS }
    enum Palette { THERMAL, CHERENKOV, FLIR, CUSTOM }

    static final int[] SWATCHES = {
        0x0055ff, 0x00e5ff, 0x00ff66, 0xffe600, 0xff6a00, 0xff1744,
        0xd500f9, 0x0a1633, 0x0044ff, 0x00a8ff, 0x33f6ff, 0xe8ffff, 0xffffff
    };

    record ThermalConfig(
        Mode mode,
        Palette palette,
        boolean showNumbers,
        int maxScale,
        int coolColor,
        int normalColor,
        int warmColor,
        int critColor,
        int tNormal,
        int tWarm,
        int tCrit
    ) {
        static final ThermalConfig DEFAULT = new ThermalConfig(
            Mode.HEAT, Palette.THERMAL, false, 0,
            0x0055ff, 0x00ff66, 0xffe600, 0xff1744,
            25, 55, 80
        );

        ThermalConfig {
            Objects.requireNonNull(mode);
            Objects.requireNonNull(palette);
            maxScale = Math.max(0, Math.min(1_000_000, maxScale));
            coolColor &= 0xffffff;
            normalColor &= 0xffffff;
            warmColor &= 0xffffff;
            critColor &= 0xffffff;
            tNormal = Math.max(1, Math.min(97, tNormal));
            tWarm = Math.max(tNormal + 1, Math.min(98, tWarm));
            tCrit = Math.max(tWarm + 1, Math.min(99, tCrit));
        }

        ThermalConfig withMode(Mode m) {
            Palette p = palette;
            if (m == Mode.FLUX && p == Palette.THERMAL) p = Palette.CHERENKOV;
            else if (m == Mode.HEAT && p == Palette.CHERENKOV) p = Palette.THERMAL;
            return new ThermalConfig(m, p, showNumbers, maxScale, coolColor, normalColor, warmColor, critColor, tNormal, tWarm, tCrit);
        }
    }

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

    static int emptyColor(Palette palette) {
        return switch (palette) {
            case CHERENKOV -> 0x070b12;
            case FLIR -> 0x09070d;
            default -> 0x0c1216;
        };
    }

    static int colorFor(int pct, long tick) {
        return colorFor(pct, ThermalConfig.DEFAULT, tick);
    }

    /** Maps a cell percentage (-1 = empty, 0..120 = value %) to a vivid RGB color using the active palette. */
    static int colorFor(int pct, ThermalConfig cfg, long tick) {
        if (pct < 0) return emptyColor(cfg.palette());
        return switch (cfg.palette()) {
            case THERMAL -> thermalColor(pct, tick);
            case CHERENKOV -> cherenkovColor(pct);
            case FLIR -> flirColor(pct);
            case CUSTOM -> customColor(pct, cfg, tick);
        };
    }

    private static int thermalColor(int pct, long tick) {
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

    private static int cherenkovColor(int pct) {
        if (pct <= 0) return 0x0a1633;
        if (pct < 25) return lerp(0x0a1633, 0x0044ff, pct / 25f);
        if (pct < 55) return lerp(0x0044ff, 0x00a8ff, (pct - 25) / 30f);
        if (pct < 85) return lerp(0x00a8ff, 0x33f6ff, (pct - 55) / 30f);
        return lerp(0x33f6ff, 0xe8ffff, (pct - 85) / 15f);
    }

    private static int flirColor(int pct) {
        if (pct < 25) return lerp(0x120624, 0x6a00a8, pct / 25f);
        if (pct < 55) return lerp(0x6a00a8, 0xd91e85, (pct - 25) / 30f);
        if (pct < 80) return lerp(0xd91e85, 0xff7b00, (pct - 55) / 25f);
        return lerp(0xff7b00, 0xffffc8, (pct - 80) / 20f);
    }

    private static int customColor(int pct, ThermalConfig cfg, long tick) {
        if (pct >= 95) {
            double pulse = 0.5 + 0.5 * Math.sin(tick * 0.45);
            return lerp(cfg.critColor(), 0xffffff, (float) (pulse * 0.45));
        }
        if (pct <= cfg.tNormal()) {
            return lerp(cfg.coolColor(), cfg.normalColor(), pct / (float) cfg.tNormal());
        }
        if (pct <= cfg.tWarm()) {
            return lerp(cfg.normalColor(), cfg.warmColor(), (pct - cfg.tNormal()) / (float) (cfg.tWarm() - cfg.tNormal()));
        }
        return lerp(cfg.warmColor(), cfg.critColor(), (pct - cfg.tWarm()) / (float) (cfg.tCrit() - cfg.tWarm()));
    }

    /** Returns true if a background RGB color is bright enough to warrant dark text. */
    static boolean isBright(int rgb) {
        int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
        return (0.299 * r + 0.587 * g + 0.114 * b) > 150.0;
    }

    /** 3x5 bitmap font (15 bits, row-major MSB to LSB) for digits 0-9. */
    static final int[] DIGITS_3X5 = {
        0b111_101_101_101_111, // 0
        0b010_110_010_010_111, // 1
        0b111_001_111_100_111, // 2
        0b111_001_111_001_111, // 3
        0b101_101_111_001_001, // 4
        0b111_100_111_001_111, // 5
        0b111_100_111_101_111, // 6
        0b111_001_001_001_001, // 7
        0b111_101_111_101_111, // 8
        0b111_101_111_001_111  // 9
    };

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
