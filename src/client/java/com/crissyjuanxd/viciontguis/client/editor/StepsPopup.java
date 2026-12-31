package com.crissyjuanxd.viciontguis.client.editor;

import com.crissyjuanxd.viciontguis.client.gui.engine.Json;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Lo que pasa al hacer clic en un objeto, paso a paso y sin tocar código. */
final class StepsPopup extends Popup {
    static final Map<String, String> KINDS = new LinkedHashMap<>();

    static {
        KINDS.put("open", "Abrir otra gui");
        KINDS.put("close", "Cerrar esta gui");
        KINDS.put("command", "Comando del jugador");
        KINDS.put("console", "Comando de consola");
        KINDS.put("message", "Mensaje en el chat");
        KINDS.put("actionbar", "Mensaje sobre la barra");
        KINDS.put("title", "Título en pantalla");
        KINDS.put("sound", "Sonido");
        KINDS.put("set_var", "Cambiar una variable guardada");
        KINDS.put("var", "Cambiar una variable de esta gui");
        KINDS.put("copy", "Copiar un texto");
        KINDS.put("event", "Avisar a un plugin");
        KINDS.put("action", "Acción de un plugin");
    }

    private final List<JsonObject> steps = new ArrayList<>();
    private final Consumer<JsonArray> change;
    private final Map<String, String> own;

    StepsPopup(String title, JsonArray now, Map<String, String> own, Consumer<JsonArray> change) {
        super(title, 440, 280);
        for (JsonObject s : EditorData.objects(now)) steps.add(s.deepCopy());
        this.change = change;
        this.own = own;
    }

    private void changed() {
        JsonArray a = new JsonArray();
        steps.forEach(a::add);
        change.accept(a.isEmpty() ? null : a);
    }

    private void set(JsonObject s, String key, String value) {
        if (value == null || value.isEmpty()) s.remove(key);
        else s.addProperty(key, value);
        changed();
    }

    @Override
    void draw(Ui ui) {
        int left = x + 8, top = y + 21, width = w - 16, at = ui.beginScroll("pasos", left, top, width, h - 48), row = at;
        if (steps.isEmpty()) {
            row += ui.wrapped("Todavía no hace nada. Agrega lo primero que tiene que pasar.", left + 2, row + 4, width - 10, Ui.FAINT) + 8;
        }
        for (int i = 0; i < steps.size(); i++) {
            JsonObject s = steps.get(i);
            String kind = Json.string(s, "do", "message");
            boolean vars = kind.equals("var") || kind.equals("set_var");
            int tall = vars ? 48 : kind.equals("close") ? 20 : 34;
            ui.box(left, row, width - 7, tall, 0xFF1A1224, 0xFF33224B);
            ui.text(String.valueOf(i + 1), left + 5, row + 6, Ui.ACCENT);
            if (ui.button(null, KINDS.getOrDefault(kind, kind), left + 16, row + 3, 170, 13, false, null))
                screen.open(ListPopup.one(left + 16, row + 17, 170, ListPopup.options(KINDS), kind, k -> { s.remove("value"); set(s, "do", k); }));
            int right = left + width - 10;
            if (ui.bare(Icon.TRASH, right - 11, row + 5, Ui.SOFT, "Quitar")) {
                steps.remove(i);
                changed();
                break;
            }
            if (i > 0 && ui.bare(Icon.UP, right - 25, row + 5, Ui.SOFT, "Antes")) {
                steps.add(i - 1, steps.remove(i));
                changed();
                break;
            }
            boolean server = !kind.equals("close") && !kind.equals("var") && !kind.equals("command") && !kind.equals("copy") && !kind.equals("sound");
            if (server) {
                ui.text("Espera", left + 192, row + 6, Ui.SOFT);
                String d = Json.string(s, "delay", ""), typed = ui.field("paso/" + i + "/espera", d, left + 232, row + 3, 34, 13, "0 s");
                if (!typed.equals(d)) set(s, "delay", typed.replaceAll("[^0-9.]", ""));
            }
            if (!kind.equals("close")) value(ui, s, i, kind, vars, left + 16, row + 18, width - 30);
            row += tall + 3;
        }
        ui.endScroll("pasos", at, row);
        int by = y + h - 21;
        if (ui.button(Icon.PLUS, "Agregar", left, by, 110, 15, false, null))
            screen.open(ListPopup.one(left, by - 150, 170, ListPopup.options(KINDS), null, k -> {
                JsonObject s = new JsonObject();
                s.addProperty("do", k);
                if (k.equals("set_var") || k.equals("var")) s.addProperty("op", "set");
                steps.add(s);
                changed();
            }));
        if (ui.button("Listo", x + w - 98, by, 90, 15)) close();
    }

