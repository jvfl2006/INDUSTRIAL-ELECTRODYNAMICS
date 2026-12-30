package io.github.jvfl2006.industrialelectrodynamics;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

final class SynchronizerScreen extends Screen {
    private static final String[] KEYS = {"vLimit", "hzLimit", "angleLimit", "stableLimit"};
    private static final String[] LABELS = {"delta_v", "delta_hz", "angle_deg", "hold"};
    private static final double[] SIN24 = new double[24], COS24 = new double[24];
    static {
        for (int i = 0; i < 24; i++) {
            double r = Math.toRadians(i * 15.0);
            SIN24[i] = Math.sin(r);
            COS24[i] = Math.cos(r);
        }
    }

    private final BlockPos pos;
    private CompoundTag data;
    private int x, y, ticks, sinceReply;
    private double smoothAngle;
    private EditBox[] fields;
    private Button close, arm, open, reset, apply;
    private String error = "";

    private static String t(String key, Object... args) {
        return Component.translatable("ied.sync.ui." + key, args).getString();
    }

    private boolean fresh() { return sinceReply <= 100; }

    SynchronizerScreen(BlockPos p, CompoundTag d) {
        super(Component.literal(t("title")));
        pos = p;
        data = d;
        smoothAngle = d.getDouble("angle");
    }

    static void receive(LabNetwork.Panel m) {
        var mc = Minecraft.getInstance();
        if (m.open()) {
            mc.setScreen(new SynchronizerScreen(m.pos(), m.data()));
        } else if (mc.screen instanceof SynchronizerScreen s && s.pos.equals(m.pos())) {
            s.data = m.data();
            s.sinceReply = 0;
            s.smoothAngle = m.data().getDouble("angle");
            s.refresh();
        }
    }

    private Button b(String s, int dx, int dy, int w, Runnable r) {
        return addRenderableWidget(Button.builder(Component.literal(s), q -> r.run()).bounds(x + dx, y + dy, w, 18).build());
    }

    @Override protected void init() {
        x = (width - 420) / 2;
        y = (height - 270) / 2;
        boolean edit = data.getBoolean("editable");
        fields = new EditBox[4];
        for (int j = 0; j < 4; j++) {
            var f = new EditBox(font, x + 8 + j * 102, y + 188, 96, 17, Component.literal(t(LABELS[j])));
            f.setValue(Double.toString(data.getDouble(KEYS[j])));
            f.setEditable(edit);
            fields[j] = addRenderableWidget(f);
        }
        close = b(t("close"), 8, 214, 95, () -> cmd("close"));
        arm = b(t("arm"), 108, 214, 100, () -> cmd("arm"));
        open = b(t("open"), 213, 214, 95, () -> cmd("open"));
        reset = b(t("reset"), 313, 214, 99, () -> cmd("reset"));
        apply = b(t("limits"), 8, 242, 140, () -> {
            try {
                var tag = new CompoundTag();
                for (int j = 0; j < 4; j++) tag.putDouble(KEYS[j], Double.parseDouble(fields[j].getValue().replace(',', '.')));
                LabNetwork.request(pos, true, tag);
                error = "";
            } catch (IllegalArgumentException ex) {
                error = t("invalid");
            }
        });
        b(t("close_ui"), 332, 242, 80, this::onClose);
        refresh();
    }

    private void cmd(String key) {
        if (!fresh() || !data.getBoolean("editable") || (data.getBoolean("numericalSuspended") && !key.equals("open"))) return;
        var tag = new CompoundTag();
        tag.putBoolean(key, true);
        LabNetwork.request(pos, true, tag);
    }

    private void refresh() {
        if (close == null) return;
        boolean edit = fresh() && data.getBoolean("editable");
        boolean safe = edit && !data.getBoolean("numericalSuspended");
        close.active = safe && data.getBoolean("ready") && !data.getBoolean("closed");
        arm.active = safe && !data.getBoolean("closed") && data.getString("fault").isEmpty();
        open.active = edit;
        reset.active = apply.active = safe;
        for (var field : fields) field.setEditable(safe);
    }

    private String n(String key) {
        return fresh() && !data.getBoolean("numericalSuspended") && data.contains(key, 99)
            ? String.format(Locale.ROOT, "%.2f", data.getDouble(key)) : "--";
    }

    private String n1(String key) {
        return fresh() && !data.getBoolean("numericalSuspended") && data.contains(key, 99)
            ? String.format(Locale.ROOT, "%.1f", data.getDouble(key)) : "--";
    }

