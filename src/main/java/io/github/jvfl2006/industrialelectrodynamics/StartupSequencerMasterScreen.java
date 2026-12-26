package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.StartupSequencer.MasterAction;
import io.github.jvfl2006.industrialelectrodynamics.StartupSequencer.OpenMaster;
import io.github.jvfl2006.industrialelectrodynamics.StartupSequencerLogic.StageState;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class StartupSequencerMasterScreen extends Screen {
    private OpenMaster msg;
    private EditBox deviceBox;
    private boolean sequentialMode;
    private Button modeBtn;

    StartupSequencerMasterScreen(OpenMaster msg) {
        super(Component.translatable("block.industrialelectrodynamics.sequencer_master_console"));
        this.msg = msg;
        this.sequentialMode = msg.sequentialMode();
    }

    @Override protected void init() {
        int x = (width - 330) / 2, y = (height - 230) / 2;

        deviceBox = new EditBox(font, x + 12, y + 32, 165, 18, Component.translatable("ied.mp.device"));
        deviceBox.setMaxLength(32);
        deviceBox.setValue(msg.linkedDevice());
        addRenderableWidget(deviceBox);

        addRenderableWidget(Button.builder(Component.literal("▾"), b -> {
            var devs = msg.devices();
            if (devs.isEmpty()) return;
            int idx = devs.indexOf(deviceBox.getValue().trim());
            deviceBox.setValue(devs.get((idx + 1) % devs.size()));
        }).bounds(x + 180, y + 31, 20, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Auto-Detect"), b ->
            StartupSequencer.sendMasterAction(msg.pos(), MasterAction.AUTO_DETECT, deviceBox.getValue().trim(), sequentialMode)
        ).bounds(x + 204, y + 31, 114, 20).build());

        modeBtn = addRenderableWidget(Button.builder(Component.literal(modeLabel()), b -> {
            sequentialMode = !sequentialMode;
            b.setMessage(Component.literal(modeLabel()));
            StartupSequencer.sendMasterAction(msg.pos(), MasterAction.SAVE, deviceBox.getValue().trim(), sequentialMode);
        }).bounds(x + 12, y + 56, 140, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Lamp Test"), b ->
            StartupSequencer.sendMasterAction(msg.pos(), MasterAction.LAMP_TEST, deviceBox.getValue().trim(), sequentialMode)
        ).bounds(x + 156, y + 56, 80, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Reset"), b ->
            StartupSequencer.sendMasterAction(msg.pos(), MasterAction.RESET, deviceBox.getValue().trim(), sequentialMode)
        ).bounds(x + 240, y + 56, 78, 20).build());

        addRenderableWidget(Button.builder(Component.literal("MASTER RELEASE"), b ->
            StartupSequencer.sendMasterAction(msg.pos(), MasterAction.RELEASE, deviceBox.getValue().trim(), sequentialMode)
        ).bounds(x + 12, y + 198, 160, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("ied.mp.save"), b -> {
            StartupSequencer.sendMasterAction(msg.pos(), MasterAction.SAVE, deviceBox.getValue().trim(), sequentialMode);
            onClose();
        }).bounds(x + 238, y + 198, 80, 20).build());
    }

    private String modeLabel() {
        return sequentialMode ? "Modo: Sequencial" : "Modo: Paralelo";
    }

    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int x = (width - 330) / 2, y = (height - 230) / 2;
        g.fill(x, y, x + 330, y + 230, 0xe8131a1f);
        g.fill(x, y, x + 330, y + 2, msg.masterReleased() ? 0xff00e676 : 0xffffab00);
        g.drawCenteredString(font, title, x + 165, y + 10, 0xe6f2f6);

        int rowY = y + 84;
        var stages = msg.stages();
        if (stages.isEmpty()) {
            g.drawString(font, "Nenhum módulo de etapa encostado ao console.", x + 14, rowY + 8, 0x9bb2bc, false);
        } else {
            for (int i = 0; i < Math.min(6, stages.size()); i++) {
                var st = stages.get(i);
                int col = switch (st.state()) {
                    case CONFIRMED -> 0x00ff66;
                    case READY_FOR_CONFIRM -> 0x00e5ff;
                    case STABILIZING -> 0xffaa00;
                    case CONDITION_FAILED -> 0xff5252;
                    default -> 0x78909c;
                };
                String tag = switch (st.state()) {
                    case CONFIRMED -> "[OK]";
                    case READY_FOR_CONFIRM -> "[READY]";
                    case STABILIZING -> String.format(Locale.ROOT, "[%ds/%ds]", st.holdTicks() / 20, st.requiredTicks() / 20);
                    case CONDITION_FAILED -> "[FAIL]";
                    default -> "[LOCK]";
                };
                String val = st.hasValue() ? String.format(Locale.ROOT, " (%.1f)", st.value()) : "";
                String line = String.format(Locale.ROOT, "%d. %s %s %s%s", i + 1, tag, st.label(), st.metric(), val);
                if (line.length() > 48) line = line.substring(0, 48);
                g.drawString(font, line, x + 14, rowY + i * 16, col, false);
            }
        }

        String status = (msg.masterPermissive() && msg.masterReleased())
            ? "MASTER PERMISSIVE: LIBERADO"
            : "BLOQUEADO: " + msg.blockingReason();
        g.drawString(font, status, x + 14, y + 184, msg.masterReleased() ? 0x00ff66 : 0xffcc80, false);
        super.render(g, mx, my, pt);
    }

    @Override public boolean isPauseScreen() { return false; }
}
