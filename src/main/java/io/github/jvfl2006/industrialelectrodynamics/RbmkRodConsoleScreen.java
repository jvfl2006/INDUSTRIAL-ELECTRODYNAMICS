package io.github.jvfl2006.industrialelectrodynamics;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class RbmkRodConsoleScreen extends Screen {
    private final RbmkRodConsoleBlock.OpenScreen init;
    private final byte[] groupMask = new byte[225];
    private int editGroup = 1; // 1..4
    private int gx, gy, cellSize = 11;
    private Button grpBtn;

    RbmkRodConsoleScreen(RbmkRodConsoleBlock.OpenScreen init) {
        super(Component.literal("RBMK Rod Control Console"));
        this.init = init;
        System.arraycopy(init.groupMask(), 0, groupMask, 0, 225);
    }

    @Override
    protected void init() {
        int cx = width / 2, cy = height / 2;
        gx = cx - (15 * cellSize) / 2 - 42;
        gy = cy - (15 * cellSize) / 2;

        int sx = gx + 15 * cellSize + 10;
        grpBtn = addRenderableWidget(Button.builder(Component.literal("Edit: GRP 1"), b -> {
            editGroup = (editGroup % 4) + 1;
            b.setMessage(Component.literal("Edit: GRP " + editGroup));
        }).bounds(sx, gy, 76, 18).build());

        int[] pcts = {0, 25, 50, 75, 100};
        for (int i = 0; i < pcts.length; i++) {
            int p = pcts[i];
            addRenderableWidget(Button.builder(Component.literal(p + "%"), b -> {
                RbmkRodConsoleBlock.sendAction(init.masterPos(), 0, p, null);
                onClose();
            }).bounds(sx, gy + 22 + i * 20, 76, 18).build());
        }

        addRenderableWidget(Button.builder(Component.literal("AZ-5 SCRAM"), b -> {
            RbmkRodConsoleBlock.sendAction(init.masterPos(), 2, 0, null);
            onClose();
        }).bounds(sx, gy + 124, 76, 18).build());

        addRenderableWidget(Button.builder(Component.literal("Salvar Grupos"), b -> {
            RbmkRodConsoleBlock.sendAction(init.masterPos(), 4, 0, groupMask);
            onClose();
        }).bounds(sx, gy + 146, 76, 18).build());
    }

    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        if (super.mouseClicked(mx, my, btn)) return true;
        if (mx >= gx && mx < gx + 15 * cellSize && my >= gy && my < gy + 15 * cellSize) {
            int col = (int) ((mx - gx) / cellSize);
            int row = (int) ((my - gy) / cellSize);
            int idx = row * 15 + col;
            if (init.colTypes()[idx] == RbmkRodConsoleBlock.COL_ROD) {
                groupMask[idx] ^= (byte) (1 << (editGroup - 1));
                return true;
            }
        }
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        renderBackground(g);
        g.fill(gx - 8, gy - 22, gx + 15 * cellSize + 94, gy + 15 * cellSize + 10, 0xee0d1318);
        g.renderOutline(gx - 8, gy - 22, 15 * cellSize + 102, 15 * cellSize + 32, 0xff37474f);
        g.drawString(font, title.getString() + (init.locked() ? " [LOCKED]" : ""), gx, gy - 14, init.locked() ? 0xffff5252 : 0xff00e5ff, false);

        for (int r = 0; r < 15; r++) {
            for (int c = 0; c < 15; c++) {
                int idx = r * 15 + c;
                int x0 = gx + c * cellSize, y0 = gy + r * cellSize;
                byte t = init.colTypes()[idx];
                int col = switch (t) {
                    case RbmkRodConsoleBlock.COL_ROD -> ((groupMask[idx] & (1 << (editGroup - 1))) != 0) ? 0xff00e676 : 0xff00acc1;
                    case RbmkRodConsoleBlock.COL_FUEL -> 0xffef6c00;
                    case RbmkRodConsoleBlock.COL_BOILER -> 0xff0277bd;
                    case RbmkRodConsoleBlock.COL_OTHER -> 0xff37474f;
                    default -> 0xff141c22;
                };
                g.fill(x0 + 1, y0 + 1, x0 + cellSize - 1, y0 + cellSize - 1, col);
            }
        }
        super.render(g, mouseX, mouseY, partial);
    }

    @Override public boolean isPauseScreen() { return false; }
}
