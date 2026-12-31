package com.crissyjuanxd.viciontguis.client.editor;

import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Qué objeto se agrega, enseñando cómo queda cada uno. */
final class AddPopup extends Popup {
    private static final int CELL_W = 100, CELL_H = 68;
    private static int tab;

    private final List<List<Presets.Preset>> tabs = new ArrayList<>();
    private final List<List<Preview>> previews = new ArrayList<>();
    private final Consumer<Presets.Preset> done;

    AddPopup(boolean container, Consumer<Presets.Preset> done) {
        super("Agregar un objeto", 528, 318);
        this.done = done;
        tabs.add(Presets.objects(container));
        tabs.add(Presets.bars());
        for (List<Presets.Preset> list : tabs) {
            List<Preview> p = new ArrayList<>();
            for (Presets.Preset x : list) p.add(Preview.elements(x.elements().stream().map(JsonObject::deepCopy).peek(o -> o.remove("group")).toList()));
            previews.add(p);
        }
    }

    @Override
    void draw(Ui ui) {
        tab = ui.tabs(new String[]{"Objetos", "Barras"}, tab, x + 7, y + 20, 90, 14);
        int top = y + 38, left = x + 7, columns = (w - 18) / CELL_W, at = ui.beginScroll("agregar" + tab, left, top, w - 12, h - 44);
        List<Presets.Preset> list = tabs.get(tab);
        for (int i = 0; i < list.size(); i++) {
            Presets.Preset p = list.get(i);
            int cx = left + i % columns * CELL_W, cy = at + i / columns * CELL_H;
            if (!ui.visible(cy, CELL_H)) continue;
            boolean over = ui.hover(cx, cy, CELL_W - 4, CELL_H - 4);
            ui.box(cx, cy, CELL_W - 4, CELL_H - 4, over ? Ui.LIGHT : 0xFF180F24, over ? Ui.ACCENT : 0xFF33224B);
            previews.get(tab).get(i).draw(ui, cx + 3, cy + 3, CELL_W - 10, CELL_H - 20);
            p.icon().draw(ui.c, cx + 4, cy + CELL_H - 15, over ? Ui.TEXT : Ui.SOFT);
            ui.text(p.label(), cx + 16, cy + CELL_H - 14, CELL_W - 22, over ? Ui.TEXT : 0xFFD9CBEA);
            if (over) ui.hint(p.about());
            if (ui.press(cx, cy, CELL_W - 4, CELL_H - 4)) {
                Ui.click();
                close();
                done.accept(p);
            }
        }
        ui.endScroll("agregar" + tab, at, at + (list.size() + columns - 1) / columns * CELL_H);
    }
}