    private void line(GuiGraphics g, String s, int dx, int dy, int color) {
        g.drawString(font, font.plainSubstrByWidth(s, 412 - dx), x + dx, y + dy, color, false);
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void tick() {
        super.tick();
        if (++sinceReply == 101) refresh();
        if (++ticks % 6 == 0) LabNetwork.request(pos, false, new CompoundTag());
        if (fresh() && data.getBoolean("measured") && !data.getBoolean("closed")) {
            smoothAngle = ((smoothAngle + data.getDouble("deltaHz") * 18.0 + 540.0) % 360.0) - 180.0;
        }
    }

    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        g.fill(x, y, x + 420, y + 270, 0xf0161f26);
        g.fill(x, y, x + 420, y + 22, 0xff28353e);
        g.fill(x, y, x + 420, y + 2, data.getBoolean("ready") ? 0xff00e676 : 0xff00e5ff);
        line(g, title.getString() + "  [3x4x3 HEAVY]", 8, 7, 0xffe6f2f6);

        // Animated Synchroscope Dial (left side)
        int cx = x + 68, cy = y + 88;
        g.fill(cx - 46, cy - 46, cx + 46, cy + 46, 0xff0d1317);
        boolean measured = fresh() && !data.getBoolean("numericalSuspended") && data.getBoolean("measured");
        boolean ready = data.getBoolean("ready");
        boolean closed = data.getBoolean("closed");
        double renderAng = measured && !closed ? ((smoothAngle + data.getDouble("deltaHz") * 18.0 * pt + 540.0) % 360.0) - 180.0 : data.getDouble("angle");
        for (int i = 0; i < 24; i++) {
            int px = cx + (int) Math.round(39 * SIN24[i]);
            int py = cy - (int) Math.round(39 * COS24[i]);
            int col = i == 0 ? 0xff00e676 : (i == 1 || i == 23) ? 0xffffb300 : 0xff455a64;
            if (measured && i != 0 && i != 1 && i != 23 && Math.abs(renderAng) >= 22) col = 0xffef5350;
            g.fill(px - 1, py - 1, px + 2, py + 2, col);
        }
        if (measured) {
            double rad = Math.toRadians(renderAng);
            int needleCol = ready ? 0xff69f0ae : 0xffffca28;
            for (int r = 0; r < 33; r++) {
                int px = cx + (int) Math.round(r * Math.sin(rad));
                int py = cy - (int) Math.round(r * Math.cos(rad));
                g.fill(px - 1, py - 1, px + 1, py + 1, needleCol);
            }
            g.fill(cx - 2, cy - 2, cx + 3, cy + 3, 0xffeceff1);
        }
        line(g, "0°", 64, 34, 0xff69f0ae);

        // 3 Synchronism Lamps below dial
        boolean lampsLit = measured && !closed && Math.abs(renderAng) > 10.0;
        for (int l = 0; l < 3; l++) {
            int lx = x + 38 + l * 26, ly = y + 142;
            g.fill(lx, ly, lx + 12, ly + 10, lampsLit ? 0xffffb300 : 0xff263238);
            g.drawString(font, "L" + (l + 1), lx + 1, ly + 1, lampsLit ? 0xff101418 : 0xff78909c, false);
        }

        // Right-side comprehensive telemetry
        line(g, t("generator") + n("generatorV") + " V / " + n("generatorHz") + " Hz", 132, 32, 0xffdce8ed);
        line(g, t("bus") + n("busV") + " V / " + n("busHz") + " Hz", 132, 46, 0xffdce8ed);
        line(g, t("angle") + n("angle") + "°" + t("slip") + n("deltaHz") + " Hz | dV: " + n1("deltaV") + " V", 132, 60, 0xffe9c575);
        line(g, t("sequence") + (data.getBoolean("sequenceMatch") ? t("match") : t("different")), 132, 74, 0xffa0b7c0);

        String st = !fresh() ? t("stale") : data.getBoolean("numericalSuspended") ? t("suspended")
            : closed ? t("closed") : ready ? t("ready") : data.getBoolean("armed") ? t("armed") : t("blocked");
        line(g, st + (data.getString("fault").isEmpty() ? "  |  " + t("window") + n("stable") + " s" : "  |  FAULT: " + data.getString("fault")),
            132, 88, ready || closed ? 0xff69f0ae : 0xffff8a65);

        line(g, "Fases (A/B/C): " + n1("ia") + " / " + n1("ib") + " / " + n1("ic") + " A  (Desbal: " + n1("unbalancePct") + "%)", 132, 108, 0xff80deea);
        double kw = data.contains("watts", 99) ? data.getDouble("watts") / 1000.0 : 0.0;
        line(g, String.format(Locale.ROOT, "Potencia: %.1f kW  |  Carga: %s%%  |  Manobras: %d",
            kw, n1("loadPct"), data.getInt("operations")), 132, 122, 0xffb2ebf2);
        line(g, "Camara SF6: " + n1("tempC") + " C  |  Perdas: " + n1("lossW") + " W (" + n1("lossJ") + " J)", 132, 136,
            data.getDouble("tempC") > 95 ? 0xffff5252 : 0xffa0b7c0);

        for (int j = 0; j < 4; j++) line(g, t(LABELS[j]), 8 + j * 102, 176, 0xffa0b7c0);
        if (!error.isEmpty()) line(g, error, 156, 247, 0xffff9985);
        super.render(g, mx, my, pt);
    }
}
