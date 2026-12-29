package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.PilotStatusBank.LampConfig;
import io.github.jvfl2006.industrialelectrodynamics.PilotStatusBank.OpenScreen;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class PilotStatusScreen extends Screen {
    private final OpenScreen msg;
    private final LampConfig[] lamps = new LampConfig[PilotStatusBank.LAMPS];
    private int active = 0;
    private EditBox labelBox, deviceBox, metricBox, thrBox;
    private Button opBtn, blinkBtn;
    private List<String> metrics = List.of();
    private int mOff = 0;
    private final List<Button> metricBtns = new ArrayList<>();
    private final List<Button> tabBtns = new ArrayList<>();

    PilotStatusScreen(OpenScreen msg) {
        super(Component.translatable("block.industrialelectrodynamics.pilot_status_bank"));
        this.msg = msg;
        for (int i = 0; i < PilotStatusBank.LAMPS; i++) {
            this.lamps[i] = i < msg.lamps().size() ? msg.lamps().get(i) : LampConfig.def(i);
        }
    }

    void receiveMetrics(PilotStatusBank.DeviceMetrics pkt) {
        if (!pkt.pos().equals(msg.pos())) return;
        this.metrics = pkt.metrics();
        this.mOff = 0;
        refreshMetrics();
    }

    @Override protected void init() {
        int x = (width - 290) / 2, y = (height - 235) / 2;
        tabBtns.clear();
        for (int i = 0; i < PilotStatusBank.LAMPS; i++) {
            int idx = i;
            tabBtns.add(addRenderableWidget(Button.builder(Component.literal("L" + (i + 1)), b -> {
                commit(); active = idx; loadLamp();
            }).bounds(x + 12 + i * 38, y + 26, 34, 18).build()));
        }

        addRenderableWidget(Button.builder(Component.literal("Cor"), b -> {
            LampConfig c = lamps[active];
            lamps[active] = new LampConfig(c.label(), c.device(), c.metric(), c.geq(), c.threshold(),
                (c.colorIdx() + 1) % PanelLayout.ACCENTS.length, c.blink());
        }).bounds(x + 168, y + 26, 48, 18).build());

        blinkBtn = addRenderableWidget(Button.builder(Component.empty(), b -> {
            LampConfig c = lamps[active];
            lamps[active] = new LampConfig(c.label(), c.device(), c.metric(), c.geq(), c.threshold(), c.colorIdx(), !c.blink());
            b.setMessage(Component.literal(lamps[active].blink() ? "Pisca: S" : "Pisca: N"));
        }).bounds(x + 220, y + 26, 58, 18).build());

        labelBox = new EditBox(font, x + 12, y + 50, 84, 18, Component.literal("Lbl"));
        labelBox.setMaxLength(12);
        addRenderableWidget(labelBox);

        deviceBox = new EditBox(font, x + 100, y + 50, 152, 18, Component.translatable("ied.mp.device"));
        deviceBox.setMaxLength(32);
        addRenderableWidget(deviceBox);

        addRenderableWidget(Button.builder(Component.literal("▾"), b -> {
            var ds = msg.devices();
            if (ds.isEmpty()) return;
            int idx = ds.indexOf(deviceBox.getValue().trim());
            String next = ds.get((idx + 1) % ds.size());
            deviceBox.setValue(next);
            PilotStatusBank.queryDevice(msg.pos(), next);
        }).bounds(x + 256, y + 49, 22, 20).build());

        metricBox = new EditBox(font, x + 12, y + 74, 156, 18, Component.literal("Metric"));
        metricBox.setMaxLength(48);
        addRenderableWidget(metricBox);

        opBtn = addRenderableWidget(Button.builder(Component.empty(), b -> {
            LampConfig c = lamps[active];
            lamps[active] = new LampConfig(c.label(), c.device(), c.metric(), !c.geq(), c.threshold(), c.colorIdx(), c.blink());
            b.setMessage(Component.literal(lamps[active].geq() ? ">=" : "<="));
        }).bounds(x + 172, y + 73, 32, 20).build());

        thrBox = new EditBox(font, x + 208, y + 74, 70, 18, Component.literal("Thr"));
        addRenderableWidget(thrBox);

        metricBtns.clear();
        for (int i = 0; i < 4; i++) {
            int row = i;
            metricBtns.add(addRenderableWidget(Button.builder(Component.empty(), b -> {
                int idx = mOff + row;
                if (idx >= 0 && idx < metrics.size()) metricBox.setValue(metrics.get(idx));
            }).bounds(x + 12, y + 100 + i * 20, 266, 18).build()));
        }

        addRenderableWidget(Button.builder(Component.literal("▲"), b -> { mOff = Math.max(0, mOff - 1); refreshMetrics(); }).bounds(x + 12, y + 202, 34, 20).build());
        addRenderableWidget(Button.builder(Component.literal("▼"), b -> { mOff = Math.min(Math.max(0, metrics.size() - 4), mOff + 1); refreshMetrics(); }).bounds(x + 50, y + 202, 34, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("ied.mp.save"), b -> {
            commit();
            PilotStatusBank.submitSave(msg.pos(), Arrays.asList(lamps));
            onClose();
        }).bounds(x + 198, y + 202, 80, 20).build());

        loadLamp();
    }

    private void commit() {
        LampConfig c = lamps[active];
        double thr = c.threshold();
        try { thr = Double.parseDouble(thrBox.getValue().trim()); } catch (NumberFormatException ignored) {}
        lamps[active] = new LampConfig(labelBox.getValue().trim(), deviceBox.getValue().trim(), metricBox.getValue().trim(),
            c.geq(), thr, c.colorIdx(), c.blink());
    }

    private void loadLamp() {
        LampConfig c = lamps[active];
        labelBox.setValue(c.label());
        deviceBox.setValue(c.device());
        metricBox.setValue(c.metric());
        thrBox.setValue(String.valueOf(c.threshold()));
        opBtn.setMessage(Component.literal(c.geq() ? ">=" : "<="));
        blinkBtn.setMessage(Component.literal(c.blink() ? "Pisca: S" : "Pisca: N"));
        for (int i = 0; i < tabBtns.size(); i++) tabBtns.get(i).active = (i != active);
        if (!c.device().isEmpty()) PilotStatusBank.queryDevice(msg.pos(), c.device());
        else { metrics = List.of(); refreshMetrics(); }
    }

    private void refreshMetrics() {
        for (int i = 0; i < metricBtns.size(); i++) {
            Button b = metricBtns.get(i);
            int idx = mOff + i;
            if (idx < metrics.size()) { b.setMessage(Component.literal(metrics.get(idx))); b.visible = true; }
            else b.visible = false;
        }
    }

    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int x = (width - 290) / 2, y = (height - 235) / 2;
        g.fill(x, y, x + 290, y + 235, 0xe8131a1f);
        g.fill(x, y, x + 290, y + 2, 0xff000000 | PanelLayout.ACCENTS[lamps[active].colorIdx()]);
        g.drawCenteredString(font, title, x + 145, y + 8, 0xe6f2f6);
        super.render(g, mx, my, pt);
    }

    @Override public boolean isPauseScreen() { return false; }
}
