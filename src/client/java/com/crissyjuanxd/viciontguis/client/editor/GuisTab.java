package com.crissyjuanxd.viciontguis.client.editor;

import com.crissyjuanxd.viciontguis.client.gui.GuiKeys;
import com.crissyjuanxd.viciontguis.client.gui.engine.Json;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Todas las guis que hay, las creadas aquí y las de cualquier plugin, con su dibujo y lo que se puede hacer con ellas. */
final class GuisTab extends Tab {
    private static final int CARD_W = 112, CARD_H = 80, SIDE = 184;
    private static final String[] FILTERS = {"Todas", "Creadas", "De plugins"};
    private static final Map<String, String> TARGETS = Map.of("screen", "Pantalla", "hud", "HUD", "inventory", "Encima del inventario", "over", "Encima de una pantalla", "container", "Inventario");

    private record Drawn(JsonObject answer, Preview preview) {}

    private final Map<String, Drawn> previews = new HashMap<>();
    private static String chosen = "", search = "";
    private static int filter;

    GuisTab(HomeScreen home) { super(home, "Guis"); }

    @Override
    void load() {}

    void choose(String id) { chosen = id; }

    /** El dibujo de una gui; mientras llega el nuevo se queda el anterior. */
    private Preview preview(String id) {
        JsonObject answer = EditorData.gui(id);
        Drawn d = previews.get(id);
        if (answer == null || d != null && d.answer == answer) return d == null ? null : d.preview;
        JsonObject gui = Json.object(answer, "gui");
        Preview p = gui == null ? null : Preview.gui(gui.deepCopy());
        previews.put(id, new Drawn(answer, p));
        return p;
    }

    private void picture(Ui ui, String id, int x, int y, int w, int h, boolean close) {
        ui.fill(x, y, w, h, 0xFF2A2136);
        Preview p = preview(id);
        if (p != null) p.draw(ui, x, y, w, h, close);
        else ui.center(previews.containsKey(id) ? "Aún no se ha visto" : "...", x, y + h / 2 - 4, w, Ui.FAINT);
    }

    @Override
    void draw(Ui ui, int x, int y, int w, int h) {
        int list = w - SIDE;
        if (ui.button(Icon.PLUS, "Nueva gui", x + 6, y + 5, 92, 15, true, "Una pantalla, un HUD, un inventario...")) home.open(new NewPopup(home));
        filter = ui.tabs(FILTERS, filter, x + 106, y + 5, 62, 15);
        search = ui.field("guis/buscar", search, x + 304, y + 5, list - 312, 15, "Buscar...");
        List<JsonObject> shown = new ArrayList<>();
        String find = search.trim().toLowerCase(Locale.ROOT);
        for (JsonObject g : EditorData.list("guis")) {
            boolean created = Json.string(g, "kind", "").equals("created");
            if (filter == 1 && !created || filter == 2 && created) continue;
            if (!find.isEmpty() && !(Json.string(g, "name", "") + " " + Json.string(g, "id", "") + " " + Json.string(g, "source", "")).toLowerCase(Locale.ROOT).contains(find)) continue;
            shown.add(g);
        }
        int columns = Math.max(1, (list - 14) / CARD_W), top = ui.beginScroll("guis", x, y + 25, list, h - 25);
        for (int i = 0; i < shown.size(); i++) {
            int cx = x + 7 + i % columns * CARD_W, cy = top + 1 + i / columns * CARD_H;
            if (ui.visible(cy, CARD_H)) card(ui, shown.get(i), cx, cy);
        }
        int bottom = top + 4 + (shown.size() + columns - 1) / columns * CARD_H;
        if (shown.isEmpty()) bottom += ui.wrapped(EditorData.catalog == null ? "Cargando..." : find.isEmpty() ? "Todavía no hay ninguna aquí." : "Nada con ese nombre.", x + 10, top + 6, list - 20, Ui.FAINT) + 8;
        ui.endScroll("guis", top, bottom);
        ui.fill(x + list, y, 1, h, Ui.EDGE);
        JsonObject g = EditorData.entry(chosen);
        if (g != null) details(ui, g, x + list + 7, y + 6, SIDE - 13, h - 12);
        else ui.wrapped("Elige una gui para editarla, probarla o ponerle una tecla.\n\nLas de los plugins también se pueden mover y cambiar: solo se guarda lo que cambies tú.", x + list + 10, y + 10, SIDE - 20, Ui.FAINT);
    }

    private void card(Ui ui, JsonObject g, int x, int y) {
        String id = Json.string(g, "id", "");
        boolean over = ui.hover(x, y, CARD_W - 5, CARD_H - 5), on = id.equals(chosen), created = Json.string(g, "kind", "").equals("created"), off = created && !Json.flag(g, "enabled", true);
        ui.box(x, y, CARD_W - 5, CARD_H - 5, over || on ? Ui.LIGHT : 0xFF180F24, on ? Ui.ACCENT : over ? 0xFF7A52AE : 0xFF33224B);
        picture(ui, id, x + 2, y + 2, CARD_W - 9, CARD_H - 23, true);
        if (off) ui.fill(x + 2, y + 2, CARD_W - 9, CARD_H - 23, 0xB0140C1E);
        Icon.ofTarget(Json.string(g, "target", "")).draw(ui.c, x + 4, y + CARD_H - 18, on ? Ui.ACCENT : Ui.SOFT);
        ui.text(Json.string(g, "name", id), x + 16, y + CARD_H - 17, CARD_W - (created || !Json.flag(g, "edited", false) ? 24 : 34), off ? Ui.FAINT : Ui.TEXT);
        if (Json.flag(g, "edited", false)) Icon.EDIT.draw(ui.c, x + CARD_W - 17, y + CARD_H - 18, 0xFFE8B95A);
        if (over) ui.hint(id + (created ? off ? "\nApagada" : "" : "\nDe " + (Json.string(g, "source", "").isEmpty() ? "un plugin" : Json.string(g, "source", ""))) + (Json.flag(g, "edited", false) ? "\nCon cambios tuyos" : ""));
        boolean twice = ui.twice();
        if (ui.press(x, y, CARD_W - 5, CARD_H - 5)) {
            Ui.click();
            chosen = id;
            if (twice) edit(id);
        }
    }

