package io.github.jvfl2006.industrialelectrodynamics;

import io.github.jvfl2006.industrialelectrodynamics.SignalLampBlock.MiniButton;
import io.github.jvfl2006.industrialelectrodynamics.SignalLampBlock.OpenScreen;
import io.github.jvfl2006.industrialelectrodynamics.SignalLampBlock.SaveConfig;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

final class SignalLampScreen extends Screen {
    final BlockPos pos;
    private final OpenScreen initial;
    private final List<String> devices;
    private List<String> metrics, actions;
    private final MiniButton[] buttons = new MiniButton[SignalLampBlock.MAX_BUTTONS];

    private int colorIdx, animMode, buttonCount, presetIdx = 0, selectedBtn = 0, btnPresetIdx = 0;
    private boolean geq, invert;
    private EditBox labelBox, devBox, metBox, thrBox, btnLblBox, btnDevBox, btnActBox;
    private Button cmpBtn, colBtn, animBtn, invBtn, cntBtn, btnSelBtn, btnColBtn;

    SignalLampScreen(OpenScreen msg) {
        super(Component.translatable("block.industrialelectrodynamics.signal_lamp"));
        this.pos = msg.pos();
        this.initial = msg;
        this.devices = msg.devices();
        this.metrics = msg.metrics();
        this.actions = msg.actions();
        this.colorIdx = msg.colorIdx();
        this.animMode = msg.animMode();
        this.geq = msg.geq();
        this.invert = msg.invert();
        this.buttonCount = msg.buttonCount();
        for (int i = 0; i < SignalLampBlock.MAX_BUTTONS; i++) {
            this.buttons[i] = i < msg.buttons().size() ? msg.buttons().get(i) : MiniButton.def(i);
        }
    }

    void receiveInfo(SignalLampBlock.DeviceInfo pkt) {
        this.metrics = pkt.metrics();
        this.actions = pkt.actions();
    }

