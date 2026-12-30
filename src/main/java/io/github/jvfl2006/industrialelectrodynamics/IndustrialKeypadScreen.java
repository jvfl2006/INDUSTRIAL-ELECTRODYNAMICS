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
    private List<IndustrialKeypad.TargetInfo> targets;
    private boolean pinRequired, unlocked;
    private int role;
    private BlockPos partnerPos, masterPos;
    private EditBox pinBox, codeBox, deviceBox, actionBox;
    private int actOffset = 0, tgtOffset = 0;
    private final List<Button> actionButtons = new ArrayList<>();
    private final List<Button> targetButtons = new ArrayList<>();
    private Button roleBtn;
    private final IndustrialKeypad.OpenScreen initial;

    IndustrialKeypadScreen(IndustrialKeypad.OpenScreen msg) {
        super(Component.translatable("block.industrialelectrodynamics.industrial_keypad"));
        this.pos = msg.pos();
        this.initial = msg;
        this.devices = msg.devices();
        this.actions = msg.actions();
        this.targets = msg.targets();
        this.pinRequired = msg.pinRequired();
        this.role = msg.role();
        this.unlocked = msg.unlocked();
        this.partnerPos = msg.partnerPos();
        this.masterPos = msg.masterPos();
    }

    void updateInfo(IndustrialKeypad.OpenScreen msg) {
        this.devices = msg.devices();
        this.actions = msg.actions();
        this.targets = msg.targets();
        this.role = msg.role();
        this.unlocked = msg.unlocked();
        this.partnerPos = msg.partnerPos();
        this.masterPos = msg.masterPos();
        this.actOffset = 0;
        this.tgtOffset = Math.min(tgtOffset, Math.max(0, targets.size() - 3));
        if (roleBtn != null) roleBtn.setMessage(roleLabel());
        refreshActions();
        refreshTargets();
    }

    private Component roleLabel() {
        String r = switch (role) {
            case KeypadSecurity.ROLE_EDIT_LOCK -> "Modo: TRAVA EDIÇÃO";
            case KeypadSecurity.ROLE_UNSAFE_TEST -> "Modo: TESTE (NÃO SEGURO)";
            default -> "Modo: SEQUENCER";
        };
        return Component.literal(r);
    }

    @Override protected void init() {
        int x = (width - 310) / 2, y = (height - 290) / 2;

        pinBox = new EditBox(font, x + 12, y + 26, 75, 18, Component.literal("PIN"));
        pinBox.setMaxLength(8);
        pinBox.setValue(initial.pin());
        addRenderableWidget(pinBox);

        roleBtn = addRenderableWidget(Button.builder(roleLabel(), b -> {
            role = (role + 1) % 3;
            b.setMessage(roleLabel());
        }).bounds(x + 92, y + 25, 134, 20).build());

        codeBox = new EditBox(font, x + 230, y + 26, 68, 18, Component.literal("CmdCode"));
        codeBox.setMaxLength(8);
        codeBox.setValue(initial.cmdCode());
        addRenderableWidget(codeBox);

        deviceBox = new EditBox(font, x + 12, y + 52, 260, 18, Component.translatable("ied.mp.device"));
        deviceBox.setMaxLength(32);
        deviceBox.setValue(initial.device());
        addRenderableWidget(deviceBox);

        addRenderableWidget(Button.builder(Component.literal("▾"), b -> {
            if (devices.isEmpty()) return;
            int idx = devices.indexOf(deviceBox.getValue().trim());
            String next = devices.get((idx + 1) % devices.size());
            deviceBox.setValue(next);
            IndustrialKeypad.queryDevice(pos, next);
        }).bounds(x + 276, y + 51, 22, 20).build());

        actionBox = new EditBox(font, x + 12, y + 76, 286, 18, Component.translatable("ied.mp.actions"));
        actionBox.setMaxLength(64);
        actionBox.setValue(initial.action());
        addRenderableWidget(actionBox);

        actionButtons.clear();
        for (int i = 0; i < 3; i++) {
            int row = i;
            actionButtons.add(addRenderableWidget(Button.builder(Component.empty(), b -> {
                int idx = actOffset + row;
                if (idx >= 0 && idx < actions.size()) actionBox.setValue(actions.get(idx));
            }).bounds(x + 12, y + 100 + i * 19, 250, 17).build()));
        }

        addRenderableWidget(Button.builder(Component.literal("▲"), b -> {
            actOffset = Math.max(0, actOffset - 1);
            refreshActions();
        }).bounds(x + 266, y + 100, 32, 26).build());

        addRenderableWidget(Button.builder(Component.literal("▼"), b -> {
            actOffset = Math.min(Math.max(0, actions.size() - 3), actOffset + 1);
            refreshActions();
        }).bounds(x + 266, y + 128, 32, 26).build());

        targetButtons.clear();
        for (int i = 0; i < 3; i++) {
            int row = i;
            targetButtons.add(addRenderableWidget(Button.builder(Component.empty(), b -> {
                int idx = tgtOffset + row;
                if (idx >= 0 && idx < targets.size()) {
                    IndustrialKeypad.removeTarget(pos, targets.get(idx).pos());
                }
            }).bounds(x + 12, y + 186 + i * 19, 250, 17).build()));
        }

        addRenderableWidget(Button.builder(Component.literal("▲"), b -> {
            tgtOffset = Math.max(0, tgtOffset - 1);
            refreshTargets();
        }).bounds(x + 266, y + 186, 32, 26).build());

        addRenderableWidget(Button.builder(Component.literal("▼"), b -> {
            tgtOffset = Math.min(Math.max(0, targets.size() - 3), tgtOffset + 1);
            refreshTargets();
        }).bounds(x + 266, y + 214, 32, 26).build());

        addRenderableWidget(Button.builder(Component.literal("Limpar Alvos"), b -> {
            IndustrialKeypad.clearTargets(pos);
        }).bounds(x + 12, y + 258, 92, 20).build());

        addRenderableWidget(Button.builder(Component.literal(pinRequired ? "PIN Seq: ON" : "PIN Seq: OFF"), b -> {
            pinRequired = !pinRequired;
            b.setMessage(Component.literal(pinRequired ? "PIN Seq: ON" : "PIN Seq: OFF"));
        }).bounds(x + 110, y + 258, 94, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("ied.mp.save"), b -> {
            IndustrialKeypad.submitSave(pos, pinBox.getValue(), pinRequired, codeBox.getValue(), deviceBox.getValue().trim(), actionBox.getValue().trim(), role);
            onClose();
        }).bounds(x + 212, y + 258, 86, 20).build());

        refreshActions();
        refreshTargets();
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

    private void refreshTargets() {
        for (int i = 0; i < targetButtons.size(); i++) {
            Button b = targetButtons.get(i);
            int idx = tgtOffset + i;
            if (idx < targets.size()) {
                var t = targets.get(idx);
                b.setMessage(Component.literal("[X] " + font.plainSubstrByWidth(t.name(), 120) + " @ " + t.pos().toShortString()));
                b.visible = true;
            } else {
                b.visible = false;
            }
        }
    }

    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int x = (width - 310) / 2, y = (height - 290) / 2;
        g.fill(x, y, x + 310, y + 290, 0xe8131a1f);
        g.fill(x, y, x + 310, y + 2, role == KeypadSecurity.ROLE_UNSAFE_TEST ? 0xffff9100 : 0xff00e5ff);
        g.drawCenteredString(font, title, x + 155, y + 8, 0xe6f2f6);
        String info = "Alvos manuais: " + targets.size()
            + (unlocked ? " | LIBERADO" : " | TRAVADO")
            + (partnerPos != null ? " | Parceiro: " + partnerPos.toShortString() : "");
        g.drawString(font, info, x + 12, y + 162, unlocked ? 0x69f0ae : 0x90a4ae, false);
        g.drawString(font, "Use a Chave Mestra no keypad e clique nos blocos para vincular", x + 12, y + 174, 0x607d8b, false);
        super.render(g, mx, my, pt);
    }

    @Override public boolean isPauseScreen() { return false; }
}
