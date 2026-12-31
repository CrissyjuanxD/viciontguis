package com.crissyjuanxd.viciontguis.client.editor;

import com.crissyjuanxd.viciontguis.client.gui.engine.Colors;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/** Los colores de una barra según lo llena que esté, de vacía a llena. */
final class ColorsPopup extends Popup {
    private final List<String> colors;
    private final BiConsumer<List<String>, Boolean> change;
    private boolean steps;

    ColorsPopup(String title, List<String> now, boolean steps, BiConsumer<List<String>, Boolean> change) {
        super(title, 250, 118);
        colors = new ArrayList<>(now);
        this.steps = steps;
        this.change = change;
    }

    private void changed() { change.accept(List.copyOf(colors), steps); }

    @Override
    void draw(Ui ui) {
        int left = x + 10, top = y + 24, width = w - 20;
        int[] argb = colors.stream().mapToInt(s -> Colors.parse(s, -1)).toArray();
        ui.box(left, top, width, 14, 0xFF0C0713, Ui.EDGE);
        for (int i = 0; i < width - 2; i++) {
            float t = i / (float) (width - 2);
            if (argb.length > 0) ui.fill(left + 1 + i, top + 1, 1, 12, steps ? argb[Math.min(argb.length - 1, (int) (t * argb.length))] : Colors.gradient(argb, t));
        }
        if (argb.length == 0) ui.center("Siempre del mismo color", left, top + 3, width, Ui.FAINT);
        top += 20;
        for (int i = 0; i < colors.size(); i++) {
            int n = i, cx = left + i * 24;
            if (LookPopup.swatch(ui, cx, top, 20, colors.get(i), -1)) screen.open(new ColorPopup(cx, top + 16, colors.get(i), -1, true, v -> {
                if (v == null) colors.remove(n);
                else colors.set(n, v);
                changed();
            }));
        }
        if (colors.size() < 8 && ui.icon(Icon.PLUS, left + colors.size() * 24, top, 14, false, "Agregar un color")) {
            colors.add(colors.isEmpty() ? "#E8344E" : colors.size() == 1 ? "#F2C53C" : "#53E06A");
            changed();
        }
        top += 22;
        boolean next = ui.flag("De golpe, sin mezclar", steps, left, top, 150, "Cada color ocupa su parte, sin degradado");
        if (next != steps) {
            steps = next;
            changed();
        }
        if (ui.button("Listo", x + w - 72, y + h - 21, 64, 15)) close();
    }
}