    void edit(String id) {
        EditorData.fresh(id, a -> {
            JsonObject gui = Json.object(a, "gui");
            if (gui == null) {
                EditorScreen.notice(false, "Todavía no se sabe cómo es: ábrela una vez en el juego y vuelve.");
                return;
            }
            boolean created = Json.string(a, "kind", "").equals("created");
            JsonObject def = created ? Json.object(a, "def").deepCopy() : null;
            if (def != null) def.remove("gui");
            Doc doc = new Doc(id, created ? "created" : "plugin", gui.deepCopy(), def, created ? null : Json.object(a, "base"));
            EditorScreen.mc().setScreen(new DesignScreen(doc, false, home));
        });
    }

    private static void ask(String type, String id) { ask(type, id, null); }

    private static void ask(String type, String id, Boolean enabled) {
        JsonObject o = new JsonObject();
        o.addProperty("id", id);
        if (enabled != null) o.addProperty("enabled", enabled);
        EditorData.send(type, o, null);
    }

    private void details(Ui ui, JsonObject g, int x, int y, int w, int h) {
        String id = Json.string(g, "id", ""), name = Json.string(g, "name", id), target = Json.string(g, "target", "screen"), source = Json.string(g, "source", "");
        boolean created = Json.string(g, "kind", "").equals("created"), enabled = Json.flag(g, "enabled", true), opens = created || Json.flag(g, "opener", false), edited = Json.flag(g, "edited", false);
        int ph = w * 9 / 16, row = y + ph + 6;
        ui.box(x - 1, y - 1, w + 2, ph + 2, 0, Ui.EDGE);
        picture(ui, id, x, y, w, ph, false);
        ui.text(name, x, row, w, Ui.TEXT);
        row += 11;
        row += ui.wrapped((created ? "Creada aquí" : "De " + (source.isEmpty() ? "un plugin" : source)) + " · " + TARGETS.getOrDefault(target, target), x, row, w, Ui.SOFT);
        ui.text(id, x, row, w, Ui.FAINT);
        row += 11;
        String about = Json.string(g, "about", "");
        if (!about.isEmpty()) row += ui.wrapped(about, x, row, w, Ui.FAINT);
        List<String> ways = new ArrayList<>();
        for (JsonObject when : EditorData.objects(Json.array(g, "when"))) ways.add(WhenPopup.summary(when));
        for (JsonObject k : EditorData.list("keys")) if (id.equals(Json.string(k, "gui", ""))) ways.add("Tecla " + GuiKeys.name(k));
        if (created || !ways.isEmpty()) row += ui.wrapped(ways.isEmpty() ? "Sale solo si algo la abre" : "Sale: " + String.join(", ", ways), x, row, w, 0xFFD9A6FF);
        row = Math.max(row + 4, y + h - (created ? 90 : 72));

        int half = (w - 3) / 2;
        if (ui.button(Icon.EDIT, "Editar", x, row, w, 17, true, "También con doble clic")) edit(id);
        row += 20;
        if (ui.button(Icon.PLAY, "Abrir", x, row, half, 15, false, opens ? "Verla de verdad en el juego" : "Solo la abre su plugin, cuando toca", opens)) {
            EditorScreen.mc().setScreen(null);
            ask("gui_test", id);
        }
        if (ui.button(Icon.COPY, "Duplicar", x + half + 3, row, half, 15, false, created ? "Una copia para hacer otra parecida" : "Una copia tuya, separada del plugin")) home.open(NewPopup.copy(home, id, name));
        row += 18;
        boolean menu = target.equals("screen") || target.equals("container");
        if (ui.button(Icon.KEY, "Tecla", x, row, half, 15, false, "Una tecla para abrirla", opens && menu)) home.open(new KeyPopup(k -> {
            JsonObject n = KeysTab.fresh(name);
            n.addProperty("gui", id);
            KeyPopup.apply(n, k);
            List<JsonObject> all = new ArrayList<>(EditorData.list("keys"));
            all.add(n);
            KeysTab.save(all);
        }));
        if (created) {
            if (ui.button(enabled ? Icon.EYE : Icon.EYE_OFF, enabled ? "Encendida" : "Apagada", x + half + 3, row, half, 15, enabled, enabled ? "Clic para apagarla: nadie la ve, pero se queda guardada" : "Clic para encenderla")) ask("gui_toggle", id, !enabled);
            row += 18;
            if (ui.button(Icon.TRASH, "Borrar", x, row, w, 15, false, null)) home.open(new ConfirmPopup("Borrar gui", "Se borra \"" + name + "\" para todos. En la carpeta del plugin queda una copia, en papelera.", "Borrar", () -> ask("gui_delete", id)));
        } else if (edited) {
            if (ui.button(Icon.REFRESH, "Original", x + half + 3, row, half, 15, false, "Quitar tus cambios")) home.open(new ConfirmPopup("Quitar tus cambios", "\"" + name + "\" vuelve a ser como la hace su plugin.", "Quitar cambios", () -> ask("gui_reset", id)));
        } else if (!Json.has(g, "opener") && ui.button(Icon.TRASH, "Olvidar", x + half + 3, row, half, 15, false, "Quitarla de esta lista. Vuelve si su plugin la usa otra vez")) ask("gui_forget", id);
    }

}
