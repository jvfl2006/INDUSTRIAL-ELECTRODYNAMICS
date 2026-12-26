package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.ThermalWall.Mode;
import io.github.jvfl2006.industrialelectrodynamics.ThermalWall.Palette;
import io.github.jvfl2006.industrialelectrodynamics.ThermalWall.ThermalConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

final class ThermalMonitorScreen extends Screen {
    private final BlockPos pos;
    private final String device;
    private final int wallW, wallH;
    private ThermalConfig cfg;
    private int coolColor, normalColor, warmColor, critColor;
    private EditBox maxScaleBox, tNormalBox, tWarmBox, tCritBox;
    private Button modeBtn, paletteBtn, numbersBtn, coolBtn, normalBtn, warmBtn, critBtn;
    private String error = "";

    ThermalMonitorScreen(ThermalMonitor.OpenConfig msg) {
        super(Component.translatable("block.industrialelectrodynamics.rbmk_thermal_monitor"));
        this.pos = msg.pos();
        this.device = msg.device();
        this.wallW = msg.width();
        this.wallH = msg.height();
        this.cfg = msg.config();
        this.coolColor = cfg.coolColor();
        this.normalColor = cfg.normalColor();
        this.warmColor = cfg.warmColor();
        this.critColor = cfg.critColor();
    }

    private static Component tr(String key) {
        return Component.translatable("ied.thermal." + key);
    }

    @Override protected void init() {
        int x = (width - 252) / 2, y = (height - 208) / 2;
        modeBtn = addRenderableWidget(Button.builder(modeLabel(), b -> {
            Mode[] modes = Mode.values();
            cfg = cfg.withMode(modes[(cfg.mode().ordinal() + 1) % modes.length]);
            b.setMessage(modeLabel());
            paletteBtn.setMessage(paletteLabel());
        }).bounds(x + 12, y + 36, 110, 20).build());

        paletteBtn = addRenderableWidget(Button.builder(paletteLabel(), b -> {
            Palette[] pals = Palette.values();
            Palette next = pals[(cfg.palette().ordinal() + 1) % pals.length];
            cfg = new ThermalConfig(cfg.mode(), next, cfg.showNumbers(), cfg.maxScale(),
                coolColor, normalColor, warmColor, critColor, cfg.tNormal(), cfg.tWarm(), cfg.tCrit());
            b.setMessage(paletteLabel());
        }).bounds(x + 130, y + 36, 110, 20).build());

        numbersBtn = addRenderableWidget(Button.builder(numbersLabel(), b -> {
            cfg = new ThermalConfig(cfg.mode(), cfg.palette(), !cfg.showNumbers(), cfg.maxScale(),
                coolColor, normalColor, warmColor, critColor, cfg.tNormal(), cfg.tWarm(), cfg.tCrit());
            b.setMessage(numbersLabel());
        }).bounds(x + 12, y + 62, 110, 20).build());

        maxScaleBox = new EditBox(font, x + 130, y + 63, 110, 18, tr("max_scale"));
        maxScaleBox.setMaxLength(7);
        maxScaleBox.setValue(Integer.toString(cfg.maxScale()));
        addRenderableWidget(maxScaleBox);

        coolBtn = addRenderableWidget(Button.builder(tr("stop_cool"), b -> coolColor = nextSwatch(coolColor))
            .bounds(x + 12, y + 102, 82, 18).build());
        normalBtn = addRenderableWidget(Button.builder(tr("stop_normal"), b -> normalColor = nextSwatch(normalColor))
            .bounds(x + 12, y + 124, 82, 18).build());
        warmBtn = addRenderableWidget(Button.builder(tr("stop_warm"), b -> warmColor = nextSwatch(warmColor))
            .bounds(x + 12, y + 146, 82, 18).build());
        critBtn = addRenderableWidget(Button.builder(tr("stop_crit"), b -> critColor = nextSwatch(critColor))
            .bounds(x + 12, y + 168, 82, 18).build());

        tNormalBox = pctBox(x + 132, y + 125, cfg.tNormal());
        tWarmBox = pctBox(x + 132, y + 147, cfg.tWarm());
        tCritBox = pctBox(x + 132, y + 169, cfg.tCrit());

        addRenderableWidget(Button.builder(Component.translatable("ied.mp.save"), b -> saveAndClose())
            .bounds(x + 178, y + 168, 62, 20).build());
    }

