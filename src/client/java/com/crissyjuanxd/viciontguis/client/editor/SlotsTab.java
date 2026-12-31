package com.crissyjuanxd.viciontguis.client.editor;

import com.crissyjuanxd.viciontguis.client.gui.engine.Json;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.util.ArrayList;
import java.util.List;

/** Las ranuras propias: sitios para items que cada jugador lleva aparte de su inventario. */
final class SlotsTab extends Tab {
    private List<JsonObject> slots = new ArrayList<>(), others = new ArrayList<>();

    SlotsTab(HomeScreen home) { super(home, "Ranuras"); }

    @Override
    void load() {
        slots = new ArrayList<>();
        others = new ArrayList<>();
        for (JsonObject s : copies("slots")) (Json.has(s, "source") ? others : slots).add(s);
    }

    @Override
    void save() { send("slots_save", "slots", slots); }

    @Override
    void draw(Ui ui, int x, int y, int w, int h) {
        int top = ui.beginScroll("ranuras", x, y + 4, w, h - 27), row = top;
        row += ui.wrapped("Una ranura guarda un item de cada jugador aunque la gui se cierre: un anillo, un amuleto, una mochila. Se pone en cualquier gui, también encima del inventario, y los plugins pueden leer lo que lleva.", x + 8, row + 2, w - 24, Ui.FAINT) + 6;
        for (int i = 0; i < slots.size(); i++) {
            JsonObject s = slots.get(i);
            String id = "ranura/" + i;
            ui.box(x + 5, row, w - 14, 36, 0xFF1A1224, 0xFF33224B);
            field(ui, s, "name", id, x + 9, row + 3, 130, "Nombre");
            ui.text("Id", x + 146, row + 7, Ui.SOFT);
            field(ui, s, "id", id, x + 160, row + 3, 110, "anillo");
            ui.text("Caben", x + 278, row + 7, Ui.SOFT);
            field(ui, s, "max", id, x + 310, row + 3, 30, "64");
            boolean keep = Json.flag(s, "keep", false), next = ui.flag("Se conserva al morir", keep, x + 352, row + 4, 150, "Si no, cae al suelo como lo demás");
            if (next != keep) {
                s.add("keep", new JsonPrimitive(next));
                dirty = true;
            }
            ui.text("Solo acepta", x + 10, row + 23, Ui.SOFT);
            String now = String.join(", ", Json.strings(s, "accepts")), typed = ui.field(id + "/accepts", now, x + 70, row + 19, w - 100, 14, "cualquier item. Ejemplos: minecraft:diamond, #minecraft:swords, nombre:Anillo");
            if (!typed.equals(now)) {
                List<String> list = new ArrayList<>();
                for (String p : typed.split(",", -1)) list.add(p.stripLeading());
                Doc.put(s, "accepts", typed.isBlank() ? null : Fields.strings(list));
                dirty = true;
            }
            if (ui.bare(Icon.TRASH, x + w - 22, row + 5, Ui.SOFT, "Quitar. Los items que haya dentro no se borran")) {
                slots.remove(i);
                dirty = true;
                break;
            }
            row += 39;
        }
        if (ui.button(Icon.PLUS, "Crear ranura", x + 8, row + 4, 114, 15, false, null)) {
            JsonObject s = new JsonObject();
            s.addProperty("id", "ranura_" + (slots.size() + 1));
            s.addProperty("name", "Ranura " + (slots.size() + 1));
            s.addProperty("max", 1);
            slots.add(s);
            dirty = true;
        }
        row += 26;
        if (!others.isEmpty()) ui.text("De otros plugins", x + 8, row, Ui.SOFT);
        for (JsonObject s : others) {
            row += 13;
            ui.text(Json.string(s, "name", "") + "  (" + Json.string(s, "id", "") + ", " + Json.string(s, "source", "") + ")", x + 14, row, Ui.TEXT);
        }
        ui.endScroll("ranuras", top, row + 14);
        footer(ui, x + 8, y + h - 19, "");
    }
}
