package io.github.jvfl2006.industrialelectrodynamics;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * HBM-inspired RBMK Rod Selector GUI:
 * - Control rods are large, prominent, and easy to click/drag-select.
 * - Fuel, Boiler, and Moderator columns are minimized into compact spatial markers.
 * - Selection is saved to the panel and controlled physically by RbmkRodRotorBlock.
 */
public final class RbmkRodConsoleScreen extends Screen {
    private static final String[] COLOR_NAMES = {"RED", "YEL", "GRN", "BLU", "PRP"};
    private static final int[] COLOR_HEX = {0xffff3d3d, 0xffffd600, 0xff00e676, 0xff29b6f6, 0xffd500f9};

    private final RbmkRodConsoleBlock.OpenScreen init;
    private final byte[] selected = new byte[225];
    private final byte[] rodColors = new byte[225];
    private final byte[] customColors = new byte[225];
    private int gx, gy;
    private final int cellSize = 14;
    private boolean dragging = false;
    private byte dragPaint = 1;

    RbmkRodConsoleScreen(RbmkRodConsoleBlock.OpenScreen init) {
        super(Component.literal("Seletor de Barras RBMK"));
        this.init = init;
        System.arraycopy(init.selected(), 0, selected, 0, 225);
        System.arraycopy(init.rodColors(), 0, rodColors, 0, 225);
        System.arraycopy(init.customColors(), 0, customColors, 0, 225);
    }

