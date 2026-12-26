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

    ProtectionRelayScreen(ProtectionRelay.OpenRelay msg) {
        super(Component.translatable("block.industrialelectrodynamics.reactor_protection_relay"));
        this.msg = msg;
        for (int i = 0; i < ProtectionRelay.MAX_RULES; i++) {
            Rule r = i < msg.rules().size() ? msg.rules().get(i) : Rule.EMPTY;
            enabled[i] = r.enabled();
            geq[i] = r.geq();
        }
    }

    @Override protected void init() {
        int x = (width - 340) / 2, y = (height - 210) / 2;

        // Top quick control buttons: ARM, BYPASS, TEST, RESET
        int bw = 76;
        addRenderableWidget(Button.builder(Component.literal(msg.armed() ? "ARMED" : "DISARMED"),
            b -> sendImmediate(RelayAction.ARM)).bounds(x + 12, y + 28, bw, 18).build());
        addRenderableWidget(Button.builder(Component.literal(msg.bypassed() ? "BYPASS: ON" : "BYPASS: OFF"),
            b -> sendImmediate(RelayAction.BYPASS)).bounds(x + 92, y + 28, bw, 18).build());
        addRenderableWidget(Button.builder(Component.literal("TEST TRIP"),
            b -> sendImmediate(RelayAction.TEST)).bounds(x + 172, y + 28, bw, 18).build());
        addRenderableWidget(Button.builder(Component.literal("RESET"),
            b -> sendImmediate(RelayAction.RESET)).bounds(x + 252, y + 28, bw, 18).build());

        // 4 Rules
        for (int i = 0; i < ProtectionRelay.MAX_RULES; i++) {
            int ry = y + 54 + i * 24;
            int idx = i;
            Rule r = i < msg.rules().size() ? msg.rules().get(i) : Rule.EMPTY;
            addRenderableWidget(Button.builder(Component.literal(enabled[i] ? "ON" : "OFF"), b -> {
                enabled[idx] = !enabled[idx];
                b.setMessage(Component.literal(enabled[idx] ? "ON" : "OFF"));
            }).bounds(x + 12, ry, 30, 18).build());

            devBoxes[i] = box(x + 46, ry, 86, 32, r.device(), "device");
            metBoxes[i] = box(x + 136, ry, 96, 48, r.metric(), "metric");

            addRenderableWidget(Button.builder(Component.literal(geq[i] ? ">=" : "<="), b -> {
                geq[idx] = !geq[idx];
                b.setMessage(Component.literal(geq[idx] ? ">=" : "<="));
            }).bounds(x + 236, ry, 28, 18).build());

            thrBoxes[i] = box(x + 268, ry, 60, 16, Double.toString(r.threshold()), "val");
        }

        // Output target + Save
        outDevBox = box(x + 12, y + 162, 110, 32, msg.outDevice(), "out device");
        outCmdBox = box(x + 126, y + 162, 120, 64, msg.outCommand(), "rbmk_az5");
        addRenderableWidget(Button.builder(Component.translatable("ied.mp.save"), b -> {
            sendImmediate(RelayAction.SAVE);
            onClose();
        }).bounds(x + 252, y + 161, 76, 20).build());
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

    @Override public boolean isPauseScreen() { return false; }

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        int x = (width - 340) / 2, y = (height - 210) / 2;
        g.fill(x, y, x + 340, y + 210, 0xff14212b);
        int barCol = msg.tripped() ? 0xffff1744 : msg.bypassed() ? 0xffffaa00 : 0xff00ff66;
        g.fill(x, y, x + 340, y + 3, barCol);
        g.drawString(font, title, x + 12, y + 10, 0xffe2eff4, false);
        g.drawString(font, Component.translatable("ied.relay.output"), x + 12, y + 151, 0xff70d9c6, false);
        super.render(g, mx, my, partial);
    }
}
