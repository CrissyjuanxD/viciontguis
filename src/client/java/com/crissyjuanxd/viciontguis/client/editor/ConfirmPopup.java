package com.crissyjuanxd.viciontguis.client.editor;

import net.minecraft.client.input.KeyInput;

/** Una pregunta con dos o tres botones. */
final class ConfirmPopup extends Popup {
    private final String text, yes, other;
    private final Runnable onYes, onOther;

    ConfirmPopup(String title, String text, String yes, Runnable onYes) { this(title, text, yes, onYes, null, null); }

    ConfirmPopup(String title, String text, String yes, Runnable onYes, String other, Runnable onOther) {
        super(title, onOther == null ? 260 : 340, 92);
        this.text = text;
        this.yes = yes;
        this.onYes = onYes;
        this.other = other;
        this.onOther = onOther;
    }

    @Override
    boolean key(KeyInput input) {
        if (!input.isEnter()) return false;
        close();
        onYes.run();
        return true;
    }

    @Override
    void draw(Ui ui) {
        ui.wrapped(text, x + 10, y + 24, w - 20, Ui.TEXT);
        int n = other == null ? 2 : 3, bw = (w - 16 - (n - 1) * 4) / n, bx = x + 8, by = y + h - 23;
        if (ui.button(null, yes, bx, by, bw, 16, true, null)) {
            close();
            onYes.run();
        }
        if (other != null && ui.button(null, other, bx + bw + 4, by, bw, 16, false, null)) {
            close();
            onOther.run();
        }
        if (ui.button(null, "Cancelar", bx + (bw + 4) * (n - 1), by, bw, 16, false, null)) close();
    }
}
