package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.EmergencyScramButton.OpenScreen;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class EmergencyScramScreen extends Screen {
    private final OpenScreen msg;
    private final EditBox[] devBoxes = new EditBox[EmergencyScramButton.TARGETS];
    private final EditBox[] cmdBoxes = new EditBox[EmergencyScramButton.TARGETS];
    private boolean resetLatch = false;

    EmergencyScramScreen(OpenScreen msg) {
        super(Component.translatable("block.industrialelectrodynamics.emergency_scram_button"));
        this.msg = msg;
    }

    @Override protected void init() {
        int x = (width - 310) / 2, y = (height - 175) / 2;
        for (int i = 0; i < EmergencyScramButton.TARGETS; i++) {
            int idx = i;
            int ry = y + 32 + i * 32;
            devBoxes[i] = new EditBox(font, x + 12, ry, 130, 18, Component.literal("Dev"));
            devBoxes[i].setMaxLength(32);
            devBoxes[i].setValue(i < msg.targetDevs().size() ? msg.targetDevs().get(i) : "");
            addRenderableWidget(devBoxes[i]);

            addRenderableWidget(Button.builder(Component.literal("▾"), b -> {
                var ds = msg.devices();
                if (ds.isEmpty()) return;
                int cur = ds.indexOf(devBoxes[idx].getValue().trim());
                devBoxes[idx].setValue(ds.get((cur + 1) % ds.size()));
            }).bounds(x + 145, ry - 1, 20, 20).build());

            cmdBoxes[i] = new EditBox(font, x + 169, ry, 129, 18, Component.literal("Cmd"));
            cmdBoxes[i].setMaxLength(64);
            cmdBoxes[i].setValue(i < msg.targetCmds().size() ? msg.targetCmds().get(i) : "");
            addRenderableWidget(cmdBoxes[i]);
        }

        addRenderableWidget(Button.builder(Component.literal(msg.latched() ? "Destravar SCRAM" : "Normal"), b -> {
            resetLatch = true;
            b.setMessage(Component.literal("Destravar: SIM"));
        }).bounds(x + 12, y + 142, 130, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("ied.mp.save"), b -> {
            var ds = new ArrayList<String>();
            var cs = new ArrayList<String>();
            for (int i = 0; i < EmergencyScramButton.TARGETS; i++) {
                ds.add(devBoxes[i].getValue().trim());
                cs.add(cmdBoxes[i].getValue().trim());
            }
            EmergencyScramButton.submitSave(msg.pos(), resetLatch, ds, cs);
            onClose();
        }).bounds(x + 218, y + 142, 80, 20).build());
    }

    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int x = (width - 310) / 2, y = (height - 175) / 2;
        g.fill(x, y, x + 310, y + 175, 0xe8131a1f);
        g.fill(x, y, x + 310, y + 2, 0xffff1744);
        g.drawCenteredString(font, title, x + 155, y + 8, 0xe6f2f6);
        super.render(g, mx, my, pt);
    }

    @Override public boolean isPauseScreen() { return false; }
}
