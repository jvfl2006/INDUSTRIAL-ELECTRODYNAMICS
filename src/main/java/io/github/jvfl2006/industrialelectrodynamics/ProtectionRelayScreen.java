package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.ProtectionRelay.RelayAction;
import io.github.jvfl2006.industrialelectrodynamics.ProtectionRelay.Rule;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class ProtectionRelayScreen extends Screen {
    private final ProtectionRelay.OpenRelay msg;
    private EditBox outDevBox, outCmdBox;
    private final boolean[] enabled = new boolean[ProtectionRelay.MAX_RULES];
    private final boolean[] geq = new boolean[ProtectionRelay.MAX_RULES];
    private final EditBox[] devBoxes = new EditBox[ProtectionRelay.MAX_RULES];
    private final EditBox[] metBoxes = new EditBox[ProtectionRelay.MAX_RULES];
    private final EditBox[] thrBoxes = new EditBox[ProtectionRelay.MAX_RULES];

    private int activeRow = 0; // 0..3 = rules, 4 = Trip Output
    private int pickOffset = 0;
    private List<String> curMetrics = List.of(), curActions = List.of();
    private final List<Button> pickButtons = new ArrayList<>();

    ProtectionRelayScreen(ProtectionRelay.OpenRelay msg) {
        super(Component.translatable("block.industrialelectrodynamics.reactor_protection_relay"));
        this.msg = msg;
        for (int i = 0; i < ProtectionRelay.MAX_RULES; i++) {
            Rule r = i < msg.rules().size() ? msg.rules().get(i) : Rule.EMPTY;
            enabled[i] = r.enabled();
            geq[i] = r.geq();
        }
    }

    void receiveCaps(ProtectionRelay.DeviceCaps caps) {
        this.curMetrics = caps.metrics();
        this.curActions = caps.actions();
        this.pickOffset = 0;
        refreshPicker();
    }

    @Override protected void init() {
        int x = (width - 360) / 2, y = (height - 236) / 2;

        // Top quick control buttons: ARM, BYPASS, TEST, RESET
        int bw = 81;
        addRenderableWidget(Button.builder(Component.literal(msg.armed() ? "ARMED" : "DISARMED"),
            b -> sendImmediate(RelayAction.ARM)).bounds(x + 12, y + 26, bw, 18).build());
        addRenderableWidget(Button.builder(Component.literal(msg.bypassed() ? "BYPASS: ON" : "BYPASS: OFF"),
            b -> sendImmediate(RelayAction.BYPASS)).bounds(x + 97, y + 26, bw, 18).build());
        addRenderableWidget(Button.builder(Component.literal("TEST TRIP"),
            b -> sendImmediate(RelayAction.TEST)).bounds(x + 182, y + 26, bw, 18).build());
        addRenderableWidget(Button.builder(Component.literal("RESET"),
            b -> sendImmediate(RelayAction.RESET)).bounds(x + 267, y + 26, bw, 18).build());

        // 4 Rules with automatic device cycler ▾
        for (int i = 0; i < ProtectionRelay.MAX_RULES; i++) {
            int ry = y + 50 + i * 22;
            int idx = i;
            Rule r = i < msg.rules().size() ? msg.rules().get(i) : Rule.EMPTY;
            addRenderableWidget(Button.builder(Component.literal(enabled[i] ? "ON" : "OFF"), b -> {
                enabled[idx] = !enabled[idx];
                b.setMessage(Component.literal(enabled[idx] ? "ON" : "OFF"));
            }).bounds(x + 12, ry, 28, 18).build());

            devBoxes[i] = box(x + 44, ry, 78, 32, r.device(), "device");
            addRenderableWidget(Button.builder(Component.literal("▾"), b -> cycleDevice(idx))
                .bounds(x + 124, ry, 16, 18).build());

            metBoxes[i] = box(x + 144, ry, 108, 48, r.metric(), "metric");

            addRenderableWidget(Button.builder(Component.literal(geq[i] ? ">=" : "<="), b -> {
                geq[idx] = !geq[idx];
                b.setMessage(Component.literal(geq[idx] ? ">=" : "<="));
            }).bounds(x + 256, ry, 26, 18).build());

            thrBoxes[i] = box(x + 286, ry, 62, 16, Double.toString(r.threshold()), "val");
        }

        // Output target with ▾ cycler + Save
        outDevBox = box(x + 12, y + 150, 96, 32, msg.outDevice(), "out device");
        addRenderableWidget(Button.builder(Component.literal("▾"), b -> cycleDevice(4))
            .bounds(x + 110, y + 150, 16, 18).build());
        outCmdBox = box(x + 130, y + 150, 134, 64, msg.outCommand(), "rbmk_az5");
        addRenderableWidget(Button.builder(Component.translatable("ied.mp.save"), b -> {
            sendImmediate(RelayAction.SAVE);
            onClose();
        }).bounds(x + 268, y + 149, 80, 20).build());

        // Bottom automatic picker (4 columns / buttons)
        pickButtons.clear();
        for (int i = 0; i < 4; i++) {
            int col = i;
            pickButtons.add(addRenderableWidget(Button.builder(Component.empty(), b -> onPick(col))
                .bounds(x + 12 + (i % 2) * 150, y + 186 + (i / 2) * 20, 146, 18).build()));
        }
        addRenderableWidget(Button.builder(Component.literal("▲"), b -> {
            pickOffset = Math.max(0, pickOffset - 2);
            refreshPicker();
        }).bounds(x + 314, y + 186, 34, 18).build());
        addRenderableWidget(Button.builder(Component.literal("▼"), b -> {
            int max = Math.max(0, activeList().size() - 4);
            pickOffset = Math.min(max, pickOffset + 2);
            refreshPicker();
        }).bounds(x + 314, y + 206, 34, 18).build());

        refreshPicker();
    }

    private void cycleDevice(int row) {
        activeRow = row;
        var devs = msg.devices();
        if (devs.isEmpty()) return;
        EditBox targetBox = row == 4 ? outDevBox : devBoxes[row];
        String cur = targetBox.getValue().trim();
        String next = devs.get((devs.indexOf(cur) + 1) % devs.size());
        targetBox.setValue(next);
        ProtectionRelay.queryDevice(msg.pos(), next);
    }

    private List<String> activeList() {
        return activeRow == 4 ? curActions : curMetrics;
    }

    private void onPick(int slot) {
        var list = activeList();
        int idx = pickOffset + slot;
        if (idx < 0 || idx >= list.size()) return;
        String val = list.get(idx);
        if (activeRow == 4) {
            outCmdBox.setValue(val);
        } else {
            metBoxes[activeRow].setValue(val);
            if (!enabled[activeRow]) enabled[activeRow] = true;
        }
    }

    private void refreshPicker() {
        var list = activeList();
        for (int i = 0; i < pickButtons.size(); i++) {
            Button b = pickButtons.get(i);
            int idx = pickOffset + i;
            if (idx < list.size()) {
                b.visible = true;
                b.active = true;
                b.setMessage(Component.literal(font.plainSubstrByWidth(list.get(idx), 138)));
            } else {
                b.visible = false;
                b.active = false;
            }
        }
    }

    private EditBox box(int x, int y, int w, int maxLen, String val, String hint) {
        var b = new EditBox(font, x, y, w, 18, Component.empty());
        b.setMaxLength(maxLen);
        b.setValue(val == null ? "" : val);
        b.setHint(Component.literal(hint));
        addRenderableWidget(b);
        return b;
    }

    private void sendImmediate(int mode) {
        var list = new ArrayList<Rule>(ProtectionRelay.MAX_RULES);
        for (int i = 0; i < ProtectionRelay.MAX_RULES; i++) {
            double thr = 85.0;
            try { thr = Double.parseDouble(thrBoxes[i].getValue().trim()); } catch (NumberFormatException ignored) {}
            list.add(new Rule(enabled[i], devBoxes[i].getValue().trim(), metBoxes[i].getValue().trim(), geq[i], thr));
        }
        ProtectionRelay.sendAction(new RelayAction(msg.pos(), mode, outDevBox.getValue().trim(), outCmdBox.getValue().trim(), list));
    }

    @Override public boolean mouseClicked(double mx, double my, int btn) {
        boolean res = super.mouseClicked(mx, my, btn);
        for (int i = 0; i < ProtectionRelay.MAX_RULES; i++) {
            if (devBoxes[i].isFocused() || metBoxes[i].isFocused()) {
                if (activeRow != i) {
                    activeRow = i;
                    String d = devBoxes[i].getValue().trim();
                    if (!d.isEmpty()) ProtectionRelay.queryDevice(msg.pos(), d);
                    refreshPicker();
                }
            }
        }
        if (outDevBox.isFocused() || outCmdBox.isFocused()) {
            if (activeRow != 4) {
                activeRow = 4;
                String d = outDevBox.getValue().trim();
                if (!d.isEmpty()) ProtectionRelay.queryDevice(msg.pos(), d);
                refreshPicker();
            }
        }
        return res;
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        int x = (width - 360) / 2, y = (height - 236) / 2;
        g.fill(x, y, x + 360, y + 236, 0xff14212b);
        int barCol = msg.tripped() ? 0xffff1744 : msg.bypassed() ? 0xffffaa00 : 0xff00ff66;
        g.fill(x, y, x + 360, y + 3, barCol);
        g.drawString(font, title, x + 12, y + 10, 0xffe2eff4, false);
        g.drawString(font, Component.translatable("ied.relay.output"), x + 12, y + 139, 0xff70d9c6, false);
        String pickTitle = activeRow == 4
            ? Component.translatable("ied.mp.actions").getString() + " (Output)"
            : Component.translatable("ied.mp.reads").getString() + " (R" + (activeRow + 1) + ")";
        g.drawString(font, pickTitle, x + 12, y + 174, 0xffaac7d1, false);
        super.render(g, mx, my, partial);
    }
}
