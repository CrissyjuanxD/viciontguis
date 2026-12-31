package com.crissyjuanxd.viciontguis.client.editor;

import com.crissyjuanxd.viciontguis.client.gui.GuiKeys;
import com.crissyjuanxd.viciontguis.client.gui.engine.Json;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Cuándo sale una gui creada en el editor. */
final class WhenPopup extends Popup {
    private static final Map<String, String> ABOUT = new LinkedHashMap<>();

    static {
        ABOUT.put("always", "Siempre está puesta, mientras se cumpla lo de abajo");
        ABOUT.put("command", "Al escribir un comando propio");
        ABOUT.put("join", "Al entrar al server");
        ABOUT.put("death", "Al morir");
        ABOUT.put("respawn", "Al reaparecer");
        ABOUT.put("world", "Al cambiar de mundo");
        ABOUT.put("event", "Cuando un plugin, un botón o /viciontguis evento lo pida");
    }

    static Map<String, String> labels(boolean stays) {
        Map<String, String> m = new LinkedHashMap<>();
        if (stays) m.put("always", "Siempre");
        m.put("command", "Con un comando");
        m.put("join", "Al entrar al server");
        m.put("death", "Al morir");
        m.put("respawn", "Al reaparecer");
        m.put("world", "Al cambiar de mundo");
        m.put("event", "Cuando lo pida un plugin");
        return m;
    }

    static String summary(JsonObject w) {
        return switch (Json.string(w, "type", "")) {
            case "command" -> "/" + Json.string(w, "command", "?");
            case "event" -> "Evento " + Json.string(w, "event", "?");
            default -> labels(true).getOrDefault(Json.string(w, "type", ""), "?");
        };
    }

    private final List<JsonObject> when = new ArrayList<>();
    private final Consumer<JsonArray> change;
    private final String gui, lasts;
    private final boolean stays, overlay;

    /** stays: es un HUD o va encima de algo, así que puede estar siempre puesta. */
    WhenPopup(String gui, float seconds, JsonArray now, boolean stays, boolean overlay, Consumer<JsonArray> change) {
        super("Cuándo sale", 440, 290);
        for (JsonObject w : EditorData.objects(now)) when.add(w.deepCopy());
        this.gui = gui;
        lasts = seconds > 0 ? Doc.number(seconds).getAsString() : "sin fin";
        this.stays = stays;
        this.overlay = overlay;
        this.change = change;
    }

    private void changed() {
        JsonArray a = new JsonArray();
        when.forEach(a::add);
        change.accept(a);
    }

    private void set(JsonObject w, String key, String value) {
        if (value == null || value.isEmpty()) w.remove(key);
        else w.addProperty(key, value);
        changed();
    }