    private EditBox pctBox(int x, int y, int val) {
        var box = new EditBox(font, x, y, 40, 16, Component.empty());
        box.setMaxLength(3);
        box.setValue(Integer.toString(val));
        addRenderableWidget(box);
        return box;
    }

    private static int nextSwatch(int current) {
        for (int i = 0; i < ThermalWall.SWATCHES.length; i++) {
            if ((ThermalWall.SWATCHES[i] & 0xffffff) == (current & 0xffffff)) {
                return ThermalWall.SWATCHES[(i + 1) % ThermalWall.SWATCHES.length];
            }
        }
        return ThermalWall.SWATCHES[0];
    }

    private Component modeLabel() {
        return Component.literal(tr("mode").getString() + ": " + cfg.mode().name());
    }

    private Component paletteLabel() {
        return Component.literal(tr("palette").getString() + ": " + cfg.palette().name());
    }

    private Component numbersLabel() {
        return Component.literal(tr("numbers").getString() + ": " + (cfg.showNumbers() ? "ON" : "OFF"));
    }

    private void saveAndClose() {
        try {
            int maxScale = Integer.parseInt(maxScaleBox.getValue().trim());
            int tn = Integer.parseInt(tNormalBox.getValue().trim());
            int tw = Integer.parseInt(tWarmBox.getValue().trim());
            int tc = Integer.parseInt(tCritBox.getValue().trim());
            ThermalConfig next = new ThermalConfig(
                cfg.mode(), cfg.palette(), cfg.showNumbers(), maxScale,
                coolColor, normalColor, warmColor, critColor,
                tn, tw, tc
            );
            ThermalMonitor.submitConfig(pos, next);
            onClose();
        } catch (IllegalArgumentException ex) {
            error = "invalid";
        }
    }

    @Override public boolean isPauseScreen() {
        return false;
    }

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        int x = (width - 252) / 2, y = (height - 208) / 2;
        g.fill(x, y, x + 252, y + 208, 0xff14212b);
        g.fill(x, y, x + 252, y + 3, 0xff00d4ff);
        g.drawString(font, title, x + 12, y + 10, 0xffe2eff4, false);
        String dev = device.isEmpty() ? tr("not_linked").getString() : device + " (" + wallW + "x" + wallH + ")";
        g.drawString(font, font.plainSubstrByWidth(dev, 228), x + 12, y + 22, 0xff70d9c6, false);

        g.drawString(font, tr("max_scale"), x + 130, y + 54, 0xff9fb4bd, false);
        g.drawString(font, tr("custom_stops"), x + 12, y + 90, 0xffdeedf1, false);

        // Live color swatches
        drawSwatch(g, x + 98, y + 103, coolColor);
        drawSwatch(g, x + 98, y + 125, normalColor);
        drawSwatch(g, x + 98, y + 147, warmColor);
        drawSwatch(g, x + 98, y + 169, critColor);

        g.drawString(font, "0%", x + 132, y + 106, 0xff8fa3ad, false);
        g.drawString(font, "%", x + 174, y + 129, 0xff8fa3ad, false);
        g.drawString(font, "%", x + 174, y + 151, 0xff8fa3ad, false);
        g.drawString(font, "%", x + 174, y + 173, 0xff8fa3ad, false);

        // Live gradient preview bar at bottom
        int barX = x + 12, barY = y + 192, barW = 228;
        ThermalConfig previewCfg = new ThermalConfig(cfg.mode(), cfg.palette(), cfg.showNumbers(), cfg.maxScale(),
            coolColor, normalColor, warmColor, critColor, cfg.tNormal(), cfg.tWarm(), cfg.tCrit());
        for (int i = 0; i < barW; i += 2) {
            int pct = (i * 100) / barW;
            g.fill(barX + i, barY, barX + i + 2, barY + 8, 0xff000000 | ThermalWall.colorFor(pct, previewCfg, 0));
        }

        if (!error.isEmpty()) {
            g.drawString(font, Component.translatable("ied.mp.invalid"), x + 178, y + 156, 0xffff8066, false);
        }
        super.render(g, mx, my, partial);
    }

    private static void drawSwatch(GuiGraphics g, int x, int y, int rgb) {
        g.fill(x, y, x + 28, y + 16, 0xff000000 | rgb);
        g.renderOutline(x, y, 28, 16, 0xff88969a);
    }
}
