package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * Transparent borderless grab overlay for RbmkRodRotorBlock:
 * locks the cursor onto the rotor so moving the mouse left/right (or scrolling)
 * turns the 3D knob smoothly in real time. Click or ESC releases.
 */
public final class RbmkRodRotorGrabScreen extends Screen {
    private final RbmkRodRotorBlock.OpenGrab init;
    private double accumPct;
    private int lastSentPct;
    private double lastMouseX = Double.NaN;
    private long lastPacketMs = 0;

    RbmkRodRotorGrabScreen(RbmkRodRotorBlock.OpenGrab init) {
        super(Component.literal("Rotor RBMK"));
        this.init = init;
        this.accumPct = init.targetPct();
        this.lastSentPct = init.targetPct();
    }

    @Override
    protected void init() {
        long win = Minecraft.getInstance().getWindow().getWindow();
        GLFW.glfwSetInputMode(win, GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_DISABLED);
        lastMouseX = Double.NaN;
    }

    @Override
    public void removed() {
        long win = Minecraft.getInstance().getWindow().getWindow();
        GLFW.glfwSetInputMode(win, GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_NORMAL);
        int cur = (int) Math.round(accumPct);
        if (cur != lastSentPct) {
            RbmkRodRotorBlock.sendSetPct(init.pos(), cur);
            lastSentPct = cur;
        }
        super.removed();
    }

    @Override
    public void mouseMoved(double mx, double my) {
        if (Double.isNaN(lastMouseX)) {
            lastMouseX = mx;
            return;
        }
        double dx = mx - lastMouseX;
        lastMouseX = mx;
        if (Math.abs(dx) > 0.01) {
            adjust(dx * 0.25);
        }
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        adjust(delta > 0 ? 1.0 : -1.0);
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        onClose();
        return true;
    }

    private void adjust(double delta) {
        accumPct = Math.max(0.0, Math.min(100.0, accumPct + delta));
        int pct = (int) Math.round(accumPct);
        var lvl = Minecraft.getInstance().level;
        if (lvl != null && lvl.getBlockEntity(init.pos()) instanceof RbmkRodRotorBlock.Tile t) {
            t.targetPct = pct;
        }
        long now = System.currentTimeMillis();
        if (pct != lastSentPct && now - lastPacketMs >= 75) {
            RbmkRodRotorBlock.sendSetPct(init.pos(), pct);
            lastSentPct = pct;
            lastPacketMs = now;
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        // No dark background: keep full 3D view of the turning rotor block
        int pct = (int) Math.round(accumPct);
        String msg = "ROTOR: " + pct + "%  [" + init.selectedCount() + " barra(s)]  |  Mova o mouse para girar  |  Clique ou ESC para soltar";
        int w = font.width(msg) + 16;
        int x = (width - w) / 2;
        int y = height - 48;
        g.fill(x, y, x + w, y + 18, 0xc00c1217);
        g.renderOutline(x, y, w, 18, 0xff00e5ff);
        g.drawCenteredString(font, msg, width / 2, y + 5, 0x00e5ff);
    }

    @Override public boolean isPauseScreen() { return false; }
}
