package com.crissyjuanxd.viciontguis.client.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

/** Una pestaña de la pantalla principal. Trabaja con una copia, que se manda al plugin al guardar. */
abstract class Tab {
    final HomeScreen home;
    final String label;
    boolean dirty;
    private int version = -1;

    Tab(HomeScreen home, String label) {
        this.home = home;
        this.label = label;
    }

    /** Vuelve a leer lo que mandó el plugin. */
    abstract void load();

    abstract void draw(Ui ui, int x, int y, int w, int h);

    void save() {}

    final void sync() {
        if (dirty || version == EditorData.version) return;
        version = EditorData.version;
        load();
    }

    static List<JsonObject> copies(String key) {
        List<JsonObject> list = new ArrayList<>();
        for (JsonObject o : EditorData.list(key)) list.add(o.deepCopy());
        return list;
    }

    void send(String type, String key, List<JsonObject> list) {
        JsonObject o = new JsonObject();
        JsonArray a = new JsonArray();
        list.forEach(a::add);
        o.add(key, a);
        EditorData.send(type, o, ok -> { if (ok) dirty = false; });
    }

    /** Un campo suelto que cambia una clave. */
    void field(Ui ui, JsonObject o, String key, String id, int x, int y, int w, String placeholder) {
        String now = com.crissyjuanxd.viciontguis.client.gui.engine.Json.string(o, key, ""), typed = ui.field(id + "/" + key, now, x, y, w, 14, placeholder);
        if (typed.equals(now)) return;
        if (typed.isEmpty()) o.remove(key);
        else o.addProperty(key, typed);
        dirty = true;
    }

    void footer(Ui ui, int x, int y, String about) {
        ui.text(about, x, y + 4, 420, Ui.FAINT);
        if (ui.button(Icon.SAVE, "Guardar", ui.w - 80, y, 74, 15, dirty, "Se aplica al momento, sin reiniciar", dirty)) save();
    }
}
