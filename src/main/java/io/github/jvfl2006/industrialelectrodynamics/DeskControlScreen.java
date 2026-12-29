package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

final class DeskControlScreen extends Screen {
    final BlockPos pos;
    private final boolean isLever;
    private List<String> devices, actions;
    private List<BlockPos> masters;
    private BlockPos interlockPos;
    private EditBox deviceBox, actionBox;
    private int colorIdx, actOffset;
    private String initialDevice = "", initialAction = "";
    private final List<Button> actionButtons = new ArrayList<>();
    private Button colorBtn;

    DeskControlScreen(DeskControlBlock.OpenScreen msg) {
        super(Component.translatable(msg.isLever()
            ? "block.industrialelectrodynamics.industrial_lever"
            : "block.industrialelectrodynamics.industrial_button"));
        this.pos = msg.pos();
        this.isLever = msg.isLever();
        this.initialDevice = msg.device();
        this.initialAction = msg.action();
        this.devices = msg.devices();
        this.actions = msg.actions();
        this.masters = msg.masters();
        this.interlockPos = msg.interlockPos();
        this.colorIdx = msg.colorIdx();
    }

    void updateInfo(DeskControlBlock.OpenScreen msg) {
        this.devices = msg.devices();
        this.actions = msg.actions();
        this.masters = msg.masters();
        this.actOffset = 0;
        refreshActions();
    }

    private String interlockLabel() {
        if (interlockPos == null) return "Lock: OFF";
        return "Lock: " + interlockPos.getX() + "," + interlockPos.getY() + "," + interlockPos.getZ();
    }

    @Override protected void init() {
        int x = (width - 260) / 2, y = (height - 210) / 2;
        deviceBox = new EditBox(font, x + 12, y + 36, 170, 18, Component.translatable("ied.mp.device"));
        deviceBox.setMaxLength(32);
        deviceBox.setHint(Component.translatable("ied.mp.device"));
        deviceBox.setValue(initialDevice);
        addRenderableWidget(deviceBox);

        addRenderableWidget(Button.builder(Component.literal("▾"), b -> {
            if (devices.isEmpty()) return;
            String cur = deviceBox.getValue().trim();
            int idx = devices.indexOf(cur);
            String next = devices.get((idx + 1) % devices.size());
            deviceBox.setValue(next);
            DeskControlBlock.queryDevice(pos, next);
        }).bounds(x + 186, y + 35, 22, 20).build());

        colorBtn = addRenderableWidget(Button.builder(Component.translatable("ied.mp.tint"), b -> {
            colorIdx = (colorIdx + 1) % PanelLayout.ACCENTS.length;
        }).bounds(x + 212, y + 35, 36, 20).build());

        actionBox = new EditBox(font, x + 12, y + 70, 236, 18, Component.translatable("ied.mp.actions"));
        actionBox.setMaxLength(64);
        actionBox.setHint(Component.translatable("ied.mp.actions"));
        actionBox.setValue(initialAction);
        addRenderableWidget(actionBox);

        actionButtons.clear();
        for (int i = 0; i < 4; i++) {
            int row = i;
            actionButtons.add(addRenderableWidget(Button.builder(Component.empty(), b -> {
                int idx = actOffset + row;
                if (idx >= 0 && idx < actions.size()) actionBox.setValue(actions.get(idx));
            }).bounds(x + 12, y + 96 + i * 20, 236, 18).build()));
        }

        addRenderableWidget(Button.builder(Component.literal("Open"), b -> {
            actionBox.setValue(isLever ? "set_opening!100|0" : "set_opening!100");
            colorIdx = 0; // Green
        }).bounds(x + 12, y + 180, 56, 18).build());

        addRenderableWidget(Button.builder(Component.literal("Freio"), b -> {
            actionBox.setValue(isLever ? "shaft_brake!1|0" : "shaft_brake");
            colorIdx = 2; // Amber
        }).bounds(x + 72, y + 180, 56, 18).build());

        addRenderableWidget(Button.builder(Component.literal("Reset"), b -> {
            actionBox.setValue("reset_trip");
            colorIdx = 1; // Cyan
        }).bounds(x + 132, y + 180, 56, 18).build());

        addRenderableWidget(Button.builder(Component.literal("Trip"), b -> {
            actionBox.setValue("trip");
            colorIdx = 3; // Red
        }).bounds(x + 192, y + 180, 56, 18).build());

        addRenderableWidget(Button.builder(Component.literal("▲"), b -> {
            actOffset = Math.max(0, actOffset - 1);
            refreshActions();
        }).bounds(x + 12, y + 204, 28, 20).build());

        addRenderableWidget(Button.builder(Component.literal("▼"), b -> {
            int max = Math.max(0, actions.size() - 4);
            actOffset = Math.min(max, actOffset + 1);
            refreshActions();
        }).bounds(x + 44, y + 204, 28, 20).build());

        addRenderableWidget(Button.builder(Component.literal(interlockLabel()), b -> {
            if (masters.isEmpty()) {
                interlockPos = null;
            } else if (interlockPos == null) {
                interlockPos = masters.get(0);
            } else {
                int idx = masters.indexOf(interlockPos);
                interlockPos = (idx < 0 || idx + 1 >= masters.size()) ? null : masters.get(idx + 1);
            }
            b.setMessage(Component.literal(interlockLabel()));
        }).bounds(x + 76, y + 204, 108, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("ied.mp.save"), b -> {
            DeskControlBlock.submitSave(pos, deviceBox.getValue().trim(), actionBox.getValue().trim(), colorIdx, interlockPos);
            onClose();
        }).bounds(x + 188, y + 204, 60, 20).build());

        refreshActions();
    }

    private void refreshActions() {
        for (int i = 0; i < actionButtons.size(); i++) {
            Button b = actionButtons.get(i);
            int idx = actOffset + i;
            if (idx < actions.size()) {
                b.visible = true;
                b.active = true;
                b.setMessage(Component.literal(font.plainSubstrByWidth(actions.get(idx), 224)));
            } else {
                b.visible = false;
                b.active = false;
            }
        }
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        int x = (width - 260) / 2, y = (height - 210) / 2;
        g.fill(x, y, x + 260, y + 232, 0xff14212b);
        g.fill(x, y, x + 260, y + 3, 0xff000000 | PanelLayout.ACCENTS[colorIdx]);
        g.drawString(font, title, x + 12, y + 10, 0xffe2eff4, false);
        g.drawString(font, Component.translatable("ied.mp.device"), x + 12, y + 25, 0xff70d9c6, false);
        g.drawString(font, Component.translatable("ied.mp.actions"), x + 12, y + 59, 0xffdeedf1, false);
        g.fill(x + 106, y + 182, x + 158, y + 198, 0xff000000 | PanelLayout.ACCENTS[colorIdx]);
        super.render(g, mx, my, partial);
    }
}
