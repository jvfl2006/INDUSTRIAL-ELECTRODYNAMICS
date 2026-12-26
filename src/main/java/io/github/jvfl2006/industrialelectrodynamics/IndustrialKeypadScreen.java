package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

final class IndustrialKeypadScreen extends Screen {
    final BlockPos pos;
    private List<String> devices, actions;
    private boolean pinRequired;
    private EditBox pinBox, codeBox, deviceBox, actionBox;
    private int actOffset = 0;
    private final List<Button> actionButtons = new ArrayList<>();
    private final IndustrialKeypad.OpenScreen initial;

    IndustrialKeypadScreen(IndustrialKeypad.OpenScreen msg) {
        super(Component.translatable("block.industrialelectrodynamics.industrial_keypad"));
        this.pos = msg.pos();
        this.initial = msg;
        this.devices = msg.devices();
        this.actions = msg.actions();
        this.pinRequired = msg.pinRequired();
    }

    void updateInfo(IndustrialKeypad.OpenScreen msg) {
        this.devices = msg.devices();
        this.actions = msg.actions();
        this.actOffset = 0;
        refreshActions();
    }

    @Override protected void init() {
        int x = (width - 280) / 2, y = (height - 235) / 2;

        pinBox = new EditBox(font, x + 12, y + 26, 75, 18, Component.literal("PIN"));
        pinBox.setMaxLength(8);
        pinBox.setValue(initial.pin());
        addRenderableWidget(pinBox);

        addRenderableWidget(Button.builder(Component.literal(pinRequired ? "PIN Seq: ON" : "PIN Seq: OFF"), b -> {
            pinRequired = !pinRequired;
            b.setMessage(Component.literal(pinRequired ? "PIN Seq: ON" : "PIN Seq: OFF"));
        }).bounds(x + 92, y + 25, 94, 20).build());

        codeBox = new EditBox(font, x + 190, y + 26, 78, 18, Component.literal("CmdCode"));
        codeBox.setMaxLength(8);
        codeBox.setValue(initial.cmdCode());
        addRenderableWidget(codeBox);

        deviceBox = new EditBox(font, x + 12, y + 54, 230, 18, Component.translatable("ied.mp.device"));
        deviceBox.setMaxLength(32);
        deviceBox.setValue(initial.device());
        addRenderableWidget(deviceBox);

        addRenderableWidget(Button.builder(Component.literal("▾"), b -> {
            if (devices.isEmpty()) return;
            int idx = devices.indexOf(deviceBox.getValue().trim());
            String next = devices.get((idx + 1) % devices.size());
            deviceBox.setValue(next);
            IndustrialKeypad.queryDevice(pos, next);
        }).bounds(x + 246, y + 53, 22, 20).build());

        actionBox = new EditBox(font, x + 12, y + 80, 256, 18, Component.translatable("ied.mp.actions"));
        actionBox.setMaxLength(64);
        actionBox.setValue(initial.action());
        addRenderableWidget(actionBox);

        actionButtons.clear();
        for (int i = 0; i < 4; i++) {
            int row = i;
            actionButtons.add(addRenderableWidget(Button.builder(Component.empty(), b -> {
                int idx = actOffset + row;
                if (idx >= 0 && idx < actions.size()) actionBox.setValue(actions.get(idx));
            }).bounds(x + 12, y + 106 + i * 20, 256, 18).build()));
        }

        addRenderableWidget(Button.builder(Component.literal("▲"), b -> {
            actOffset = Math.max(0, actOffset - 1);
            refreshActions();
        }).bounds(x + 12, y + 204, 34, 20).build());

        addRenderableWidget(Button.builder(Component.literal("▼"), b -> {
            actOffset = Math.min(Math.max(0, actions.size() - 4), actOffset + 1);
            refreshActions();
        }).bounds(x + 50, y + 204, 34, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("ied.mp.save"), b -> {
            IndustrialKeypad.submitSave(pos, pinBox.getValue(), pinRequired, codeBox.getValue(), deviceBox.getValue().trim(), actionBox.getValue().trim());
            onClose();
        }).bounds(x + 188, y + 204, 80, 20).build());

        refreshActions();
    }

    private void refreshActions() {
        for (int i = 0; i < actionButtons.size(); i++) {
            Button b = actionButtons.get(i);
            int idx = actOffset + i;
            if (idx < actions.size()) {
                b.setMessage(Component.literal(actions.get(idx)));
                b.visible = true;
            } else {
                b.visible = false;
            }
        }
    }

    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int x = (width - 280) / 2, y = (height - 235) / 2;
        g.fill(x, y, x + 280, y + 235, 0xe8131a1f);
        g.fill(x, y, x + 280, y + 2, 0xff00e5ff);
        g.drawCenteredString(font, title, x + 140, y + 8, 0xe6f2f6);
        super.render(g, mx, my, pt);
    }

    @Override public boolean isPauseScreen() { return false; }
}
