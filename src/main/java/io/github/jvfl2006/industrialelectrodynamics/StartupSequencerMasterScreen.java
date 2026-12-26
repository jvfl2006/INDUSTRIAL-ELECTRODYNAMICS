package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.StartupSequencer.MasterAction;
import io.github.jvfl2006.industrialelectrodynamics.StartupSequencer.OpenMaster;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class StartupSequencerMasterScreen extends Screen {
    private final OpenMaster msg;
    private EditBox deviceBox;
    private boolean sequentialMode;
    private boolean hotRestartMode;

    StartupSequencerMasterScreen(OpenMaster msg) {
        super(Component.translatable("block.industrialelectrodynamics.sequencer_master_console"));
        this.msg = msg;
        this.sequentialMode = msg.sequentialMode();
        this.hotRestartMode = msg.hotRestartMode();
    }

    @Override protected void init() {
        int x = (width - 360) / 2, y = (height - 270) / 2;

        deviceBox = new EditBox(font, x + 12, y + 26, 195, 18, Component.translatable("ied.mp.device"));
        deviceBox.setMaxLength(32);
        deviceBox.setValue(msg.linkedDevice());
        addRenderableWidget(deviceBox);

        addRenderableWidget(Button.builder(Component.literal("▾"), b -> {
            var devs = msg.devices();
            if (devs.isEmpty()) return;
            int idx = devs.indexOf(deviceBox.getValue().trim());
            deviceBox.setValue(devs.get((idx + 1) % devs.size()));
        }).bounds(x + 210, y + 25, 22, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Auto-Detect"), b ->
            StartupSequencer.sendMasterAction(msg.pos(), MasterAction.AUTO_DETECT, deviceBox.getValue().trim(), sequentialMode, hotRestartMode)
        ).bounds(x + 236, y + 25, 112, 20).build());

        addRenderableWidget(Button.builder(Component.literal(sequentialMode ? "Seq: ON" : "Seq: PAR"), b -> {
            sequentialMode = !sequentialMode;
            b.setMessage(Component.literal(sequentialMode ? "Seq: ON" : "Seq: PAR"));
            StartupSequencer.sendMasterAction(msg.pos(), MasterAction.SAVE, deviceBox.getValue().trim(), sequentialMode, hotRestartMode);
        }).bounds(x + 12, y + 50, 74, 18).build());

        addRenderableWidget(Button.builder(Component.literal(hotRestartMode ? "Hot Start" : "Cold Start"), b -> {
            hotRestartMode = !hotRestartMode;
            b.setMessage(Component.literal(hotRestartMode ? "Hot Start" : "Cold Start"));
            StartupSequencer.sendMasterAction(msg.pos(), MasterAction.SAVE, deviceBox.getValue().trim(), sequentialMode, hotRestartMode);
        }).bounds(x + 90, y + 50, 78, 18).build());

        addRenderableWidget(Button.builder(Component.literal("Lamp Test"), b ->
            StartupSequencer.sendMasterAction(msg.pos(), MasterAction.LAMP_TEST, deviceBox.getValue().trim(), sequentialMode, hotRestartMode)
        ).bounds(x + 172, y + 50, 68, 18).build());

        addRenderableWidget(Button.builder(Component.literal(msg.lotoLockout() ? "LOTO: ON" : "LOTO: OFF"), b ->
            StartupSequencer.sendMasterAction(msg.pos(), MasterAction.TOGGLE_LOTO, deviceBox.getValue().trim(), sequentialMode, hotRestartMode)
        ).bounds(x + 244, y + 50, 60, 18).build());

        addRenderableWidget(Button.builder(Component.literal("Reset"), b ->
            StartupSequencer.sendMasterAction(msg.pos(), MasterAction.RESET, deviceBox.getValue().trim(), sequentialMode, hotRestartMode)
        ).bounds(x + 308, y + 50, 40, 18).build());

        addRenderableWidget(Button.builder(Component.literal("MASTER RELEASE"), b ->
            StartupSequencer.sendMasterAction(msg.pos(), MasterAction.RELEASE, deviceBox.getValue().trim(), sequentialMode, hotRestartMode)
        ).bounds(x + 12, y + 242, 160, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("ied.mp.save"), b -> {
            StartupSequencer.sendMasterAction(msg.pos(), MasterAction.SAVE, deviceBox.getValue().trim(), sequentialMode, hotRestartMode);
            onClose();
        }).bounds(x + 268, y + 242, 80, 20).build());
    }

    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int x = (width - 360) / 2, y = (height - 270) / 2;
        g.fill(x, y, x + 360, y + 270, 0xea12181d);
        int topCol = msg.lotoLockout() ? 0xffaa00ff : msg.masterReleased() ? 0xff00e676 : 0xffffab00;
        g.fill(x, y, x + 360, y + 2, topCol);
        g.drawCenteredString(font, title, x + 180, y + 8, 0xe6f2f6);

        int rowY = y + 74;
        var stages = msg.stages();
        if (stages.isEmpty()) {
            g.drawString(font, "Nenhum módulo de etapa encostado ao console.", x + 14, rowY + 6, 0x9bb2bc, false);
        } else {
            for (int i = 0; i < Math.min(5, stages.size()); i++) {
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
                if (line.length() > 54) line = line.substring(0, 54);
                g.drawString(font, line, x + 14, rowY + i * 13, col, false);
            }
        }

        // Key / Window / Status line
        String keyInfo = msg.boundKeySerial().isEmpty() ? "Chave: Livre" : "Chave: " + msg.boundKeySerial();
        String winInfo = msg.windowSecondsLeft() > 0 ? (" | Janela: " + msg.windowSecondsLeft() + "s") : "";
        g.drawString(font, keyInfo + winInfo, x + 14, y + 144, 0xffd54f, false);

        String status = msg.lotoLockout() ? "LOTO ATIVO (MANUTENÇÃO)"
            : (msg.masterPermissive() && msg.masterReleased()) ? "MASTER PERMISSIVE: LIBERADO"
            : "BLOQUEADO: " + msg.blockingReason();
        if (status.length() > 54) status = status.substring(0, 54);
        g.drawString(font, status, x + 14, y + 156, msg.masterReleased() ? 0x00ff66 : 0xffcc80, false);

        // Audit Log footer box
        g.fill(x + 12, y + 170, x + 348, y + 236, 0x990a0e12);
        g.drawString(font, "LOG DE AUDITORIA:", x + 16, y + 173, 0x78909c, false);
        var logs = msg.auditLog();
        for (int i = 0; i < Math.min(4, logs.size()); i++) {
            String l = logs.get(i);
            if (l.length() > 54) l = l.substring(0, 54);
            g.drawString(font, l, x + 16, y + 185 + i * 11, 0xb0bec5, false);
        }

        super.render(g, mx, my, pt);
    }

    @Override public boolean isPauseScreen() { return false; }
}