    @Override protected void init() {
        int x = (width - 330) / 2, y = (height - 268) / 2;

        // Preset selector + Label
        addRenderableWidget(Button.builder(Component.literal("Preset: " + SignalLampBlock.LAMP_PRESETS[presetIdx].name()), b -> {
            presetIdx = (presetIdx + 1) % SignalLampBlock.LAMP_PRESETS.length;
            var p = SignalLampBlock.LAMP_PRESETS[presetIdx];
            b.setMessage(Component.literal("Preset: " + p.name()));
            labelBox.setValue(p.name());
            metBox.setValue(p.metric());
            geq = p.geq(); cmpBtn.setMessage(Component.literal(geq ? ">=" : "<="));
            thrBox.setValue(Double.toString(p.threshold()));
            colorIdx = p.colorIdx(); colBtn.setMessage(Component.literal("Cor: " + SignalLampBlock.COLOR_NAMES[colorIdx]));
            animMode = p.animMode(); animBtn.setMessage(Component.literal("Anim: " + SignalLampBlock.ANIM_NAMES[animMode]));
        }).bounds(x + 10, y + 24, 195, 18).build());

        labelBox = new EditBox(font, x + 210, y + 24, 110, 18, Component.literal("Label"));
        labelBox.setMaxLength(20);
        labelBox.setValue(initial.label());
        addRenderableWidget(labelBox);

        // Device + Metric + Comparator + Threshold
        devBox = new EditBox(font, x + 10, y + 48, 284, 18, Component.literal("Device"));
        devBox.setMaxLength(32);
        devBox.setValue(initial.device());
        addRenderableWidget(devBox);

        addRenderableWidget(Button.builder(Component.literal("▾"), b -> {
            if (devices.isEmpty()) return;
            int idx = devices.indexOf(devBox.getValue().trim());
            String next = devices.get((idx + 1) % devices.size());
            devBox.setValue(next);
            SignalLampBlock.queryDevice(pos, next);
        }).bounds(x + 298, y + 47, 22, 20).build());

        metBox = new EditBox(font, x + 10, y + 72, 165, 18, Component.literal("Metric"));
        metBox.setMaxLength(48);
        metBox.setValue(initial.metric());
        addRenderableWidget(metBox);

        addRenderableWidget(Button.builder(Component.literal("▾"), b -> {
            if (metrics.isEmpty()) return;
            int idx = metrics.indexOf(metBox.getValue().trim());
            metBox.setValue(metrics.get((idx + 1) % metrics.size()));
        }).bounds(x + 179, y + 71, 22, 20).build());

        cmpBtn = addRenderableWidget(Button.builder(Component.literal(geq ? ">=" : "<="), b -> {
            geq = !geq;
            b.setMessage(Component.literal(geq ? ">=" : "<="));
        }).bounds(x + 206, y + 71, 34, 20).build());

        thrBox = new EditBox(font, x + 244, y + 72, 76, 18, Component.literal("Threshold"));
        thrBox.setMaxLength(16);
        thrBox.setValue(Double.toString(initial.threshold()));
        addRenderableWidget(thrBox);

        // Color + Animation + Invert
        colBtn = addRenderableWidget(Button.builder(Component.literal("Cor: " + SignalLampBlock.COLOR_NAMES[colorIdx]), b -> {
            colorIdx = (colorIdx + 1) % SignalLampBlock.COLORS.length;
            b.setMessage(Component.literal("Cor: " + SignalLampBlock.COLOR_NAMES[colorIdx]));
        }).bounds(x + 10, y + 96, 102, 20).build());

        animBtn = addRenderableWidget(Button.builder(Component.literal("Anim: " + SignalLampBlock.ANIM_NAMES[animMode]), b -> {
            animMode = (animMode + 1) % SignalLampBlock.ANIM_NAMES.length;
            b.setMessage(Component.literal("Anim: " + SignalLampBlock.ANIM_NAMES[animMode]));
        }).bounds(x + 116, y + 96, 126, 20).build());

        invBtn = addRenderableWidget(Button.builder(Component.literal(invert ? "Inv: SIM" : "Inv: NÃO"), b -> {
            invert = !invert;
            b.setMessage(Component.literal(invert ? "Inv: SIM" : "Inv: NÃO"));
        }).bounds(x + 246, y + 96, 74, 20).build());

        // Optional Mini Buttons Section (0..4)
        cntBtn = addRenderableWidget(Button.builder(Component.literal("Botões Extra: " + buttonCount), b -> {
            saveCurrentButton();
            buttonCount = (buttonCount + 1) % (SignalLampBlock.MAX_BUTTONS + 1);
            b.setMessage(Component.literal("Botões Extra: " + buttonCount));
        }).bounds(x + 10, y + 126, 120, 20).build());

        btnSelBtn = addRenderableWidget(Button.builder(Component.literal("Edit Botão #" + (selectedBtn + 1)), b -> {
            saveCurrentButton();
            selectedBtn = (selectedBtn + 1) % SignalLampBlock.MAX_BUTTONS;
            b.setMessage(Component.literal("Edit Botão #" + (selectedBtn + 1)));
            loadSelectedButton();
        }).bounds(x + 134, y + 126, 94, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Preset Botão"), b -> {
            btnPresetIdx = (btnPresetIdx + 1) % SignalLampBlock.BTN_PRESETS.length;
            var bp = SignalLampBlock.BTN_PRESETS[btnPresetIdx];
            btnLblBox.setValue(bp.label());
            btnActBox.setValue(bp.action());
            buttons[selectedBtn] = new MiniButton(bp.label(), btnDevBox.getValue().trim(), bp.action(), bp.colorIdx());
            btnColBtn.setMessage(Component.literal(SignalLampBlock.COLOR_NAMES[bp.colorIdx()]));
        }).bounds(x + 232, y + 126, 88, 20).build());

