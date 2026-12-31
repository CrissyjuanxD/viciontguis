package com.crissyjuanxd.viciontguis.client.editor;

import com.crissyjuanxd.viciontguis.client.gui.GuiKeys;
import com.crissyjuanxd.viciontguis.client.gui.engine.Json;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

/** Las teclas: cada una abre su gui, y todos los jugadores las reciben al guardar. */
final class KeysTab extends Tab {
    private List<JsonObject> keys = new ArrayList<>();

    KeysTab(HomeScreen home) { super(home, "Teclas"); }

    static void save(List<JsonObject> keys) {
        JsonObject o = new JsonObject();
        JsonArray a = new JsonArray();
        keys.forEach(k -> a.add(k.deepCopy()));
        o.add("keys", a);
        EditorData.send("keys_save", o, null);
    }

    static JsonObject fresh(String name) {
        JsonObject k = new JsonObject();
        k.addProperty("id", "tecla_" + Long.toString(System.currentTimeMillis(), 36));
        k.addProperty("name", name);
        k.addProperty("key", "");
        return k;
    }

    @Override
    void load() { keys = copies("keys"); }

    @Override
    void save() { send("keys_save", "keys", keys); }

    @Override
    void draw(Ui ui, int x, int y, int w, int h) {
        String[] heads = {"Para qué", "Tecla", "Qué abre", "Permiso"};
        int[] at = {x + 6, x + 146, x + 266, x + 456};
        for (int i = 0; i < 4; i++) ui.text(heads[i], at[i] + 2, y + 5, Ui.FAINT);
        int top = ui.beginScroll("teclas", x, y + 17, w, h - 40), row = top;
        for (int i = 0; i < keys.size(); i++) {
            JsonObject k = keys.get(i);
            String id = "tecla/" + i;
            field(ui, k, "name", id, at[0], row + 2, 134, "Nombre");
            boolean main = Json.string(k, "key", "").equals(GuiKeys.MAIN);
            if (ui.button(Icon.KEY, GuiKeys.name(k), at[1], row + 2, 114, 14, false, main ? "La que cada jugador puede cambiar en Controles. Clic para poner otra fija" : "Clic y pulsa la tecla nueva"))
                home.open(new KeyPopup(n -> { KeyPopup.apply(k, n); dirty = true; }));
            String gui = Json.string(k, "gui", ""), action = Json.string(k, "action", "");
            JsonObject entry = gui.isEmpty() ? null : EditorData.entry(gui);
            if (ui.button(entry == null ? null : Icon.ofTarget(Json.string(entry, "target", "")), gui.isEmpty() ? action.isEmpty() ? "Elegir gui..." : "Acción: " + action : entry == null ? gui : Json.string(entry, "name", gui), at[2], row + 2, 184, 14, false, gui))
                home.open(StepsPopup.guis(at[2], row + 17, gui, g -> { k.addProperty("gui", g); k.remove("action"); dirty = true; }));
            field(ui, k, "permission", id, at[3], row + 2, w - (at[3] - x) - 26, "todos");
            if (ui.bare(Icon.TRASH, x + w - 18, row + 4, Ui.SOFT, "Quitar")) {
                keys.remove(i);
                dirty = true;
                break;
            }
            row += 18;
        }
        if (ui.button(Icon.PLUS, "Agregar tecla", at[0], row + 6, 114, 15, false, null)) {
            keys.add(fresh("Tecla nueva"));
            dirty = true;
        }
        row += 28;
        ui.endScroll("teclas", top, row);
        footer(ui, x + 6, y + h - 19, "También valen combinaciones con Ctrl, Alt o Shift. La misma tecla cierra la gui.");
    }
}
