package com.crissyjuanxd.viciontguis.client.editor;

import com.crissyjuanxd.viciontguis.client.gui.engine.Colors;
import java.awt.Color;
import java.util.function.Consumer;

/** El selector de color. Cada cambio se ve al momento en la gui. */
final class ColorPopup extends Popup {
    private static final int[] BASIC = {
            0xFFFFFFFF, 0xFFBBBBBB, 0xFF777777, 0xFF333333, 0xFF000000, 0xFFFF5555, 0xFFFF7A2F, 0xFFFFAA00,
            0xFFFFE45C, 0xFFA8E05F, 0xFF55FF55, 0xFF2FD6A3, 0xFF55FFFF, 0xFF55AAFF, 0xFF5577FF, 0xFFB04DFF};
    private static final int SIDE = 96;

    private final Consumer<String> change;
    private float hue, sat, val, alpha;
    private String hex;
    private final boolean clear;

    /** clear: se puede dejar sin color. change recibe null en ese caso. */
    ColorPopup(int x, int y, String now, int fallback, boolean clear, Consumer<String> change) {
        super(null, 160, clear ? 176 : 160);
        this.x = x;
        this.y = y;
        this.change = change;
        this.clear = clear;
        light = true;
        set(Colors.parse(now, fallback));
        hex = Colors.write(color());
    }

    private void set(int argb) {
        float[] f = Color.RGBtoHSB(argb >> 16 & 0xFF, argb >> 8 & 0xFF, argb & 0xFF, null);
        // En gris no hay tono: se deja el que estaba para no saltar
        if (f[1] > 0.001f && f[2] > 0.001f) hue = f[0];
        sat = f[1];
        val = f[2];
        alpha = (argb >>> 24) / 255f;
    }

    private int color() { return Math.round(alpha * 255) << 24 | Colors.hsv(hue, sat, val) & 0xFFFFFF; }

    private void changed() {
        hex = Colors.write(color());
        change.accept(hex);
    }

    @Override
    void draw(Ui ui) {
        int sx = x + 6, sy = y + 6;
        for (int i = 0; i < SIDE; i += 2) ui.c.fillGradient(sx + i, sy, sx + i + 2, sy + SIDE, Colors.hsv(hue, i / (float) (SIDE - 2), 1f), 0xFF000000);
        if (ui.press(sx, sy, SIDE, SIDE)) ui.hold("color/sv");
        if (ui.holding("color/sv")) {
            sat = Math.clamp((ui.mx - sx) / (SIDE - 1), 0f, 1f);
            val = 1f - Math.clamp((ui.my - sy) / (SIDE - 1), 0f, 1f);
            changed();
        }
        int px = sx + Math.round(sat * (SIDE - 1)), py = sy + Math.round((1 - val) * (SIDE - 1));
        ui.c.drawStrokedRectangle(px - 3, py - 3, 7, 7, 0xFF000000);
        ui.c.drawStrokedRectangle(px - 2, py - 2, 5, 5, 0xFFFFFFFF);

        int bx = sx + SIDE + 6;
        for (int i = 0; i < SIDE; i += 2) ui.fill(bx, sy + i, 10, 2, Colors.hsv(i / (float) SIDE, 1f, 1f));
        if (ui.press(bx, sy, 10, SIDE)) ui.hold("color/h");
        if (ui.holding("color/h")) {
            hue = Math.clamp((ui.my - sy) / SIDE, 0f, 0.999f);
            changed();
        }
        ui.c.drawStrokedRectangle(bx - 1, sy + Math.round(hue * SIDE) - 1, 12, 3, 0xFFFFFFFF);

        int ax = bx + 15;
        checker(ui, ax, sy, 10, SIDE);
        ui.c.fillGradient(ax, sy, ax + 10, sy + SIDE, color() | 0xFF000000, color() & 0xFFFFFF);
        if (ui.hover(ax, sy, 10, SIDE)) ui.hint("Transparencia: " + Math.round(alpha * 100) + "%");
        if (ui.press(ax, sy, 10, SIDE)) ui.hold("color/a");
        if (ui.holding("color/a")) {
            alpha = 1f - Math.clamp((ui.my - sy) / (SIDE - 1), 0f, 1f);
            changed();
        }
        ui.c.drawStrokedRectangle(ax - 1, sy + Math.round((1 - alpha) * (SIDE - 1)) - 1, 12, 3, 0xFFFFFFFF);

        checker(ui, ax + 15, sy, 12, SIDE);
        ui.box(ax + 15, sy, 12, SIDE, color(), Ui.EDGE);

        int row = sy + SIDE + 6;
        String typed = ui.field("color/hex", hex, sx, row, 74, 13, "#FFFFFF");
        if (!typed.equals(hex)) {
            hex = typed;
            int c = Colors.parse(typed.startsWith("#") ? typed : "#" + typed, 0x01020304);
            if (c != 0x01020304) {
                set(c);
                change.accept(Colors.write(c));
            }
        }
        if (ui.button("Listo", x + w - 60, row, 54, 13)) close();
        row += 17;
        swatches(ui, sx, row);
        if (clear && ui.button("Sin color", sx, row + 28, w - 12, 13)) {
            change.accept(null);
            hex = null;
            close();
        }
    }

    static void checker(Ui ui, int x, int y, int w, int h) {
        ui.fill(x, y, w, h, 0xFF55496A);
        for (int i = 0; i < w; i += 4) for (int j = i / 4 % 2 * 4; j < h; j += 8) ui.fill(x + i, y + j, Math.min(4, w - i), Math.min(4, h - j), 0xFF332A42);
    }

    private void swatches(Ui ui, int sx, int row) {
        for (int i = 0; i < 32; i++) {
            int c = i < 16 ? BASIC[i] : i - 16 < Prefs.colors.size() ? Colors.parse(Prefs.colors.get(i - 16), 0) : 0;
            int bx = sx + i % 16 * 9, by = row + i / 16 * 10;
            if (i >= 16 && c == 0) { ui.c.drawStrokedRectangle(bx, by, 8, 8, 0xFF2C1D40); continue; }
            boolean over = ui.hover(bx, by, 9, 9);
            ui.box(bx, by, 8, 8, c, over ? 0xFFFFFFFF : 0xFF000000);
            if (ui.press(bx, by, 9, 9)) {
                float a = alpha;
                set(c);
                if (i < 16) alpha = a;
                changed();
            }
        }
    }

    @Override
    void removed() { if (hex != null) Prefs.color(Colors.write(color())); }
}
