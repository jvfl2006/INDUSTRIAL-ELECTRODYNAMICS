package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.StartupSequencer.OpenStage;
import io.github.jvfl2006.industrialelectrodynamics.StartupSequencer.StageDeviceCaps;
import io.github.jvfl2006.industrialelectrodynamics.StartupSequencerLogic.CompareOp;
import io.github.jvfl2006.industrialelectrodynamics.StartupSequencerLogic.StageConfig;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class StartupSequencerStageScreen extends Screen {
    private final OpenStage msg;
    private boolean enabled;
    private CompareOp op;
    private EditBox labelBox, deviceBox, metricBox, targetBox, holdBox;
    private List<String> metrics = List.of();
    private int metricOffset = 0;
    private final List<Button> metricButtons = new ArrayList<>();

    StartupSequencerStageScreen(OpenStage msg) {
        super(Component.translatable("block.industrialelectrodynamics.sequencer_stage_module"));
        this.msg = msg;
        this.enabled = msg.cfg().enabled();
        this.op = msg.cfg().op();
    }

    void receiveCaps(StageDeviceCaps caps) {
        if (!caps.pos().equals(msg.pos())) return;
        this.metrics = caps.metrics();
        this.metricOffset = 0;
        refreshMetrics();
    }

    @Override protected void init() {
        int x = (width - 310) / 2, y = (height - 235) / 2;
        StageConfig c = msg.cfg();

        addRenderableWidget(Button.builder(Component.literal(enabled ? "Ativa: SIM" : "Ativa: NÃO"), b -> {
            enabled = !enabled;
            b.setMessage(Component.literal(enabled ? "Ativa: SIM" : "Ativa: NÃO"));
        }).bounds(x + 12, y + 26, 90, 18).build());

        labelBox = new EditBox(font, x + 106, y + 26, 192, 18, Component.literal("Label"));
        labelBox.setMaxLength(32);
        labelBox.setValue(c.label());
        addRenderableWidget(labelBox);

        deviceBox = new EditBox(font, x + 12, y + 52, 256, 18, Component.translatable("ied.mp.device"));
        deviceBox.setMaxLength(32);
        deviceBox.setValue(c.device());
        addRenderableWidget(deviceBox);

        addRenderableWidget(Button.builder(Component.literal("▾"), b -> {
            var devs = msg.devices();
            if (devs.isEmpty()) return;
            int idx = devs.indexOf(deviceBox.getValue().trim());
            String next = devs.get((idx + 1) % devs.size());
            deviceBox.setValue(next);
            StartupSequencer.queryStageDevice(msg.pos(), next);
        }).bounds(x + 272, y + 51, 26, 20).build());

        metricBox = new EditBox(font, x + 12, y + 76, 130, 18, Component.literal("Metric"));
        metricBox.setMaxLength(48);
        metricBox.setValue(c.metric());
        addRenderableWidget(metricBox);

        addRenderableWidget(Button.builder(Component.literal(op.symbol()), b -> {
            op = op.next();
            b.setMessage(Component.literal(op.symbol()));
        }).bounds(x + 146, y + 75, 34, 20).build());

        targetBox = new EditBox(font, x + 184, y + 76, 60, 18, Component.literal("Target"));
        targetBox.setValue(String.valueOf(c.target()));
        addRenderableWidget(targetBox);

        holdBox = new EditBox(font, x + 248, y + 76, 50, 18, Component.literal("Hold(s)"));
        holdBox.setValue(String.valueOf(c.holdSeconds()));
        addRenderableWidget(holdBox);

        metricButtons.clear();
        for (int i = 0; i < 4; i++) {
            int row = i;
            metricButtons.add(addRenderableWidget(Button.builder(Component.empty(), b -> {
                int idx = metricOffset + row;
                if (idx >= 0 && idx < metrics.size()) metricBox.setValue(metrics.get(idx));
            }).bounds(x + 12, y + 102 + i * 20, 286, 18).build()));
        }

        addRenderableWidget(Button.builder(Component.literal("▲"), b -> {
            metricOffset = Math.max(0, metricOffset - 1);
            refreshMetrics();
        }).bounds(x + 12, y + 202, 40, 20).build());

        addRenderableWidget(Button.builder(Component.literal("▼"), b -> {
            metricOffset = Math.min(Math.max(0, metrics.size() - 4), metricOffset + 1);
            refreshMetrics();
        }).bounds(x + 56, y + 202, 40, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("ied.mp.save"), b -> {
            double tgt = parseDouble(targetBox.getValue(), c.target());
            int hold = (int) parseDouble(holdBox.getValue(), c.holdSeconds());
            StartupSequencer.sendStageSave(msg.pos(), new StageConfig(
                enabled, labelBox.getValue(), deviceBox.getValue(), metricBox.getValue(), op, tgt, hold
            ));
            onClose();
        }).bounds(x + 218, y + 202, 80, 20).build());

        if (!c.device().isEmpty()) {
            StartupSequencer.queryStageDevice(msg.pos(), c.device());
        }
        refreshMetrics();
    }

    private void refreshMetrics() {
        for (int i = 0; i < metricButtons.size(); i++) {
            Button b = metricButtons.get(i);
            int idx = metricOffset + i;
            if (idx < metrics.size()) {
                b.setMessage(Component.literal(metrics.get(idx)));
                b.visible = true;
            } else {
                b.visible = false;
            }
        }
    }

    private static double parseDouble(String s, double fallback) {
        try { return Double.parseDouble(s.trim()); } catch (NumberFormatException e) { return fallback; }
    }

    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int x = (width - 310) / 2, y = (height - 235) / 2;
        g.fill(x, y, x + 310, y + 235, 0xe8131a1f);
        g.fill(x, y, x + 310, y + 2, 0xff00e5ff);
        String hdr = title.getString() + " #" + (msg.stageIdx() + 1);
        g.drawCenteredString(font, hdr, x + 155, y + 8, 0xe6f2f6);
        super.render(g, mx, my, pt);
    }

    @Override public boolean isPauseScreen() { return false; }
}
