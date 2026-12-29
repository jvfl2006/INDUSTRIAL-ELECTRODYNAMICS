package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.LeviathanMonitor.OpenEditor;
import io.github.jvfl2006.industrialelectrodynamics.LeviathanMonitor.Widget;
import io.github.jvfl2006.industrialelectrodynamics.LeviathanMonitor.WidgetType;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class LeviathanMonitorScreen extends Screen {
    private final OpenEditor msg;
    private final List<Widget> widgets = new ArrayList<>();
    private int selected = 0;
    private boolean dragging = false, resizing = false;
    private double dragOffX, dragOffY;

    private EditBox deviceBox, labelBox, metricBox, minBox, maxBox;
    private Button typeBtn;
    private int cx, cy, cw = 180, ch = 180;

    LeviathanMonitorScreen(OpenEditor msg) {
        super(Component.translatable("block.industrialelectrodynamics.leviathan_monitor"));
        this.msg = msg;
        for (Widget w : msg.widgets()) this.widgets.add(w.copy());
        if (this.widgets.isEmpty()) this.widgets.addAll(LeviathanMonitor.defaultWidgets());
    }

    @Override protected void init() {
        int x = (width - 370) / 2, y = (height - 220) / 2;
        cx = x + 10; cy = y + 26;

        int rx = x + 200;
        deviceBox = new EditBox(font, rx, y + 26, 134, 18, Component.translatable("ied.mp.device"));
        deviceBox.setMaxLength(32);
        deviceBox.setValue(msg.device());
        addRenderableWidget(deviceBox);

        addRenderableWidget(Button.builder(Component.literal("▾"), b -> {
            var ds = msg.devices();
            if (ds.isEmpty()) return;
            int idx = ds.indexOf(deviceBox.getValue().trim());
            deviceBox.setValue(ds.get((idx + 1) % ds.size()));
        }).bounds(rx + 138, y + 25, 22, 20).build());

        typeBtn = addRenderableWidget(Button.builder(Component.empty(), b -> {
            Widget w = current();
            if (w != null) {
                w.type = w.type.next();
                if (!msg.metrics().isEmpty() && w.metric.equals("schematic") && w.type != WidgetType.SCHEMATIC) {
                    w.metric = msg.metrics().get(0);
                }
                syncFields();
            }
        }).bounds(rx, y + 50, 96, 20).build());

        addRenderableWidget(Button.builder(Component.literal("+"), b -> {
            if (widgets.size() < 24) {
                widgets.add(new Widget(WidgetType.READOUT, 0.10f, 0.10f, 0.24f, 0.13f, "METRIC", "rpm", 0f, 3600f, 0));
                selected = widgets.size() - 1;
                syncFields();
            }
        }).bounds(rx + 100, y + 50, 28, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Cor"), b -> {
            Widget w = current();
            if (w != null) w.colorIdx = (w.colorIdx + 1) % PanelLayout.ACCENTS.length;
        }).bounds(rx + 132, y + 50, 28, 20).build());

        labelBox = new EditBox(font, rx, y + 76, 160, 18, Component.literal("Label"));
        labelBox.setMaxLength(24);
        labelBox.setResponder(s -> { Widget w = current(); if (w != null) w.label = s; });
        addRenderableWidget(labelBox);

        metricBox = new EditBox(font, rx, y + 100, 134, 18, Component.literal("Metric"));
        metricBox.setMaxLength(48);
        metricBox.setResponder(s -> { Widget w = current(); if (w != null) w.metric = s; });
        addRenderableWidget(metricBox);

        addRenderableWidget(Button.builder(Component.literal("▾"), b -> {
            Widget w = current();
            if (w == null || msg.metrics().isEmpty()) return;
            int idx = msg.metrics().indexOf(w.metric);
            w.metric = msg.metrics().get((idx + 1) % msg.metrics().size());
            metricBox.setValue(w.metric);
        }).bounds(rx + 138, y + 99, 22, 20).build());

        minBox = new EditBox(font, rx, y + 126, 76, 18, Component.literal("Min"));
        minBox.setResponder(s -> { Widget w = current(); if (w != null) w.min = parseFloat(s, w.min); });
        addRenderableWidget(minBox);

        maxBox = new EditBox(font, rx + 84, y + 126, 76, 18, Component.literal("Max"));
        maxBox.setResponder(s -> { Widget w = current(); if (w != null) w.max = parseFloat(s, w.max); });
        addRenderableWidget(maxBox);

        addRenderableWidget(Button.builder(Component.literal("Remover"), b -> {
            if (widgets.size() > 1 && selected >= 0 && selected < widgets.size()) {
                widgets.remove(selected);
                selected = Math.max(0, Math.min(selected, widgets.size() - 1));
                syncFields();
            }
        }).bounds(rx, y + 152, 76, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Preset"), b -> {
            widgets.clear();
            widgets.addAll(LeviathanMonitor.defaultWidgets());
            selected = 0;
            syncFields();
        }).bounds(rx + 84, y + 152, 76, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("ied.mp.save"), b -> {
            LeviathanMonitor.submitSave(msg.pos(), deviceBox.getValue().trim(), widgets);
            onClose();
        }).bounds(rx, y + 184, 160, 22).build());

        syncFields();
    }

    private Widget current() {
        return (selected >= 0 && selected < widgets.size()) ? widgets.get(selected) : null;
    }

    private void syncFields() {
        Widget w = current();
        if (w == null) return;
        typeBtn.setMessage(Component.literal(w.type.display));
        labelBox.setValue(w.label);
        metricBox.setValue(w.metric);
        minBox.setValue(String.valueOf(w.min));
        maxBox.setValue(String.valueOf(w.max));
    }

    private static float parseFloat(String s, float fallback) {
        try { return Float.parseFloat(s.trim()); } catch (NumberFormatException e) { return fallback; }
    }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        if (mx >= cx && mx <= cx + cw && my >= cy && my <= cy + ch) {
            float u = (float) ((mx - cx) / cw), v = (float) ((my - cy) / ch);
            for (int i = widgets.size() - 1; i >= 0; i--) {
                Widget w = widgets.get(i);
                if (w.contains(u, v)) {
                    selected = i;
                    syncFields();
                    if (u >= w.x + w.w - 0.06f && v >= w.y + w.h - 0.06f) resizing = true;
                    else { dragging = true; dragOffX = u - w.x; dragOffY = v - w.y; }
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        Widget w = current();
        if (w != null && (dragging || resizing)) {
            float u = (float) ((mx - cx) / cw), v = (float) ((my - cy) / ch);
            if (resizing) {
                w.w = Math.max(0.10f, Math.min(1f - w.x, u - w.x));
                w.h = Math.max(0.06f, Math.min(1f - w.y, v - w.y));
            } else {
                w.x = Math.max(0f, Math.min(1f - w.w, (float) (u - dragOffX)));
                w.y = Math.max(0f, Math.min(1f - w.h, (float) (v - dragOffY)));
            }
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override public boolean mouseReleased(double mx, double my, int button) {
        dragging = false; resizing = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int x = (width - 370) / 2, y = (height - 220) / 2;
        g.fill(x, y, x + 370, y + 220, 0xe810161c);
        g.fill(x, y, x + 370, y + 2, 0xff00d4ff);
        g.drawCenteredString(font, title, x + 185, y + 8, 0xe6f2f6);

        g.fill(cx, cy, cx + cw, cy + ch, 0xff070c10);
        for (int i = 0; i < widgets.size(); i++) {
            Widget w = widgets.get(i);
            int x0 = cx + Math.round(w.x * cw), y0 = cy + Math.round(w.y * ch);
            int x1 = cx + Math.round((w.x + w.w) * cw), y1 = cy + Math.round((w.y + w.h) * ch);
            int col = 0xff000000 | PanelLayout.ACCENTS[Math.max(0, Math.min(PanelLayout.ACCENTS.length - 1, w.colorIdx))];
            g.fill(x0, y0, x1, y1, i == selected ? 0xff1e2d38 : 0xff111b22);
            g.fill(x0, y0, x1, y0 + 2, col);
            if (i == selected) {
                g.fill(x1 - 5, y1 - 5, x1, y1, 0xffffca28);
            }
            String lbl = w.label.length() > 10 ? w.label.substring(0, 10) : w.label;
            g.drawString(font, lbl, x0 + 3, y0 + 4, 0xe0f2f1, false);
        }

        super.render(g, mx, my, pt);
    }

    @Override public boolean isPauseScreen() { return false; }
}
