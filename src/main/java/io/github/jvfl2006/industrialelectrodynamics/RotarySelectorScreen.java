package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.RotarySelectorSwitch.OpenScreen;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

final class RotarySelectorScreen extends Screen {
    final BlockPos pos;
    private OpenScreen msg;
    private int colorIdx;
    private BlockPos interlockPos;
    private EditBox deviceBox;
    private final EditBox[] labelBoxes = new EditBox[RotarySelectorSwitch.POSITIONS];
    private final EditBox[] actionBoxes = new EditBox[RotarySelectorSwitch.POSITIONS];

    RotarySelectorScreen(OpenScreen msg) {
        super(Component.translatable("block.industrialelectrodynamics.rotary_selector_switch"));
        this.pos = msg.pos();
        this.msg = msg;
        this.colorIdx = msg.colorIdx();
        this.interlockPos = msg.interlockPos();
    }

    void updateInfo(OpenScreen next) {
        this.msg = next;
    }

    @Override protected void init() {
        int x = (width - 310) / 2, y = (height - 230) / 2;

        deviceBox = new EditBox(font, x + 12, y + 26, 200, 18, Component.translatable("ied.mp.device"));
        deviceBox.setMaxLength(32);
        deviceBox.setValue(msg.device());
        addRenderableWidget(deviceBox);

        addRenderableWidget(Button.builder(Component.literal("▾"), b -> {
            var ds = msg.devices();
            if (ds.isEmpty()) return;
            int idx = ds.indexOf(deviceBox.getValue().trim());
            String next = ds.get((idx + 1) % ds.size());
            deviceBox.setValue(next);
            RotarySelectorSwitch.queryDevice(pos, next);
        }).bounds(x + 216, y + 25, 22, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Cor"), b ->
            colorIdx = (colorIdx + 1) % PanelLayout.ACCENTS.length
        ).bounds(x + 242, y + 25, 56, 20).build());

        // Quick presets for Leviathan (% or RPM) and RBMK rods
        addRenderableWidget(Button.builder(Component.literal("Lev %"), b -> applyPreset("set_opening!", new int[]{0, 25, 50, 75, 100}, "%")).bounds(x + 12, y + 50, 92, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Lev RPM"), b -> applyPreset("set_target_rpm!", new int[]{0, 600, 1000, 1200, 1500}, "")).bounds(x + 109, y + 50, 92, 18).build());
        addRenderableWidget(Button.builder(Component.literal("RBMK %"), b -> applyPreset("rbmk_rods_all!", new int[]{0, 25, 50, 75, 100}, "%")).bounds(x + 206, y + 50, 92, 18).build());

        for (int i = 0; i < RotarySelectorSwitch.POSITIONS; i++) {
            int ry = y + 74 + i * 24;
            labelBoxes[i] = new EditBox(font, x + 12, ry, 64, 18, Component.literal("Lbl"));
            labelBoxes[i].setMaxLength(12);
            labelBoxes[i].setValue(i < msg.labels().size() ? msg.labels().get(i) : ((i * 25) + "%"));
            addRenderableWidget(labelBoxes[i]);

            actionBoxes[i] = new EditBox(font, x + 80, ry, 218, 18, Component.literal("Cmd"));
            actionBoxes[i].setMaxLength(64);
            actionBoxes[i].setValue(i < msg.actions().size() ? msg.actions().get(i) : "");
            addRenderableWidget(actionBoxes[i]);
        }

        addRenderableWidget(Button.builder(Component.literal(lockLabel()), b -> {
            var ms = msg.masters();
            if (ms.isEmpty()) interlockPos = null;
            else if (interlockPos == null) interlockPos = ms.get(0);
            else {
                int idx = ms.indexOf(interlockPos);
                interlockPos = (idx < 0 || idx + 1 >= ms.size()) ? null : ms.get(idx + 1);
            }
            b.setMessage(Component.literal(lockLabel()));
        }).bounds(x + 12, y + 200, 150, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("ied.mp.save"), b -> {
            var lbls = new ArrayList<String>();
            var acts = new ArrayList<String>();
            for (int i = 0; i < RotarySelectorSwitch.POSITIONS; i++) {
                lbls.add(labelBoxes[i].getValue());
                acts.add(actionBoxes[i].getValue());
            }
            RotarySelectorSwitch.submitSave(pos, deviceBox.getValue().trim(), colorIdx, interlockPos, lbls, acts);
            onClose();
        }).bounds(x + 218, y + 200, 80, 20).build());
    }

    private void applyPreset(String prefix, int[] vals, String suffix) {
        for (int i = 0; i < RotarySelectorSwitch.POSITIONS; i++) {
            labelBoxes[i].setValue(vals[i] + suffix);
            actionBoxes[i].setValue(prefix + vals[i]);
        }
    }

    private String lockLabel() {
        if (interlockPos == null) return "Lock: OFF";
        return "Lock: " + interlockPos.getX() + "," + interlockPos.getY() + "," + interlockPos.getZ();
    }

    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int x = (width - 310) / 2, y = (height - 230) / 2;
        g.fill(x, y, x + 310, y + 230, 0xe8131a1f);
        g.fill(x, y, x + 310, y + 2, 0xff000000 | PanelLayout.ACCENTS[colorIdx]);
        g.drawCenteredString(font, title, x + 155, y + 8, 0xe6f2f6);
        super.render(g, mx, my, pt);
    }

    @Override public boolean isPauseScreen() { return false; }
}
