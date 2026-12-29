package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.ControlButtonBank.OpenScreen;
import io.github.jvfl2006.industrialelectrodynamics.ControlButtonBank.SlotConfig;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

final class ControlButtonBankScreen extends Screen {
    private final OpenScreen msg;
    private final SlotConfig[] slots = new SlotConfig[ControlButtonBank.SLOTS];
    private BlockPos interlockPos;
    private int activeSlot = 0;
    private EditBox labelBox, deviceBox, actionBox;
    private List<String> actions = List.of();
    private int actOffset = 0;
    private final List<Button> actionButtons = new ArrayList<>();
    private final List<Button> slotButtons = new ArrayList<>();

    ControlButtonBankScreen(OpenScreen msg) {
        super(Component.translatable("block.industrialelectrodynamics.control_button_bank"));
        this.msg = msg;
        this.interlockPos = msg.interlockPos();
        for (int i = 0; i < ControlButtonBank.SLOTS; i++) {
            this.slots[i] = i < msg.slots().size() ? msg.slots().get(i) : SlotConfig.def(i);
        }
    }

    void receiveActions(ControlButtonBank.DeviceActions pkt) {
        if (!pkt.pos().equals(msg.pos())) return;
        this.actions = pkt.actions();
        this.actOffset = 0;
        refreshActions();
    }

