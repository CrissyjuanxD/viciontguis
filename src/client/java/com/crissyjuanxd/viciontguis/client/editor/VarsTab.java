package com.crissyjuanxd.viciontguis.client.editor;

import com.crissyjuanxd.viciontguis.client.gui.engine.GuiVars;
import com.crissyjuanxd.viciontguis.client.gui.engine.Json;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Las variables: las que se crean aquí, las que dan los plugins y las que sabe el propio juego. */
final class VarsTab extends Tab {
    private List<JsonObject> defs = new ArrayList<>();
    private final Map<String, String> values = new HashMap<>();
    private String search = "";

    VarsTab(HomeScreen home) { super(home, "Variables"); }

    @Override
    void load() {
        defs = copies("var_defs");
        values.clear();
    }

    @Override
    void save() { send("vars_save", "vars", defs); }

    @Override
    void draw(Ui ui, int x, int y, int w, int h) {
        int left = w * 6 / 10;
        ui.text("Tuyas", x + 8, y + 5, Ui.TEXT);
        int top = ui.beginScroll("variables", x, y + 17, left, h - 40), row = top;
        if (defs.isEmpty()) row += ui.wrapped("Una variable guarda un valor del jugador o de todos: puntos, un interruptor, el fuel... Se usa en cualquier texto o barra como {nombre}, y un plugin también la puede leer y cambiar.", x + 8, row + 3, left - 20, Ui.FAINT) + 6;
        for (int i = 0; i < defs.size(); i++) {
            JsonObject d = defs.get(i);
            String id = "variable/" + i, name = Json.string(d, "name", "");
            ui.box(x + 5, row, left - 12, 36, 0xFF1A1224, 0xFF33224B);
            field(ui, d, "name", id, x + 9, row + 3, 110, "nombre");
            field(ui, d, "about", id, x + 122, row + 3, left - 152, "Para qué es");
            boolean global = Json.string(d, "scope", "player").equals("global");
            if (ui.button(null, global ? "Una para todos" : "Una por jugador", x + 9, row + 19, 110, 14, false, "Clic para cambiar")) {
                d.addProperty("scope", global ? "player" : "global");
                dirty = true;
            }
            ui.text("Empieza en", x + 124, row + 23, Ui.SOFT);
            field(ui, d, "default", id, x + 182, row + 19, 50, "vacía");
            String now = Json.string(d, "value", null);
            if (now != null) {
                int vx = x + 240, vw = left - 240 - 14;
                String shown = values.getOrDefault(name, now);
                ui.text(global ? "Vale" : "La tuya", vx, row + 23, Ui.SOFT);
                String typed = ui.rich(id + "/valor", shown, vx + 38, row + 19, vw - 58, 14, "", false);
                if (!typed.equals(shown)) values.put(name, typed);
                if (ui.icon(Icon.CHECK, vx + vw - 18, row + 19, 14, false, "Cambiar el valor ahora mismo", values.containsKey(name) && !values.get(name).equals(now))) {
                    JsonObject o = new JsonObject();
                    o.addProperty("name", name);
                    o.addProperty("value", values.remove(name));
                    EditorData.send("var_set", o, null);
                }
            }
            if (ui.bare(Icon.TRASH, x + left - 21, row + 5, Ui.SOFT, "Quitar")) {
                defs.remove(i);
                dirty = true;
                break;
            }
            row += 39;
        }
        if (ui.button(Icon.PLUS, "Crear variable", x + 8, row + 4, 114, 15, false, null)) {
            JsonObject d = new JsonObject();
            d.addProperty("name", "variable_" + (defs.size() + 1));
            d.addProperty("scope", "player");
            d.addProperty("default", "0");
            defs.add(d);
            dirty = true;
        }
        row += 26;
        ui.endScroll("variables", top, row);

        int rx = x + left + 4, rw = w - left - 8;
        ui.fill(rx - 4, y, 1, h, Ui.EDGE);
        ui.text("Ya disponibles", rx + 4, y + 5, Ui.TEXT);
        search = ui.field("variables/buscar", search, rx + rw - 90, y + 1, 88, 14, "Buscar...");
        int at = ui.beginScroll("variables/otras", rx, y + 17, rw, h - 40), line = at;
        List<String[]> all = new ArrayList<>();
        for (JsonObject v : EditorData.list("vars")) all.add(new String[]{Json.string(v, "name", ""), Json.string(v, "about", ""), Json.string(v, "value", ""), Json.string(v, "source", "")});
        for (GuiVars.Local l : GuiVars.LOCALS.values()) all.add(new String[]{l.name(), l.about(), String.valueOf(GuiVars.get(l.name(), null)), "El juego"});
        all.sort(java.util.Comparator.comparing(v -> v[0]));
        String find = search.trim().toLowerCase();
        for (String[] v : all) {
            if (!find.isEmpty() && !(v[0] + v[1] + v[3]).toLowerCase().contains(find)) continue;
            if (ui.visible(line, 22)) {
                boolean over = ui.hover(rx, line, rw - 6, 21);
                if (over) {
                    ui.fill(rx, line, rw - 6, 21, Ui.LIGHT);
                    ui.hint(v[1] + "\nDe: " + v[3] + "\nVale: " + (v[2].length() > 200 ? v[2].substring(0, 200) + "…" : v[2]) + "\nClic para copiarla");
                }
                ui.text("{" + v[0] + "}", rx + 4, line + 2, rw * 6 / 10, Ui.TEXT);
                String value = ui.fit(v[2], rw * 4 / 10 - 14);
                ui.text(value, rx + rw - 10 - ui.width(value), line + 2, 0xFFD9A6FF);
                ui.text(v[1], rx + 4, line + 12, rw - 14, Ui.FAINT);
                if (ui.press(rx, line, rw - 6, 21)) {
                    EditorScreen.mc().keyboard.setClipboard("{" + v[0] + "}");
                    EditorScreen.notice(true, "Copiada: {" + v[0] + "}");
                }
            }
            line += 22;
        }
        ui.endScroll("variables/otras", at, line);
        footer(ui, x + 8, y + h - 19, "");
    }
}
