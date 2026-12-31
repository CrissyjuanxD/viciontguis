package com.crissyjuanxd.viciontguis.client.editor;

import net.minecraft.client.input.KeyInput;

/** Una ventana encima de lo demás. Mientras está abierta, lo de abajo no recibe el ratón. */
abstract class Popup {
    protected EditorScreen screen;
    protected String title;
    int x = -1, y = -1, w, h;
    boolean closed;
    /** Un menú pequeño: se cierra al hacer clic fuera. */
    boolean light;

    Popup(String title, int w, int h) {
        this.title = title;
        this.w = w;
        this.h = h;
    }

    abstract void draw(Ui ui);

    /** true si esa tecla ya hizo algo aquí. */
    boolean key(KeyInput input) { return false; }

    void close() { closed = true; }

    void removed() {}

    final void render(Ui ui) {
        if (!light) {
            w = Math.min(w, ui.w - 8);
            h = Math.min(h, ui.h - 8);
            x = (ui.w - w) / 2;
            y = (ui.h - h) / 2;
            ui.fill(0, 0, ui.w, ui.h, 0x90070410);
        } else {
            x = Math.clamp(x, 2, Math.max(2, ui.w - w - 2));
            y = Math.clamp(y, 2, Math.max(2, ui.h - h - 2));
        }
        ui.box(x, y, w, h, light ? 0xFC160E22 : 0xFF140C1E, light ? Ui.ACCENT : 0xFF6B3FA8);
        if (title != null) {
            ui.fill(x + 1, y + 1, w - 2, 15, 0xFF221532);
            ui.text(title, x + 6, y + 5, w - 26, Ui.TEXT);
            if (ui.bare(Icon.CLOSE, x + w - 14, y + 4, Ui.SOFT, "Cerrar")) close();
        }
        draw(ui);
        if (light && ui.press(0, 0, ui.w, ui.h) && !ui.hover(x, y, w, h)) close();
    }
}