    @Override protected void init() {
        int x = (width - 290) / 2, y = (height - 240) / 2;

        slotButtons.clear();
        for (int i = 0; i < ControlButtonBank.SLOTS; i++) {
            int idx = i;
            slotButtons.add(addRenderableWidget(Button.builder(Component.literal("B" + (i + 1)), b -> {
                commitCurrent();
                activeSlot = idx;
                loadSlot();
            }).bounds(x + 12 + i * 44, y + 26, 40, 18).build()));
        }

        addRenderableWidget(Button.builder(Component.literal("Cor"), b -> {
            SlotConfig cur = slots[activeSlot];
            slots[activeSlot] = new SlotConfig(cur.label(), cur.device(), cur.action(), (cur.colorIdx() + 1) % PanelLayout.ACCENTS.length);
        }).bounds(x + 192, y + 26, 86, 18).build());

        labelBox = new EditBox(font, x + 12, y + 50, 96, 18, Component.literal("Label"));
        labelBox.setMaxLength(16);
        addRenderableWidget(labelBox);

        deviceBox = new EditBox(font, x + 112, y + 50, 140, 18, Component.translatable("ied.mp.device"));
        deviceBox.setMaxLength(32);
        addRenderableWidget(deviceBox);

        addRenderableWidget(Button.builder(Component.literal("▾"), b -> {
            var ds = msg.devices();
            if (ds.isEmpty()) return;
            int idx = ds.indexOf(deviceBox.getValue().trim());
            String next = ds.get((idx + 1) % ds.size());
            deviceBox.setValue(next);
            ControlButtonBank.queryDevice(msg.pos(), next);
        }).bounds(x + 256, y + 49, 22, 20).build());

        actionBox = new EditBox(font, x + 12, y + 74, 266, 18, Component.translatable("ied.mp.actions"));
        actionBox.setMaxLength(64);
        addRenderableWidget(actionBox);

        actionButtons.clear();
        for (int i = 0; i < 4; i++) {
            int row = i;
            actionButtons.add(addRenderableWidget(Button.builder(Component.empty(), b -> {
                int idx = actOffset + row;
                if (idx >= 0 && idx < actions.size()) actionBox.setValue(actions.get(idx));
            }).bounds(x + 12, y + 100 + i * 20, 266, 18).build()));
        }

        addRenderableWidget(Button.builder(Component.literal("▲"), b -> {
            actOffset = Math.max(0, actOffset - 1);
            refreshActions();
        }).bounds(x + 12, y + 184, 28, 18).build());

        addRenderableWidget(Button.builder(Component.literal("▼"), b -> {
            actOffset = Math.min(Math.max(0, actions.size() - 4), actOffset + 1);
            refreshActions();
        }).bounds(x + 44, y + 184, 28, 18).build());

        addRenderableWidget(Button.builder(Component.literal("Op"), b -> applyBankPreset(0)).bounds(x + 76, y + 184, 34, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Vent"), b -> applyBankPreset(1)).bounds(x + 114, y + 184, 42, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Manut"), b -> applyBankPreset(2)).bounds(x + 160, y + 184, 46, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Dev->All"), b -> {
            String d = deviceBox.getValue().trim();
            for (int i = 0; i < ControlButtonBank.SLOTS; i++) {
                SlotConfig cur = slots[i];
                slots[i] = new SlotConfig(cur.label(), d, cur.action(), cur.colorIdx());
            }
        }).bounds(x + 210, y + 184, 68, 18).build());

        addRenderableWidget(Button.builder(Component.literal(lockLabel()), b -> {
            var ms = msg.masters();
            if (ms.isEmpty()) interlockPos = null;
            else if (interlockPos == null) interlockPos = ms.get(0);
            else {
                int idx = ms.indexOf(interlockPos);
                interlockPos = (idx < 0 || idx + 1 >= ms.size()) ? null : ms.get(idx + 1);
            }
            b.setMessage(Component.literal(lockLabel()));
        }).bounds(x + 12, y + 208, 186, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("ied.mp.save"), b -> {
            commitCurrent();
            ControlButtonBank.submitSave(msg.pos(), interlockPos, Arrays.asList(slots));
            onClose();
        }).bounds(x + 204, y + 208, 74, 20).build());

        loadSlot();
    }

    private void applyBankPreset(int kind) {
        String d = deviceBox.getValue().trim();
        if (kind == 0) {
            slots[0] = new SlotConfig("OPEN 100", d, "set_opening!100", 0);
            slots[1] = new SlotConfig("GOVERNOR", d, "governor_auto", 1);
            slots[2] = new SlotConfig("RESET",    d, "reset_trip", 2);
            slots[3] = new SlotConfig("TRIP",     d, "trip", 3);
        } else if (kind == 1) {
            slots[0] = new SlotConfig("VENT IN",  d, "vent_inlet", 1);
            slots[1] = new SlotConfig("VENT EX",  d, "vent_exhaust", 4);
            slots[2] = new SlotConfig("BRAKE ON", d, "brake_on", 2);
            slots[3] = new SlotConfig("BRAKE OF", d, "brake_off", 0);
        } else {
            slots[0] = new SlotConfig("MAINT",    d, "toggle_maintenance", 5);
            slots[1] = new SlotConfig("SERVICE",  d, "service", 0);
            slots[2] = new SlotConfig("RET INLT", d, "toggle_return_inlet", 1);
            slots[3] = new SlotConfig("STOP",     d, "stop", 3);
        }
        loadSlot();
    }

    private String lockLabel() {
        if (interlockPos == null) return "Lock: OFF";
        return "Lock: " + interlockPos.getX() + "," + interlockPos.getY() + "," + interlockPos.getZ();
    }

    private void commitCurrent() {
        SlotConfig cur = slots[activeSlot];
        slots[activeSlot] = new SlotConfig(labelBox.getValue(), deviceBox.getValue(), actionBox.getValue(), cur.colorIdx()).normalized(activeSlot);
    }

    private void loadSlot() {
        SlotConfig cur = slots[activeSlot];
        labelBox.setValue(cur.label());
        deviceBox.setValue(cur.device());
        actionBox.setValue(cur.action());
        for (int i = 0; i < slotButtons.size(); i++) {
            slotButtons.get(i).active = (i != activeSlot);
        }
        if (!cur.device().isEmpty()) {
            ControlButtonBank.queryDevice(msg.pos(), cur.device());
        } else {
            actions = List.of();
            refreshActions();
        }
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
        int x = (width - 290) / 2, y = (height - 240) / 2;
        g.fill(x, y, x + 290, y + 240, 0xe8131a1f);
        int accent = 0xff000000 | PanelLayout.ACCENTS[slots[activeSlot].colorIdx()];
        g.fill(x, y, x + 290, y + 2, accent);
        g.drawCenteredString(font, title, x + 145, y + 8, 0xe6f2f6);
        super.render(g, mx, my, pt);
    }

    @Override public boolean isPauseScreen() { return false; }
}
