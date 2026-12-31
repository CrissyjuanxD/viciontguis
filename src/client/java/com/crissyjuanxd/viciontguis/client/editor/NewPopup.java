package com.crissyjuanxd.viciontguis.client.editor;

import com.crissyjuanxd.viciontguis.client.gui.GameScreens;
import com.crissyjuanxd.viciontguis.client.gui.engine.Json;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;


/** Crear una gui: su nombre, de qué tipo es y desde qué empieza. */
final class NewPopup extends Popup {
    private enum Kind {
        SCREEN("Pantalla", "Un menú que se abre", Icon.SCREEN, "screen"),
        HUD("HUD", "Siempre a la vista, sobre el juego", Icon.HUD, "hud"),
        OVER("Encima", "Sobre el inventario, un cofre, la pausa...", Icon.OVER, "over"),
        CONTAINER("Inventario", "Con slots propios, donde los pongas", Icon.CHEST, "container"),
        REPLACE("Rediseñar", "Cambiar entero el inventario o un cofre", Icon.REFRESH, "container");

        final String label, about, target;
        final Icon icon;
        Kind(String label, String about, Icon icon, String target) { this.label = label; this.about = about; this.icon = icon; this.target = target; }
    }

    private final HomeScreen home;
    private final JsonObject copy, copyDef;
    private String name = "", id = "";
    private boolean ownId, started;
    private Kind kind = Kind.SCREEN;
    private String screenKey = "inventory";
    private int template;
    private Kind drawnFor;
    private String drawnKey = "";
    private List<Presets.Template> templates = List.of();
    private List<Preview> previews = List.of();

    NewPopup(HomeScreen home) { this(home, null, null, ""); }

    private NewPopup(HomeScreen home, JsonObject copy, JsonObject def, String name) {
        super(copy == null ? "Nueva gui" : "Duplicar", 500, copy == null ? 280 : 86);
        this.home = home;
        this.copy = copy;
        copyDef = def;
        this.name = name;
    }

    static NewPopup copy(HomeScreen home, String id, String name) {
        JsonObject a = EditorData.GUIS.get(id), gui = a == null ? null : Json.object(a, "gui");
        if (gui == null) gui = new JsonObject();
        gui = gui.deepCopy();
        for (JsonObject e : EditorData.objects(Json.array(gui, "elements"))) e.remove(Doc.LIKE);
        return new NewPopup(home, gui, a == null ? null : Json.object(a, "def"), name + " 2");
    }

    @Override
    void draw(Ui ui) {
        int left = x + 10, top = y + 24;
        if (!started) {
            started = true;
            ui.focus("nueva/nombre", name);
        }
        ui.text("Nombre", left, top + 4, Ui.SOFT);
        name = ui.field("nueva/nombre", name, left + 44, top, 170, 15, "Mi menú");
        if (!ownId) id = name.trim().toLowerCase().replace('ñ', 'n').replace('á', 'a').replace('é', 'e').replace('í', 'i').replace('ó', 'o').replace('ú', 'u').replaceAll("[^a-z0-9]+", "_").replaceAll("^_+|_+$", "");
        ui.text("Id", left + 226, top + 4, Ui.SOFT);
        String typed = ui.field("nueva/id", id, left + 242, top, 238, 15, "mi_menu");
        if (!typed.equals(id)) {
            id = typed.toLowerCase().replaceAll("[^a-z0-9_\\-]", "_");
            ownId = true;
        }
        boolean taken = EditorData.entry(id) != null;
        if (taken) ui.text("Ya hay una con ese id", left + 242, top + 18, Ui.BAD);
        if (copy == null) kinds(ui, left, top + 28);
        int by = y + h - 22;
        if (ui.button(Icon.CHECK, copy == null ? "Crear y diseñar" : "Duplicar", x + w - 200, by, 116, 16, true, null, !id.isEmpty() && !taken)) create();
        if (ui.button("Cancelar", x + w - 80, by, 70, 16)) close();
    }

