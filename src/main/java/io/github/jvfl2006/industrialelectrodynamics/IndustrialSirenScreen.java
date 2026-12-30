package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.IndustrialSiren.SirenAction;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

final class IndustrialSirenScreen extends Screen {
    final BlockPos pos;
    private int soundIdx, colorIdx, metOffset;
    private boolean redstoneOn, ruleOn, geq, active, muted;
    private String initialDevice, initialMetric;
    private double threshold;
    private List<String> devices, metrics;
    private EditBox devBox, metBox, thrBox;
    private Button soundBtn, rsBtn, ruleBtn, geqBtn;
    private final List<Button> metButtons = new ArrayList<>();

    IndustrialSirenScreen(IndustrialSiren.OpenSiren msg) {
        super(Component.translatable("block.industrialelectrodynamics.industrial_siren"));
        this.pos = msg.pos();
        this.soundIdx = msg.soundIdx();
        this.colorIdx = msg.colorIdx();
        this.redstoneOn = msg.redstoneEnabled();
        this.ruleOn = msg.ruleEnabled();
        this.initialDevice = msg.device();
        this.initialMetric = msg.metric();
        this.geq = msg.geq();
        this.threshold = msg.threshold();
        this.active = msg.active();
        this.muted = msg.muted();
        this.devices = msg.devices();
        this.metrics = msg.metrics();
    }

    void updateInfo(IndustrialSiren.OpenSiren msg) {
        this.devices = msg.devices();
        this.metrics = msg.metrics();
        this.active = msg.active();
        this.muted = msg.muted();
        this.metOffset = 0;
        refreshMetrics();
    }

    @Override protected void init() {
        int x = (width - 310) / 2, y = (height - 216) / 2;

        // Sound selector (< / name / > / Test)
        addRenderableWidget(Button.builder(Component.literal("<"), b -> {
            soundIdx = (soundIdx + IndustrialSiren.SOUND_NAMES.length - 1) % IndustrialSiren.SOUND_NAMES.length;
            soundBtn.setMessage(soundLabel());
        }).bounds(x + 12, y + 26, 20, 18).build());

        soundBtn = addRenderableWidget(Button.builder(soundLabel(), b -> {
            soundIdx = (soundIdx + 1) % IndustrialSiren.SOUND_NAMES.length;
            b.setMessage(soundLabel());
        }).bounds(x + 34, y + 26, 132, 18).build());

        addRenderableWidget(Button.builder(Component.literal(">"), b -> {
            soundIdx = (soundIdx + 1) % IndustrialSiren.SOUND_NAMES.length;
            soundBtn.setMessage(soundLabel());
        }).bounds(x + 168, y + 26, 20, 18).build());

        addRenderableWidget(Button.builder(Component.translatable("ied.siren.test"), b -> send(SirenAction.TEST))
            .bounds(x + 192, y + 26, 68, 18).build());

        addRenderableWidget(Button.builder(Component.translatable("ied.mp.tint"), b -> {
            colorIdx = (colorIdx + 1) % PanelLayout.ACCENTS.length;
        }).bounds(x + 264, y + 26, 34, 18).build());

        // Triggers: Redstone + Rule + ACK
        rsBtn = addRenderableWidget(Button.builder(rsLabel(), b -> {
            redstoneOn = !redstoneOn;
            b.setMessage(rsLabel());
        }).bounds(x + 12, y + 48, 92, 18).build());

        ruleBtn = addRenderableWidget(Button.builder(ruleLabel(), b -> {
            ruleOn = !ruleOn;
            b.setMessage(ruleLabel());
        }).bounds(x + 108, y + 48, 92, 18).build());

        addRenderableWidget(Button.builder(Component.literal("ACK"), b -> send(SirenAction.ACK))
            .bounds(x + 204, y + 48, 94, 18).build());

        // Device & Metric & Threshold
        devBox = new EditBox(font, x + 12, y + 72, 114, 18, Component.empty());
        devBox.setMaxLength(32); devBox.setValue(initialDevice); devBox.setHint(Component.translatable("ied.mp.device"));
        addRenderableWidget(devBox);

        addRenderableWidget(Button.builder(Component.literal("▾"), b -> {
            if (devices.isEmpty()) return;
            String cur = devBox.getValue().trim();
            String next = devices.get((devices.indexOf(cur) + 1) % devices.size());
            devBox.setValue(next);
            sendQuery(next);
        }).bounds(x + 128, y + 71, 20, 20).build());

        metBox = new EditBox(font, x + 152, y + 72, 146, 18, Component.empty());
        metBox.setMaxLength(48); metBox.setValue(initialMetric); metBox.setHint(Component.literal("metric"));
        addRenderableWidget(metBox);

        geqBtn = addRenderableWidget(Button.builder(Component.literal(geq ? ">=" : "<="), b -> {
            geq = !geq;
            b.setMessage(Component.literal(geq ? ">=" : "<="));
        }).bounds(x + 12, y + 94, 34, 18).build());

        thrBox = new EditBox(font, x + 50, y + 94, 76, 18, Component.empty());
        thrBox.setMaxLength(16); thrBox.setValue(Double.toString(threshold));
        addRenderableWidget(thrBox);

        addRenderableWidget(Button.builder(Component.translatable("ied.mp.save"), b -> {
            send(SirenAction.SAVE);
            onClose();
        }).bounds(x + 218, y + 94, 80, 18).build());

        // Automatic Metric Picker (4 rows)
        metButtons.clear();
        for (int i = 0; i < 4; i++) {
            int row = i;
            metButtons.add(addRenderableWidget(Button.builder(Component.empty(), b -> {
                int idx = metOffset + row;
                if (idx >= 0 && idx < metrics.size()) metBox.setValue(metrics.get(idx));
            }).bounds(x + 12, y + 120 + i * 19, 240, 17).build()));
        }

        addRenderableWidget(Button.builder(Component.literal("▲"), b -> {
            metOffset = Math.max(0, metOffset - 1);
            refreshMetrics();
        }).bounds(x + 256, y + 120, 42, 36).build());

        addRenderableWidget(Button.builder(Component.literal("▼"), b -> {
            metOffset = Math.min(Math.max(0, metrics.size() - 4), metOffset + 1);
            refreshMetrics();
        }).bounds(x + 256, y + 158, 42, 36).build());

        refreshMetrics();
    }