    @Override
    void draw(Ui ui) {
        int left = x + 8, top = y + 21, width = w - 16, at = ui.beginScroll("cuando", left, top, width, h - 48), row = at;
        if (when.isEmpty()) row += ui.wrapped("Ahora solo sale si la abre otra gui, un plugin o /viciontguis abrir " + gui + ".", left + 2, row + 4, width - 10, Ui.FAINT) + 8;
        for (int i = 0; i < when.size(); i++) {
            JsonObject o = when.get(i);
            String type = Json.string(o, "type", "always");
            ui.box(left, row, width - 7, 66, 0xFF1A1224, 0xFF33224B);
            if (ui.button(null, labels(true).getOrDefault(type, type), left + 5, row + 4, 150, 14, true, ABOUT.get(type)))
                screen.open(ListPopup.one(left + 5, row + 19, 150, ListPopup.options(labels(stays)), type, t -> set(o, "type", t)));
            if (type.equals("command") || type.equals("event")) {
                String key = type.equals("command") ? "command" : "event", v = Json.string(o, key, ""), typed = ui.field("cuando/" + i + "/" + key, v, left + 160, row + 4, 170, 14, type.equals("command") ? "nombre del comando, sin /" : "nombre del evento");
                if (!typed.equals(v)) set(o, key, type.equals("command") ? typed.toLowerCase().replaceAll("[^a-z0-9_\\-]", "") : typed.trim());
                List<JsonObject> known = EditorData.list("events");
                if (type.equals("event") && !known.isEmpty() && ui.icon(Icon.PLUGIN, left + 332, row + 4, 14, false, "Elegir uno de los que avisan los plugins")) {
                    List<ListPopup.Option> list = new ArrayList<>();
                    for (JsonObject e : known) list.add(new ListPopup.Option(Json.string(e, "name", ""), Json.string(e, "name", ""), Json.string(e, "about", ""), Icon.PLUGIN));
                    screen.open(ListPopup.one(left + 100, row + 19, 260, list, v, n -> set(o, "event", n)));
                }
            } else ui.text(ABOUT.getOrDefault(type, ""), left + 160, row + 8, width - 195, Ui.FAINT);
            if (ui.bare(Icon.TRASH, left + width - 20, row + 6, Ui.SOFT, "Quitar")) {
                when.remove(i);
                changed();
                break;
            }
            List<String> worlds = Json.strings(o, "worlds");
            if (ui.button(null, worlds.isEmpty() ? "En todos los mundos" : String.join(", ", worlds), left + 5, row + 23, 200, 14, false, "En qué mundos sale")) {
                List<ListPopup.Option> list = new ArrayList<>();
                EditorData.catalog.getAsJsonArray("worlds").forEach(e -> list.add(new ListPopup.Option(e.getAsString(), e.getAsString())));
                screen.open(ListPopup.many(left + 5, row + 38, 200, list, worlds, s -> {
                    JsonArray a = new JsonArray();
                    s.forEach(a::add);
                    Doc.put(o, "worlds", a.isEmpty() ? null : a);
                    changed();
                }));
            }
            String permission = Json.string(o, "permission", ""), typed = ui.field("cuando/" + i + "/permiso", permission, left + 210, row + 23, width - 224, 14, "Permiso (vacío: para todos)");
            if (!typed.equals(permission)) set(o, "permission", typed.trim());
            if (!type.equals("always") && !type.equals("command")) {
                number(ui, o, i, "delay", "Espera (s)", left + 5, row + 45, 160);
                if (!type.equals("event")) {
                    boolean once = Json.flag(o, "once", false), next = ui.flag("Solo la primera vez", once, left + 300, row + 46, width - 316, "Una sola vez por jugador, aunque salga y vuelva a entrar");
                    if (next != once) set(o, "once", next ? "true" : null);
                }
            }
            if (!type.equals("always") && overlay) number(ui, o, i, "duration", "Dura (s)", left + 175, row + 45, 115);
            row += 70;
        }
        row = keys(ui, left, row + 4, width);
        ui.endScroll("cuando", at, row);
        int by = y + h - 21;
        if (ui.button(Icon.PLUS, "Agregar", left, by, 110, 15, false, null))
            screen.open(ListPopup.one(left, by - 110, 170, ListPopup.options(labels(stays)), null, t -> {
                JsonObject o = new JsonObject();
                o.addProperty("type", t);
                when.add(o);
                changed();
            }));
        if (ui.button("Listo", x + w - 98, by, 90, 15)) close();
    }

    private void number(Ui ui, JsonObject o, int i, String key, String label, int nx, int ny, int width) {
        ui.text(label, nx, ny + 4, width - 38, Ui.SOFT);
        String v = Json.string(o, key, ""), typed = ui.field("cuando/" + i + "/" + key, v, nx + width - 34, ny, 34, 14, key.equals("duration") ? lasts : "0");
        if (typed.equals(v)) return;
        String n = typed.replaceAll("[^0-9.]", "");
        try {
            Doc.put(o, key, n.isEmpty() ? null : Doc.number(Double.parseDouble(n)));
            changed();
        } catch (NumberFormatException e) {
            // Se quedó a medio escribir
        }
    }

    // Las teclas se guardan aparte, porque una tecla es de todos y no de una sola gui
    private int keys(Ui ui, int left, int row, int width) {
        if (overlay) return row;
        ui.text("Teclas que la abren", left + 2, row, Ui.SOFT);
        row += 12;
        List<JsonObject> all = EditorData.list("keys");
        for (JsonObject k : all) {
            if (!gui.equals(Json.string(k, "gui", ""))) continue;
            Icon.KEY.draw(ui.c, left + 6, row + 3, Ui.ACCENT);
            ui.text(GuiKeys.name(k), left + 20, row + 4, Ui.TEXT);
            if (ui.bare(Icon.TRASH, left + width - 20, row + 3, Ui.SOFT, "Quitar la tecla")) KeysTab.save(all.stream().filter(x -> x != k).toList());
            row += 15;
        }
        if (ui.button(Icon.KEY, "Poner una tecla", left, row, 130, 15, false, "Se guarda al momento"))
            screen.open(new KeyPopup(key -> {
                JsonObject k = KeysTab.fresh(EditorData.entry(gui) == null ? gui : Json.string(EditorData.entry(gui), "name", gui));
                k.addProperty("gui", gui);
                KeyPopup.apply(k, key);
                List<JsonObject> list = new ArrayList<>(all);
                list.add(k);
                KeysTab.save(list);
            }));
        return row + 20;
    }
}
