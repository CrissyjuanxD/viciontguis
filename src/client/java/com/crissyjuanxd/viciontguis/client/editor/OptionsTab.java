package com.crissyjuanxd.viciontguis.client.editor;

import com.crissyjuanxd.viciontguis.client.gui.engine.Colors;
import com.crissyjuanxd.viciontguis.client.gui.engine.Json;
import com.google.gson.JsonObject;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Lo que cada plugin deja configurar desde aquí. */
final class OptionsTab extends Tab {
    private String plugin = "";
    private final Map<String, String> changes = new HashMap<>();

    OptionsTab(HomeScreen home) { super(home, "Opciones"); }

    @Override
    void load() { changes.clear(); }

    @Override
    void save() {
        JsonObject o = new JsonObject(), values = new JsonObject();
        changes.forEach(values::addProperty);
        o.addProperty("plugin", plugin);
        o.add("values", values);
        EditorData.send("options_save", o, ok -> { if (ok) dirty = false; });
    }

    void show(String plugin) { if (!dirty) this.plugin = plugin; }

    @Override
    void draw(Ui ui, int x, int y, int w, int h) {
        List<JsonObject> all = EditorData.list("options");
        if (all.isEmpty()) {
            ui.wrapped("Ningún plugin puso opciones todavía. Un plugin las agrega con ViciontGuiAPI.options y aquí se cambian sin reiniciar.", x + 12, y + 10, w - 24, Ui.FAINT);
            return;
        }
        JsonObject now = all.getFirst();
        for (JsonObject p : all) if (Json.string(p, "plugin", "").equals(plugin)) now = p;
        plugin = Json.string(now, "plugin", "");
        int left = 130, row = y + 6;
        for (JsonObject p : all) {
            String name = Json.string(p, "plugin", "");
            if (ui.button(Icon.PLUGIN, name, x + 5, row, left - 10, 15, name.equals(plugin), null) && !dirty) plugin = name;
            row += 17;
        }
        ui.fill(x + left, y, 1, h, Ui.EDGE);
        int fx = x + left + 10, fw = w - left - 20, top = ui.beginScroll("opciones/" + plugin, x + left + 1, y + 4, w - left - 1, h - 27);
        row = top;
        String group = "";
        for (JsonObject o : EditorData.objects(Json.array(now, "options"))) {
            String gui = Json.string(o, "gui", "");
            if (!gui.equals(group)) {
                JsonObject entry = EditorData.entry(gui);
                ui.text(entry == null ? gui : Json.string(entry, "name", gui), fx, row + 8, 0xFFCDB4E8);
                ui.fill(fx, row + 18, fw - 8, 1, 0xFF33224B);
                row += 23;
                group = gui;
            }
            option(ui, o, fx, row, fw - 8);
            row += 19;
        }
        ui.endScroll("opciones/" + plugin, top, row + 6);
        footer(ui, fx, y + h - 19, "");
    }

    private void set(JsonObject o, String value) {
        String key = Json.string(o, "key", "");
        if (value.equals(Json.string(o, "value", ""))) changes.remove(key);
        else changes.put(key, value);
        dirty = !changes.isEmpty();
    }

    private void option(Ui ui, JsonObject o, int x, int y, int w) {
        String key = Json.string(o, "key", ""), type = Json.string(o, "type", "text"), about = Json.string(o, "about", ""), now = changes.getOrDefault(key, Json.string(o, "value", "")), usual = Json.string(o, "default", "");
        int half = w / 2, vx = x + half, vw = w - half - 14;
        ui.text(Json.string(o, "label", key), x, y + 5, half - 6, changes.containsKey(key) ? Ui.TEXT : 0xFFD9CBEA);
        if (ui.hover(x, y, half - 4, 16)) ui.hint(about);
        if (!now.equals(usual) && ui.bare(Icon.REFRESH, x + w - 10, y + 4, Ui.FAINT, "Dejarlo como venía: " + usual)) set(o, usual);
        String id = "opcion/" + plugin + "/" + key;
        switch (type) {
            case "flag" -> {
                boolean on = Boolean.parseBoolean(now), next = ui.toggle(on, vx, y + 3, about);
                if (next != on) set(o, String.valueOf(next));
            }
            case "number" -> {
                float min = Json.number(o, "min", 0), max = Json.number(o, "max", 0), v;
                try {
                    v = Float.parseFloat(now);
                } catch (NumberFormatException e) {
                    v = min;
                }
                if (max > min) {
                    float next = ui.slider(id, v, min, max, vx, y + 3, vw - 46);
                    if (ui.holding(id) && next != v) set(o, Doc.number(max - min > 20 ? Math.round(next) : Math.round(next * 100) / 100d).getAsString());
                }
                String typed = ui.field(id + "/n", now, vx + vw - 40, y + 1, 40, 14, "");
                if (!typed.equals(now)) set(o, typed);
            }
            case "choice" -> {
                Map<String, String> choices = new java.util.LinkedHashMap<>();
                Json.strings(o, "choices").forEach(c -> choices.put(c, c));
                if (ui.button(null, now, vx, y + 1, vw, 14, false, about)) home.open(ListPopup.one(vx, y + 16, vw, ListPopup.options(choices), now, v -> set(o, v)));
            }
            case "color" -> {
                int argb = Colors.parse(now, -1);
                if (LookPopup.swatch(ui, vx, y + 1, vw, now, argb)) home.open(new ColorPopup(vx, y + 16, now, argb, false, v -> { if (v != null) set(o, v); }));
            }
            case "sound" -> { if (ui.button(Icon.NOTE, now.isEmpty() ? "Ninguno" : now, vx, y + 1, vw, 14, false, about)) home.open(new SoundPopup(now, v -> set(o, v == null ? "" : v))); }
            case "texture" -> {
                Identifier t = Identifier.tryParse(now);
                if (ui.button(Icon.IMAGE, t == null || now.isEmpty() ? "Elegir..." : TexturePopup.name(t), vx, y + 1, vw, 14, false, now)) home.open(new TexturePopup(now, v -> set(o, v.toString())));
            }
            case "item" -> { if (ui.button(Icon.ITEM, now.startsWith("{") ? "Item propio" : now.isEmpty() ? "Elegir..." : now, vx, y + 1, vw, 14, false, about)) home.open(new ItemPopup((i, stack, json) -> set(o, json == null ? i : json.toString()))); }
            default -> {
                String typed = ui.field(id, now, vx, y + 1, vw, 14, usual);
                if (!typed.equals(now)) set(o, typed);
            }
        }
    }
}