    private void value(Ui ui, JsonObject s, int i, String kind, boolean vars, int vx, int vy, int width) {
        String now = Json.string(s, "value", "");
        if (vars) {
            String name = Json.string(s, "name", "");
            String typed = ui.field("paso/" + i + "/nombre", name, vx, vy, 120, 13, "Nombre de la variable");
            if (!typed.equals(name)) set(s, "name", typed.trim());
            if (ui.icon(Icon.VAR, vx + 122, vy, 13, false, "Elegir")) {
                List<ListPopup.Option> list = new ArrayList<>();
                if (kind.equals("var")) own.forEach((k, v) -> list.add(new ListPopup.Option(k, k, v)));
                else for (JsonObject d : EditorData.list("var_defs")) list.add(new ListPopup.Option(Json.string(d, "name", ""), Json.string(d, "name", ""), Json.string(d, "about", "")));
                if (list.isEmpty()) EditorScreen.notice(false, kind.equals("var") ? "Esta gui no tiene variables. Se agregan en sus ajustes, sin elegir ningún objeto." : "Todavía no hay. Se crean en la pestaña Variables.");
                else screen.open(ListPopup.one(vx, vy + 14, 160, list, name, n -> set(s, "name", n)));
            }
            Map<String, String> ops = new LinkedHashMap<>();
            ops.put("set", "Poner");
            ops.put("add", "Sumar");
            ops.put("toggle", "Cambiar entre si y no");
            String op = Json.string(s, "op", "set");
            if (ui.button(null, ops.getOrDefault(op, op), vx + 140, vy, 130, 13, false, null)) screen.open(ListPopup.one(vx + 140, vy + 14, 130, ListPopup.options(ops), op, o -> set(s, "op", o)));
            if (op.equals("toggle")) return;
            vy += 15;
        }
        String hint = switch (kind) {
            case "command" -> "/spawn";
            case "console" -> "give {jugador} diamond 1";
            case "message", "actionbar" -> "&aHola {jugador}";
            case "title" -> "&dTítulo\\nsubtítulo";
            case "event" -> "nombre que lee el plugin";
            case "action" -> "open_misiones";
            case "sound" -> "minecraft:entity.player.levelup";
            case "open" -> "Elige la gui";
            default -> "Valor";
        };
        boolean picks = kind.equals("open") || kind.equals("sound");
        String shown = now.replace('§', '&');
        String typed = ui.field("paso/" + i + "/valor", shown, vx, vy, width - 16, 13, hint);
        if (!typed.equals(shown)) set(s, "value", typed);
        int bx = vx + width - 14;
        if (kind.equals("open") && ui.icon(Icon.SCREEN, bx, vy, 13, false, "Elegir la gui")) screen.open(guis(bx - 190, vy + 14, now, id -> set(s, "value", id)));
        else if (kind.equals("sound") && ui.icon(Icon.NOTE, bx, vy, 13, false, "Elegir el sonido")) screen.open(new SoundPopup(now, id -> set(s, "value", id)));
        else if (!picks && ui.icon(Icon.VAR, bx, vy, 13, false, "Poner una variable")) screen.open(ListPopup.one(bx - 200, vy + 14, 214, EditorData.variables(own), null, n -> set(s, "value", now + "{" + n + "}")));
    }

    /** Las guis que se pueden abrir por su id. */
    static ListPopup guis(int x, int y, String now, Consumer<String> done) {
        List<ListPopup.Option> list = new ArrayList<>();
        for (JsonObject g : EditorData.list("guis"))
            if (Json.string(g, "kind", "").equals("created") || Json.flag(g, "opener", false))
                list.add(new ListPopup.Option(Json.string(g, "id", ""), Json.string(g, "name", ""), Json.string(g, "id", ""), Icon.ofTarget(Json.string(g, "target", ""))));
        return ListPopup.one(x, y, 210, list, now, done);
    }
}