    private void refreshMetrics() {
        for (int i = 0; i < metButtons.size(); i++) {
            Button b = metButtons.get(i);
            int idx = metOffset + i;
            if (idx < metrics.size()) {
                b.visible = true; b.active = true;
                b.setMessage(Component.literal(font.plainSubstrByWidth(metrics.get(idx), 228)));
            } else {
                b.visible = false; b.active = false;
            }
        }
    }

    private Component soundLabel() {
        return Component.literal((soundIdx + 1) + "/" + IndustrialSiren.SOUND_NAMES.length + " " + IndustrialSiren.SOUND_NAMES[soundIdx]);
    }
    private Component rsLabel() { return Component.literal("Redstone: " + (redstoneOn ? "ON" : "OFF")); }
    private Component ruleLabel() { return Component.literal("Rule: " + (ruleOn ? "ON" : "OFF")); }

    private double parseThreshold() {
        try { return Double.parseDouble(thrBox.getValue().trim()); } catch (NumberFormatException e) { return 85.0; }
    }

    private void sendQuery(String dev) {
        IndustrialSiren.sendAction(new SirenAction(pos, SirenAction.QUERY, soundIdx, colorIdx, redstoneOn, ruleOn,
            dev, metBox.getValue().trim(), geq, parseThreshold()));
    }

    private void send(int mode) {
        IndustrialSiren.sendAction(new SirenAction(pos, mode, soundIdx, colorIdx, redstoneOn, ruleOn,
            devBox.getValue().trim(), metBox.getValue().trim(), geq, parseThreshold()));
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        int x = (width - 310) / 2, y = (height - 216) / 2;
        g.fill(x, y, x + 310, y + 216, 0xff14212b);
        g.fill(x, y, x + 310, y + 3, 0xff000000 | PanelLayout.ACCENTS[colorIdx]);
        g.drawString(font, title, x + 12, y + 10, 0xffe2eff4, false);
        String st = active ? (muted ? "MUTED" : "ALARM!") : "IDLE";
        g.drawString(font, st, x + 258, y + 10, active ? (muted ? 0xffffaa00 : 0xffff2a4b) : 0xff70d9c6, false);
        super.render(g, mx, my, partial);
    }
}