        btnLblBox = new EditBox(font, x + 10, y + 152, 76, 18, Component.literal("BtnLabel"));
        btnLblBox.setMaxLength(10);
        addRenderableWidget(btnLblBox);

        btnColBtn = addRenderableWidget(Button.builder(Component.empty(), b -> {
            int nextCol = (buttons[selectedBtn].colorIdx() + 1) % SignalLampBlock.COLORS.length;
            buttons[selectedBtn] = new MiniButton(btnLblBox.getValue().trim(), btnDevBox.getValue().trim(), btnActBox.getValue().trim(), nextCol);
            b.setMessage(Component.literal(SignalLampBlock.COLOR_NAMES[nextCol]));
        }).bounds(x + 90, y + 151, 80, 20).build());

        btnDevBox = new EditBox(font, x + 174, y + 152, 120, 18, Component.literal("BtnDevice"));
        btnDevBox.setMaxLength(32);
        addRenderableWidget(btnDevBox);

        addRenderableWidget(Button.builder(Component.literal("▾"), b -> {
            if (devices.isEmpty()) return;
            int idx = devices.indexOf(btnDevBox.getValue().trim());
            String next = devices.get((idx + 1) % devices.size());
            btnDevBox.setValue(next);
            SignalLampBlock.queryDevice(pos, next);
        }).bounds(x + 298, y + 151, 22, 20).build());

        btnActBox = new EditBox(font, x + 10, y + 176, 284, 18, Component.literal("BtnAction"));
        btnActBox.setMaxLength(64);
        addRenderableWidget(btnActBox);

        addRenderableWidget(Button.builder(Component.literal("▾"), b -> {
            if (actions.isEmpty()) return;
            int idx = actions.indexOf(btnActBox.getValue().trim());
            btnActBox.setValue(actions.get((idx + 1) % actions.size()));
        }).bounds(x + 298, y + 175, 22, 20).build());

        addRenderableWidget(Button.builder(Component.translatable("ied.mp.save"), b -> {
            saveCurrentButton();
            double thr = 1.0;
            try { thr = Double.parseDouble(thrBox.getValue().replace(',', '.').trim()); } catch (NumberFormatException ignored) {}
            SignalLampBlock.submitSave(new SaveConfig(pos, labelBox.getValue(), devBox.getValue(), metBox.getValue(),
                geq, thr, colorIdx, animMode, invert, buttonCount, Arrays.asList(buttons)));
            onClose();
        }).bounds(x + 230, y + 238, 90, 20).build());

        loadSelectedButton();
    }

    private void saveCurrentButton() {
        buttons[selectedBtn] = new MiniButton(btnLblBox.getValue().trim(), btnDevBox.getValue().trim(),
            btnActBox.getValue().trim(), buttons[selectedBtn].colorIdx());
    }

    private void loadSelectedButton() {
        var mb = buttons[selectedBtn];
        btnLblBox.setValue(mb.label());
        btnDevBox.setValue(mb.device());
        btnActBox.setValue(mb.action());
        btnColBtn.setMessage(Component.literal(SignalLampBlock.COLOR_NAMES[Math.floorMod(mb.colorIdx(), SignalLampBlock.COLORS.length)]));
    }

    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int x = (width - 330) / 2, y = (height - 268) / 2;
        g.fill(x, y, x + 330, y + 268, 0xe8131a1f);
        g.fill(x, y, x + 330, y + 2, 0xff000000 | SignalLampBlock.COLORS[colorIdx]);
        g.drawCenteredString(font, title, x + 165, y + 8, 0xe6f2f6);
        g.drawString(font, "Botão Device vazio = usa o mesmo Device da lâmpada", x + 10, y + 202, 0x78909c, false);
        g.drawString(font, "Device/Métrica vazios = acende com Redstone", x + 10, y + 214, 0x607d8b, false);
        super.render(g, mx, my, pt);
    }

    @Override public boolean isPauseScreen() { return false; }
}
