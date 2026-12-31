package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class SecurityCardReaderScreen extends Screen {
    private final SecurityCardReaderBlock.OpenScreen init;
    private int role, mode;
    private boolean requireOwner;
    private Button roleBtn, modeBtn, ownerBtn;

    SecurityCardReaderScreen(SecurityCardReaderBlock.OpenScreen init) {
        super(Component.literal("Leitor de Cartão de Segurança"));
        this.init = init;
        this.role = init.role();
        this.mode = init.mode();
        this.requireOwner = init.requireOwner();
    }

    @Override
    protected void init() {
        int cx = width / 2, cy = height / 2;
        int w = 220, x = cx - w / 2, y = cy - 72;
        modeBtn = addRenderableWidget(Button.builder(Component.empty(), b -> {
            mode = (mode + 1) % 2;
            refreshLabels();
        }).bounds(x, y + 26, w, 20).build());

        roleBtn = addRenderableWidget(Button.builder(Component.empty(), b -> {
            role = (role + 1) % 3;
            refreshLabels();
        }).bounds(x, y + 50, w, 20).build());

        ownerBtn = addRenderableWidget(Button.builder(Component.empty(), b -> {
            requireOwner = !requireOwner;
            refreshLabels();
        }).bounds(x, y + 74, w, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Limpar Alvos (" + init.targetCount() + ")"), b -> {
            SecurityCardReaderBlock.sendClearTargets(init.pos());
            b.setMessage(Component.literal("Alvos Limpos (0)"));
            b.active = false;
        }).bounds(x, y + 102, 108, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Salvar"), b -> {
            SecurityCardReaderBlock.sendSave(init.pos(), role, mode, requireOwner);
            onClose();
        }).bounds(x + 112, y + 102, 108, 20).build());

        refreshLabels();
    }

    private void refreshLabels() {
        modeBtn.setMessage(Component.literal("Modo: " + (mode == KeypadSecurity.MODE_COMPLEMENT_2FA ? "DUPLO FATOR (2FA)" : "SUBSTITUTO")));
        roleBtn.setMessage(Component.literal("Função: " + KeypadSecurity.roleName(role)));
        ownerBtn.setMessage(Component.literal("Titular Único: " + (requireOwner ? "SIM" : "NÃO")));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        renderBackground(g);
        int cx = width / 2, cy = height / 2;
        g.fill(cx - 125, cy - 86, cx + 125, cy + 78, 0xee12191e);
        g.renderOutline(cx - 125, cy - 86, 250, 164, 0xff37474f);
        g.drawCenteredString(font, title, cx, cy - 76, 0x00e5ff);
        String cardTxt = init.inserted() ? ("Cartão: " + init.cardOwner() + " [" + init.cardSerial() + "]") : "Nenhum cartão inserido";
        g.drawCenteredString(font, cardTxt, cx, cy - 62, init.inserted() ? 0x69f0ae : 0x90a4ae);
        super.render(g, mouseX, mouseY, partial);
        String partnerTxt = init.partnerPos() != null ? ("Keypad 2FA: " + init.partnerPos().toShortString()) : "Sem Keypad 2FA vinculado";
        g.drawCenteredString(font, partnerTxt, cx, cy + 56, init.partnerPos() != null ? 0xffca28 : 0x78909c);
    }

    @Override public boolean isPauseScreen() { return false; }
}