    @Override
    protected void init() {
        int cx = width / 2, cy = height / 2;
        gx = cx - (15 * cellSize) / 2 - 48;
        gy = cy - (15 * cellSize) / 2;
        int sx = gx + 15 * cellSize + 10;

        boolean editable = !init.locked();
        addRenderableWidget(Button.builder(Component.literal("Todas"), b -> {
            for (int i = 0; i < 225; i++) if (init.colTypes()[i] == RbmkRodConsoleBlock.COL_ROD) selected[i] = 1;
        }).bounds(sx, gy, 84, 17).build()).active = editable;

        addRenderableWidget(Button.builder(Component.literal("Nenhuma"), b -> Arrays.fill(selected, (byte) 0))
            .bounds(sx, gy + 18, 84, 17).build()).active = editable;

        addRenderableWidget(Button.builder(Component.literal("Inverter"), b -> {
            for (int i = 0; i < 225; i++) {
                if (init.colTypes()[i] == RbmkRodConsoleBlock.COL_ROD) selected[i] = (byte) (selected[i] == 0 ? 1 : 0);
            }
        }).bounds(sx, gy + 36, 84, 17).build()).active = editable;

        // HBM Color Group Selectors (toggle selection by group)
        for (int c = 0; c < 5; c++) {
            int colorIdx = c;
            addRenderableWidget(Button.builder(Component.literal("  Grp " + COLOR_NAMES[c]), b -> {
                for (int i = 0; i < 225; i++) {
                    if (init.colTypes()[i] == RbmkRodConsoleBlock.COL_ROD && rodColors[i] == colorIdx) {
                        selected[i] = (byte) (selected[i] == 0 ? 1 : 0);
                    }
                }
            }).bounds(sx, gy + 58 + c * 18, 84, 17).build()).active = editable;
        }

        // Assign color group to currently selected rods
        for (int c = 0; c < 5; c++) {
            int colorIdx = c;
            String shortName = COLOR_NAMES[c].substring(0, 1);
            addRenderableWidget(Button.builder(Component.literal(shortName), b -> {
                for (int i = 0; i < 225; i++) {
                    if (init.colTypes()[i] == RbmkRodConsoleBlock.COL_ROD && selected[i] != 0) {
                        customColors[i] = (byte) colorIdx;
                        rodColors[i] = (byte) colorIdx;
                    }
                }
            }).bounds(sx + c * 17, gy + 162, 16, 16).build()).active = editable;
        }

        addRenderableWidget(Button.builder(Component.literal("Reset HBM"), b -> {
            for (int i = 0; i < 225; i++) {
                if (init.colTypes()[i] == RbmkRodConsoleBlock.COL_ROD && selected[i] != 0) {
                    customColors[i] = -1;
                    rodColors[i] = init.rodColors()[i];
                }
            }
        }).bounds(sx, gy + 180, 84, 16).build()).active = editable;

        Button saveBtn = addRenderableWidget(Button.builder(Component.literal("Salvar"), b -> {
            RbmkRodConsoleBlock.sendSaveSelection(init.masterPos(), selected, customColors);
            onClose();
        }).bounds(sx, gy + 199, 84, 20).build());
        saveBtn.active = editable;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        if (super.mouseClicked(mx, my, btn)) return true;
        if (init.locked()) return false;
        int idx = cellAt(mx, my);
        if (idx >= 0 && init.colTypes()[idx] == RbmkRodConsoleBlock.COL_ROD) {
            dragPaint = (byte) (selected[idx] == 0 ? 1 : 0);
            selected[idx] = dragPaint;
            dragging = true;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int btn, double dx, double dy) {
        if (dragging && !init.locked()) {
            int idx = cellAt(mx, my);
            if (idx >= 0 && init.colTypes()[idx] == RbmkRodConsoleBlock.COL_ROD) {
                selected[idx] = dragPaint;
            }
            return true;
        }
        return super.mouseDragged(mx, my, btn, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int btn) {
        dragging = false;
        return super.mouseReleased(mx, my, btn);
    }

    private int cellAt(double mx, double my) {
        if (mx < gx || mx >= gx + 15 * cellSize || my < gy || my >= gy + 15 * cellSize) return -1;
        int col = (int) ((mx - gx) / cellSize);
        int row = (int) ((my - gy) / cellSize);
        return row * 15 + col;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        renderBackground(g);
        g.fill(gx - 10, gy - 24, gx + 15 * cellSize + 104, gy + 15 * cellSize + 16, 0xee0c1217);
        g.renderOutline(gx - 10, gy - 24, 15 * cellSize + 114, 15 * cellSize + 40, 0xff37474f);
        int selCnt = RbmkRodConsoleBlock.countSelected(selected);
        String hdr = title.getString() + " [SEL: " + selCnt + "]" + (init.locked() ? " [BLOQUEADO]" : "");
        g.drawString(font, hdr, gx, gy - 15, init.locked() ? 0xffff5252 : 0xff00e5ff, false);

        int sx = gx + 15 * cellSize + 10;
        g.drawString(font, "Pintar Sel.:", sx, gy + 151, 0xffb0bec5, false);

        for (int r = 0; r < 15; r++) {
            for (int c = 0; c < 15; c++) {
                int idx = r * 15 + c;
                int x0 = gx + c * cellSize, y0 = gy + r * cellSize;
                byte t = init.colTypes()[idx];
                if (t == RbmkRodConsoleBlock.COL_EMPTY) {
                    g.fill(x0 + 5, y0 + 5, x0 + 9, y0 + 9, 0xff11181e);
                    continue;
                }
                if (t == RbmkRodConsoleBlock.COL_ROD) {
                    boolean sel = selected[idx] != 0;
                    int rCol = COLOR_HEX[Math.max(0, Math.min(4, rodColors[idx]))];
                    g.fill(x0 + 1, y0 + 1, x0 + cellSize - 1, y0 + cellSize - 1, sel ? 0xffffea00 : rCol);
                    g.fill(x0 + 2, y0 + 2, x0 + cellSize - 2, y0 + cellSize - 2, sel ? 0xff1f1900 : 0xff0a1015);
                    int lvl = init.colLevels()[idx] & 0xFF;
                    int barH = Math.max(2, Math.round((cellSize - 4) * (lvl / 100f)));
                    g.fill(x0 + 2, y0 + cellSize - 2 - barH, x0 + cellSize - 2, y0 + cellSize - 2, rCol);
                } else {
                    // Minimized non-rod reference marker
                    int refCol = switch (t) {
                        case RbmkRodConsoleBlock.COL_FUEL -> 0xffef6c00;
                        case RbmkRodConsoleBlock.COL_BOILER -> 0xff0277bd;
                        default -> 0xff455a64;
                    };
                    g.fill(x0 + 4, y0 + 4, x0 + cellSize - 4, y0 + cellSize - 4, refCol);
                }
            }
        }
        super.render(g, mouseX, mouseY, partial);

        // Draw crisp color swatches on group buttons and paint swatches
        for (int c = 0; c < 5; c++) {
            g.fill(sx + 4, gy + 58 + c * 18 + 4, sx + 12, gy + 58 + c * 18 + 13, COLOR_HEX[c]);
            g.fill(sx + c * 17 + 2, gy + 162 + 12, sx + c * 17 + 14, gy + 162 + 15, COLOR_HEX[c]);
        }

        int hover = cellAt(mouseX, mouseY);
        if (hover >= 0 && init.colTypes()[hover] != RbmkRodConsoleBlock.COL_EMPTY) {
            byte t = init.colTypes()[hover];
            int cx = (hover % 15) - 7, cz = (hover / 15) - 7;
            List<Component> tip = new ArrayList<>();
            String typeName = switch (t) {
                case RbmkRodConsoleBlock.COL_ROD -> "Barra de Controle (ROD)";
                case RbmkRodConsoleBlock.COL_FUEL -> "Canal de Combustível";
                case RbmkRodConsoleBlock.COL_BOILER -> "Boiler de Vapor";
                default -> "Moderador / Estrutura";
            };
            tip.add(Component.literal(typeName + " [" + cx + ", " + cz + "]"));
            if (t == RbmkRodConsoleBlock.COL_ROD) {
                int lvl = init.colLevels()[hover] & 0xFF;
                String grp = COLOR_NAMES[Math.max(0, Math.min(4, rodColors[hover]))];
                tip.add(Component.literal("Abertura: " + lvl + "% | Grupo: " + grp));
                tip.add(Component.literal(selected[hover] != 0 ? "Selecionada (clique/arraste para desmarcar)" : "Clique/arraste para selecionar"));
            }
            int approxTemp = (init.colHeats()[hover] & 0xFF) * 15;
            tip.add(Component.literal("Temp. aprox.: ~" + approxTemp + " °C"));
            g.renderComponentTooltip(font, tip, mouseX, mouseY);
        }
    }

    @Override public boolean isPauseScreen() { return false; }
}