    private void kinds(Ui ui, int left, int row) {
        int each = (w - 20) / Kind.values().length;
        for (Kind k : Kind.values()) {
            int cx = left + k.ordinal() * each;
            boolean on = k == kind, over = ui.hover(cx, row, each - 4, 58);
            ui.box(cx, row, each - 4, 58, on ? Ui.ON : over ? Ui.LIGHT : 0xFF180F24, on || over ? Ui.ACCENT : Ui.EDGE);
            k.icon.draw(ui.c, cx + 5, row + 5, on ? Ui.TEXT : Ui.ACCENT);
            ui.text(k.label, cx + 17, row + 6, each - 24, Ui.TEXT);
            ui.wrapped(k.about, cx + 5, row + 18, each - 13, on ? 0xFFD9CBEA : Ui.FAINT);
            if (ui.press(cx, row, each - 4, 58)) {
                Ui.click();
                kind = k;
                template = 0;
            }
        }
        row += 65;
        if (kind == Kind.OVER || kind == Kind.REPLACE) {
            ui.text(kind == Kind.OVER ? "Encima de" : "Qué pantalla", left, row + 4, Ui.SOFT);
            if (ui.button(null, GameScreens.LABELS.getOrDefault(screenKey, screenKey), left + 70, row, 170, 15, false, null)) {
                Map<String, String> options = new LinkedHashMap<>();
                GameScreens.LABELS.forEach((k, v) -> { if (kind == Kind.OVER || GameScreens.REPLACEABLE.contains(k)) options.put(k, v); });
                screen.open(ListPopup.one(left + 70, row + 16, 170, ListPopup.options(options), screenKey, k -> screenKey = k));
            }
            if (kind == Kind.REPLACE && !GameScreens.REPLACEABLE.contains(screenKey)) screenKey = "inventory";
            row += 20;
        }
        if (drawnFor != kind || !drawnKey.equals(screenKey)) {
            drawnFor = kind;
            drawnKey = screenKey;
            templates = kind == Kind.REPLACE ? Presets.replacements(screenKey) : Presets.templates(kind.target);
            previews = new ArrayList<>();
            for (Presets.Template t : templates) previews.add(Preview.gui(finish(t.gui().deepCopy())));
        }
        ui.text("Empezar desde", left, row + 2, Ui.SOFT);
        row += 13;
        int cw = 116, ch = 82, perRow = 4;
        h = Math.min(ui.h - 8, 280 + (templates.size() > perRow ? ch - 24 : 0));
        for (int i = 0; i < templates.size(); i++) {
            Presets.Template t = templates.get(i);
            int cx = left + i % perRow * (cw + 4);
            if (i > 0 && i % perRow == 0) row += ch + 4;
            boolean on = i == template, over = ui.hover(cx, row, cw, ch);
            ui.box(cx, row, cw, ch, on ? Ui.ON : over ? Ui.LIGHT : 0xFF180F24, on || over ? Ui.ACCENT : Ui.EDGE);
            ui.fill(cx + 2, row + 2, cw - 4, ch - 17, 0xFF2A2136);
            previews.get(i).draw(ui, cx + 2, row + 2, cw - 4, ch - 17, true);
            ui.center(t.label(), cx, row + ch - 12, cw, Ui.TEXT);
            if (over) ui.hint(t.about());
            if (ui.press(cx, row, cw, ch)) {
                Ui.click();
                template = i;
            }
        }
    }

    private JsonObject finish(JsonObject gui) {
        gui.addProperty("target", kind.target);
        JsonArray one = new JsonArray();
        one.add(screenKey);
        if (kind == Kind.OVER) gui.add("screens", one);
        if (kind == Kind.REPLACE) {
            gui.add("replace", one);
            gui.addProperty("scale_mode", "game");
        }
        return gui;
    }

    private void create() {
        JsonObject gui = copy != null ? copy : finish(templates.get(template).gui().deepCopy()), def = new JsonObject();
        def.addProperty("name", name.isBlank() ? id : name.trim());
        def.addProperty("enabled", true);
        // Un HUD recién hecho sale ya; las demás esperan a que algo las abra
        String target = Json.string(gui, "target", "screen");
        JsonArray when = new JsonArray();
        if (copyDef != null && Json.object(copyDef, "inventory") != null) def.add("inventory", Json.object(copyDef, "inventory").deepCopy());
        if (copyDef != null) {
            // La copia sale cuando la original, menos con su comando: abriría las dos
            for (JsonObject t : EditorData.objects(Json.array(copyDef, "when"))) if (!Json.string(t, "type", "").equals("command")) when.add(t.deepCopy());
        } else if (!target.equals("screen") && !target.equals("container")) {
            JsonObject always = new JsonObject();
            always.addProperty("type", "always");
            when.add(always);
        }
        def.add("when", when);
        close();
        EditorScreen.mc().setScreen(new DesignScreen(new Doc(id, "created", gui, def, null), true, home));
    }
}
