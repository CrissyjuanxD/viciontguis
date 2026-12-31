package com.crissyjuanxd.viciontguis.client.editor;

import com.crissyjuanxd.viciontguis.client.gui.engine.GuiTexts;
import com.crissyjuanxd.viciontguis.client.gui.engine.Colors;
import com.crissyjuanxd.viciontguis.client.gui.engine.GuiVars;
import com.crissyjuanxd.viciontguis.client.gui.engine.Json;
import com.crissyjuanxd.viciontguis.client.gui.engine.TextLook;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.minecraft.client.gui.cursor.StandardCursors;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;

/** Los renglones del panel de propiedades. Cada uno lee y cambia una clave de todos los objetos elegidos a la vez. */
final class Fields {
    static final int ROW = 16;
    private static final int LABEL = 68;
    private static final Set<String> TOGGLED = new HashSet<>();

    final DesignScreen screen;
    final Doc doc;
    final Ui ui;
    final int x, w;
    int y;
    /** Sobre qué se escribe: los objetos, un grupo o la gui misma. */
    List<JsonObject> targets;
    /** Lo que distingue unos campos de otros, para que el que se está escribiendo no salte a otro objeto. */
    private final String scope;

    Fields(DesignScreen screen, Ui ui, int x, int y, int w, List<JsonObject> targets, String scope) {
        this.screen = screen;
        this.doc = screen.doc;
        this.ui = ui;
        this.x = x;
        this.y = y;
        this.w = w;
        this.targets = targets;
        this.scope = scope;
    }

    // ---- Leer y escribir ----

    private boolean mixed(String key) {
        JsonElement first = targets.getFirst().get(key);
        for (JsonObject t : targets) if (!Objects.equals(first, t.get(key))) return true;
        return false;
    }

    String get(String key, String fallback) { return Json.string(targets.getFirst(), key, fallback); }

    boolean has(String key) { return Json.has(targets.getFirst(), key); }

    void set(String key, JsonElement value) {
        doc.edit("campo/" + scope + "/" + key, () -> { for (JsonObject t : targets) Doc.put(t, key, value == null ? null : value.deepCopy()); });
    }

    void set(String key, String value) { set(key, value == null || value.isEmpty() ? null : new JsonPrimitive(value)); }

    private void changed(String key) {
        // Un punto marca lo que ya no está como lo mandó el plugin; al pulsarlo vuelve
        if (doc.base == null) return;
        JsonObject o = targets.getFirst(), was = o == doc.gui ? doc.base : doc.original(o);
        if (was == null || Objects.equals(was.get(key), o.get(key))) return;
        ui.fill(x - 3, y + 5, 2, 5, Ui.ACCENT);
        if (ui.hover(x - 5, y + 2, 6, 11)) ui.hint("Cambiado. Clic para dejarlo como lo hace el plugin");
        if (ui.press(x - 5, y + 2, 6, 11)) {
            Ui.click();
            doc.edit(null, () -> { for (JsonObject t : targets) { JsonObject b = t == doc.gui ? doc.base : doc.original(t); if (b != null) Doc.put(t, key, b.get(key)); } });
        }
    }

    private void label(String label, String about) {
        ui.text(label, x + 1, y + 4, LABEL - 5, Ui.SOFT);
        if (ui.hover(x, y, LABEL, ROW - 1)) ui.hint(ui.width(label) > LABEL - 5 ? about == null ? label : label + "\n" + about : about);
    }

    private boolean off() { return !ui.visible(y, ROW); }

    // ---- Renglones ----

    /** Un título que se abre y se cierra. true si está abierto. */
    boolean section(String id, String title) { return section(id, title, true); }

    boolean section(String id, String title, boolean open) {
        String key = (open ? "" : "!") + id;
        // Las que empiezan cerradas guardan que se abrieron, y al revés
        boolean shown = open != TOGGLED.contains(key);
        y += 3;
        ui.fill(x - 4, y, w + 5, 13, 0xFF20142F);
        boolean over = ui.hover(x - 4, y, w + 5, 13);
        (shown ? Icon.DOWN : Icon.RIGHT).draw(ui.c, x - 1, y + 2, over ? Ui.TEXT : Ui.FAINT);
        ui.text(title, x + 11, y + 3, w - 12, over ? Ui.TEXT : 0xFFCDB4E8);
        if (over) ui.c.setCursor(StandardCursors.POINTING_HAND);
        if (ui.press(x - 4, y, w + 5, 13)) {
            Ui.click();
            if (!TOGGLED.remove(key)) TOGGLED.add(key);
        }
        y += 16;
        return shown;
    }

    void note(String text) {
        if (ui.visible(y, 40)) y += ui.wrapped(text, x + 1, y + 1, w - 2, Ui.FAINT) + 3;
        else y += 13;
    }

    void gap(int h) { y += h; }

    /** Número, porcentaje o cuenta con variables. Se arrastra desde su nombre. */
    void number(String label, String key, double fallback, String about) {
        if (!off()) {
            changed(key);
            label(label, about);
            measure(label, key, fallback, x + LABEL, w - LABEL, 0, about);
        }
        y += ROW;
    }

    void pair(String a, String keyA, double fallbackA, String b, String keyB, double fallbackB, String about) {
        if (!off()) {
            int half = (w - 4) / 2, la = Math.min(half / 2, ui.width(a) + 4), lb = Math.min(half / 2, ui.width(b) + 4);
            changed(keyA);
            changed(keyB);
            measure(a, keyA, fallbackA, x + la, half - la, x, about);
            measure(b, keyB, fallbackB, x + half + 4 + lb, half - lb, x + half + 4, about);
        }
        y += ROW;
    }

    private void measure(String name, String key, double fallback, int fx, int fw, int nameX, String about) {
        String id = scope + "/" + key;
        int hx = nameX == 0 ? x : nameX, hw = nameX == 0 ? LABEL - 2 : fx - nameX;
        if (nameX != 0) {
            ui.text(name, nameX + 1, y + 4, hw, Ui.SOFT);
            if (about != null && ui.hover(nameX, y, hw, ROW - 1)) ui.hint(about);
        }
        String now = mixed(key) ? "" : get(key, Doc.number(fallback).getAsString());
        // Arrastrar el nombre hacia los lados cambia el número
        if (ui.hover(hx, y, hw, ROW - 1) || ui.holding(id)) ui.c.setCursor(StandardCursors.RESIZE_EW);
        if (ui.press(hx, y, hw, ROW - 1)) {
            doc.settle();
            ui.hold(id);
        }
        if (ui.holding(id)) {
            double step = ui.shift ? 10 : ui.ctrl ? 0.1 : Math.abs(fallback) == 1 && !key.startsWith("row") ? 0.05 : 1, by = Math.floor((ui.mx - ui.heldX) / 3) * step;
            if (by != 0) {
                ui.heldX += (float) (Math.floor((ui.mx - ui.heldX) / 3) * 3);
                doc.edit("campo/" + id, () -> {
                    for (JsonObject t : targets) {
                        if (!Json.has(t, key)) t.add(key, Doc.number(fallback));
                        Doc.moveKey(t, key, by, 100);
                    }
                });
            }
        }
        String typed = ui.field(id, now, fx, y, fw - 1, ROW - 2, mixed(key) ? "varios" : "");
        if (!typed.equals(now)) write(key, typed.trim(), fallback);
    }

    private void write(String key, String typed, double fallback) {
        if (typed.isEmpty() || typed.equals("-")) {
            set(key, (JsonElement) null);
            return;
        }
        try {
            double d = Double.parseDouble(typed.replace(',', '.'));
            set(key, d == fallback && doc.base == null ? null : Doc.number(d));
        } catch (NumberFormatException e) {
            if (typed.endsWith("%") || GuiVars.has(typed)) set(key, typed);
        }
    }

    void slider(String label, String key, float min, float max, float fallback, String about) {
        if (!off()) {
            changed(key);
            label(label, about);
            String raw = get(key, null);
            if (raw != null && GuiVars.has(raw)) measure(label, key, fallback, x + LABEL, w - LABEL, 0, about);
            else {
                float now = Json.number(targets.getFirst(), key, fallback);
                float next = ui.slider(scope + "/" + key, now, min, max, x + LABEL, y + 2, w - LABEL - 31);
                next = max - min > 20 ? Math.round(next) : Math.round(next * 100) / 100f;
                if (next != now && ui.holding(scope + "/" + key)) set(key, Math.abs(next - fallback) < 0.001f && doc.base == null ? null : Doc.number(next));
                String shown = max == 1f && min == 0f ? Math.round(now * 100) + "" : Doc.number(now).getAsString(), typed = ui.field(scope + "/" + key + "/n", shown, x + w - 28, y, 27, ROW - 2, "");
                if (!typed.equals(shown)) try {
                    double d = Double.parseDouble(typed.replace(',', '.').trim());
                    set(key, Doc.number(max == 1f && min == 0f ? d / 100 : d));
                } catch (NumberFormatException e) {
                    if (GuiVars.has(typed)) set(key, typed.trim());
                }
            }
        }
        y += ROW;
    }

    void text(String label, String key, String placeholder, String about) { text(label, key, placeholder, about, true); }

    /** Los que se leen en la gui y llevan colores. */
    private static final Set<String> RICH = Set.of("text", "message", "tooltip", "item_name", "item_lore");

    void text(String label, String key, String placeholder, String about, boolean vars) {
        if (!off()) {
            changed(key);
            label(label, about);
            String now = mixed(key) ? "" : get(key, "");
            int fw = w - LABEL - (vars ? 13 : 0);
            String hint = mixed(key) ? "varios" : placeholder;
            String typed = RICH.contains(key) ? ui.rich(scope + "/" + key, now, x + LABEL, y, fw - 1, ROW - 2, hint, false) : ui.field(scope + "/" + key, now, x + LABEL, y, fw - 1, ROW - 2, hint);
            if (!typed.equals(now)) set(key, typed);
            if (vars) variable(key, x + w - 11, y + 3);
        }
        y += ROW;
    }

    private static final String IMAGE = "{img", ITEM = "{item";

    /** Pone algo en un texto, por donde iba el cursor. Con end, lo seleccionado queda en medio. */
    private void put(String key, String what, String end) {
        boolean list = targets.getFirst().get(key) instanceof JsonArray;
        String now = list ? String.join("\n", Json.strings(targets.getFirst(), key)) : get(key, "");
        String next = GuiTexts.fromTyped(ui.put(scope + "/" + key, now.replace('\u00a7', '&'), what, end));
        set(key, list ? strings(List.of(next.split("\n", -1))) : new JsonPrimitive(next));
    }

    /** Pone en el texto lo elegido en la lista de formatos; una imagen o un item se eligen antes. */
    void insert(String key, String what) {
        java.util.function.Consumer<String> add = s -> put(key, s, s.equals("&+") ? "&-" : s.equals("&l") || s.startsWith("&#") ? "&r" : s.endsWith("%") ? "0%" : s.startsWith("&<") && !s.endsWith("&<>") ? "&<>" : null);
        if (what.equals(IMAGE)) screen.open(new TexturePopup("", id -> { if (id != null) add.accept("{img:" + id + "~12}"); }));
        else if (what.equals(ITEM)) screen.open(new ItemPopup((id, stack, json) -> {
            var model = stack.get(net.minecraft.component.DataComponentTypes.ITEM_MODEL);
            var data = stack.get(net.minecraft.component.DataComponentTypes.CUSTOM_MODEL_DATA);
            var own = stack.getItem().getComponents().get(net.minecraft.component.DataComponentTypes.ITEM_MODEL);
            String custom = data != null && !data.floats().isEmpty() ? "#" + Math.round(data.floats().getFirst()) : model != null && !model.equals(own) ? "#" + model : "";
            add.accept("{item:" + net.minecraft.registry.Registries.ITEM.getId(stack.getItem()) + custom + "~12}");
        }));
        else add.accept(what);
    }

    /** Lo que se puede poner en medio de un cartel para que solo cambie una parte. */
    static List<ListPopup.Option> formats() {
        List<ListPopup.Option> l = new ArrayList<>();
        l.add(new ListPopup.Option("&#FF5AD2", "Color", "&#RRGGBB o &a, &b, &c..."));
        l.add(new ListPopup.Option("&l", "Negrita", "&l"));
        l.add(new ListPopup.Option("&r", "Volver a lo normal", "&r"));
        l.add(new ListPopup.Option("&+", "Brillo que pasa", "&+ hasta &-"));
        for (TextLook.Effect e : TextLook.Effect.values()) if (e != TextLook.Effect.GLIMMER) l.add(new ListPopup.Option("&<" + e.key + ">", e.label, "&<" + e.key + "> hasta &<>"));
        for (TextLook.Border b : TextLook.Border.values()) l.add(new ListPopup.Option("&<" + b.key + ">", "Borde: " + b.label, "&<" + b.key + "> hasta &<>"));
        for (Fonts.Entry f : Fonts.all()) if (!f.id().equals("minecraft:default")) l.add(new ListPopup.Option("&<fuente=" + f.id() + ">", "Fuente: " + f.name(), "hasta &<>"));
        l.add(new ListPopup.Option("&<>", "Fin del efecto", "&<>"));
        l.add(new ListPopup.Option("&<wave+fuerza=1.6>\u25BC&<>", "Flecha que sube y baja", "&<wave+fuerza=1.6>\u25BC&<>"));
        l.add(new ListPopup.Option(IMAGE, "Imagen o textura animada", "{img:textura~alto}"));
        l.add(new ListPopup.Option(ITEM, "Item", "{item:id~alto}"));
        l.add(new ListPopup.Option("50%", "Más grande", "50%palabra. 0% vuelve"));
        l.add(new ListPopup.Option("-30%", "Más pequeño", "-30%palabra. 0% vuelve"));
        l.add(new ListPopup.Option("\n[left]", "Línea a la izquierda", "[left]"));
        l.add(new ListPopup.Option("\n[center]", "Línea al centro", "[center]"));
        l.add(new ListPopup.Option("\n[right]", "Línea a la derecha", "[right]"));
        l.add(new ListPopup.Option("\n[justify]", "Línea justificada", "[justify]"));
        l.add(new ListPopup.Option("{lang:clave~texto}", "Texto traducido", "Según el idioma de cada uno"));
        return l;
    }

    /** Texto de varias líneas, a todo lo ancho. */
    void lines(String label, String key, int rows, String placeholder, String about) {
        int h = rows * 10 + 7;
        if (ui.visible(y, h + 12)) {
            changed(key);
            ui.text(label, x + 1, y + 2, w - 16, Ui.SOFT);
            if (about != null && ui.hover(x, y, w - 14, 11)) ui.hint(about);
            variable(key, x + w - 11, y + 1);
            boolean list = !targets.isEmpty() && targets.getFirst().get(key) instanceof JsonArray, many = key.equals("tooltip") || key.equals("item_lore");
            String now = list ? String.join("\n", Json.strings(targets.getFirst(), key)) : get(key, "");
            String typed = ui.rich(scope + "/" + key, now, x, y + 11, w - 1, h, placeholder, true);
            if (!typed.equals(now)) set(key, typed.isEmpty() ? null : many ? strings(List.of(typed.split("\n", -1))) : new JsonPrimitive(typed));
        }
        y += h + 14;
    }

    static JsonArray strings(Iterable<String> list) {
        JsonArray a = new JsonArray();
        list.forEach(a::add);
        return a;
    }

    /** El botón que pone una {variable} por donde iba el cursor. */
    private void variable(String key, int vx, int vy) {
        if (!ui.bare(Icon.VAR, vx, vy, Ui.FAINT, "Poner una variable: un valor que cambia solo")) return;
        screen.open(ListPopup.one(vx - 220, vy + 12, 240, EditorData.variables(screen.ownVars()), null, n -> put(key, "{" + n + "}", null)));
    }

    void flag(String label, String key, boolean fallback, String about) {
        if (!off()) {
            changed(key);
            boolean now = Json.flag(targets.getFirst(), key, fallback), next = ui.flag(label, now, x + 1, y + 1, w - 2, about);
            if (next != now) set(key, next == fallback && doc.base == null ? null : new JsonPrimitive(next));
        }
        y += ROW - 1;
    }

    void color(String label, String key, String fallback, boolean clear, String about) {
        if (!off()) {
            changed(key);
            label(label, about);
            String now = get(key, null);
            int argb = Colors.parse(now == null ? fallback : now, 0), bx = x + LABEL, bw = w - LABEL - 1;
            boolean over = ui.hover(bx, y, bw, ROW - 2);
            ui.box(bx, y, bw, ROW - 2, Ui.BOX, over ? 0xFF7A52AE : Ui.EDGE);
            ColorPopup.checker(ui, bx + 2, y + 2, 14, ROW - 6);
            ui.fill(bx + 2, y + 2, 14, ROW - 6, argb);
            ui.text(mixed(key) ? "varios" : now == null ? fallback == null ? "Sin color" : fallback : now, bx + 20, y + 4, bw - 22, now == null ? Ui.FAINT : Ui.TEXT);
            if (over) ui.c.setCursor(StandardCursors.POINTING_HAND);
            if (ui.pressRight(bx, y, bw, ROW - 2)) screen.open(ListPopup.one(bx, y + ROW, 170, EditorData.variables(screen.ownVars()), null, n -> set(key, "{" + n + "}")));
            else if (ui.press(bx, y, bw, ROW - 2)) {
                Ui.click();
                screen.open(new ColorPopup(bx, y + ROW, now, Colors.parse(fallback, -1), clear, v -> set(key, v)));
            }
        }
        y += ROW;
    }

    void choice(String label, String key, Map<String, String> options, String fallback, String about) {
        if (!off()) {
            changed(key);
            label(label, about);
            String now = get(key, fallback);
            if (ui.button(null, mixed(key) ? "varios" : options.getOrDefault(now, now), x + LABEL, y, w - LABEL - 1, ROW - 2, false, about))
                screen.open(ListPopup.one(x + LABEL, y + ROW, w - LABEL, ListPopup.options(options), now, v -> set(key, v.equals(fallback) && doc.base == null ? null : new JsonPrimitive(v))));
        }
        y += ROW;
    }

    static Map<String, String> map(String... pairs) {
        Map<String, String> m = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) m.put(pairs[i], pairs[i + 1]);
        return m;
    }

    private boolean picker(String label, String key, String shown, String about, boolean canClear) {
        changed(key);
        label(label, about);
        boolean clear = canClear && has(key);
        boolean pressed = ui.button(null, shown, x + LABEL, y, w - LABEL - (clear ? 13 : 1), ROW - 2, false, about);
        if (clear && ui.bare(Icon.CLOSE, x + w - 10, y + 3, Ui.FAINT, "Quitar")) set(key, (JsonElement) null);
        return pressed;
    }

    void texture(String label, String key, String about) {
        if (!off()) {
            String now = get(key, null);
            net.minecraft.util.Identifier id = now == null ? null : net.minecraft.util.Identifier.tryParse(now);
            if (picker(label, key, mixed(key) ? "varios" : id == null ? now == null ? "Elegir..." : now : TexturePopup.name(id), now == null ? about : now, true)) screen.open(new TexturePopup(now, t -> screen.textureChosen(this, key, t)));
        }
        y += ROW;
    }

    void sound(String label, String key) {
        if (!off()) {
            String now = get(key, null);
            if (picker(label, key, now == null ? "Ninguno" : now.substring(now.indexOf(':') + 1), now, true)) screen.open(new SoundPopup(now, s -> set(key, s)));
        }
        y += ROW;
        if (has(key)) {
            String base = key.substring(0, key.lastIndexOf('_'));
            pairSmall("Tono", base + "_pitch", "Volumen", base + "_volume");
        }
    }

    private void pairSmall(String a, String keyA, String b, String keyB) {
        if (!off()) {
            int half = (w - 4) / 2;
            for (int i = 0; i < 2; i++) {
                String key = i == 0 ? keyA : keyB, now = get(key, "1");
                int fx = x + i * (half + 4);
                ui.text(i == 0 ? a : b, fx + 6, y + 4, half - 36, Ui.FAINT);
                String typed = ui.field(scope + "/" + key, now, fx + half - 30, y, 29, ROW - 2, "1");
                if (!typed.equals(now)) write(key, typed.trim(), 1);
            }
        }
        y += ROW;
    }

    void anim(String label, String key, AnimPopup.Kind kind) {
        if (!off()) {
            JsonElement now = targets.getFirst().get(key);
            if (picker(label, key, mixed(key) ? "varios" : animName(now, kind), null, true)) screen.open(new AnimPopup(kind, now, v -> set(key, v)));
        }
        y += ROW;
    }

    private static String animName(JsonElement a, AnimPopup.Kind kind) {
        if (a == null || a.isJsonNull()) return "Ninguna";
        String type = a.isJsonPrimitive() ? a.getAsString() : a.isJsonObject() ? a.getAsJsonObject().has("type") && a.getAsJsonObject().get("type").isJsonPrimitive() ? a.getAsJsonObject().get("type").getAsString() : "varias" : "varias";
        return AnimPopup.label(kind, type);
    }

    void steps(String label, String key) {
        if (!off()) {
            JsonArray now = Json.array(targets.getFirst(), key);
            int n = now == null ? 0 : now.size();
            if (picker(label, key, n == 0 ? "Nada" : n == 1 ? "1 paso" : n + " pasos", "Lo que pasa, en orden: abrir otra gui, un comando, dar algo...", n > 0))
                screen.open(new StepsPopup(label, now, screen.ownVars(), v -> set(key, v == null || v.isEmpty() ? null : v)));
        }
        y += ROW;
    }

    /** Varios a la vez, con su nombre en el botón. */
    void many(String label, String key, List<ListPopup.Option> options, String none, String about) {
        if (!off()) {
            List<String> now = Json.strings(targets.getFirst(), key), names = new ArrayList<>();
            for (ListPopup.Option o : options) if (now.contains(o.key())) names.add(o.label());
            if (picker(label, key, names.isEmpty() ? none : String.join(", ", names), about, false))
                screen.open(ListPopup.many(x + LABEL, y + ROW, w - LABEL, options, now, s -> set(key, s.isEmpty() ? null : strings(s))));
        }
        y += ROW;
    }

    /** Los nueve sitios de los que puede colgar algo. */
    void corners(String label, String key, String fallback, String about) {
        if (ui.visible(y, 34)) {
            changed(key);
            label(label, about);
            String now = get(key, fallback);
            String[] names = {"top_left", "top_center", "top_right", "left", "center", "right", "bottom_left", "bottom_center", "bottom_right"};
            int bx = x + LABEL + 2;
            ui.box(bx - 2, y, 47, 32, 0xFF180F24, Ui.EDGE);
            for (int i = 0; i < 9; i++) {
                int cx = bx + i % 3 * 15, cy = y + 2 + i / 3 * 10;
                boolean on = names[i].equals(now) || i == 1 && now.equals("top") || i == 7 && now.equals("bottom"), over = ui.hover(cx - 1, cy - 1, 15, 10);
                ui.fill(cx + 4, cy + 2, 5, 4, on ? Ui.ACCENT : over ? Ui.TEXT : Ui.EDGE);
                if (over) ui.c.setCursor(StandardCursors.POINTING_HAND);
                if (ui.press(cx - 1, cy - 1, 15, 10)) {
                    Ui.click();
                    screen.corner(this, key, names[i], fallback);
                }
            }
        }
        y += 35;
    }

    boolean button(Icon icon, String label, String about) {
        boolean pressed = !off() && ui.button(icon, label, x, y, w - 1, ROW - 1, false, about);
        y += ROW + 1;
        return pressed;
    }

    /** Un renglón propio de quien lo pide. */
    void custom(String label, String shown, String about, Supplier<Popup> open) {
        if (!off()) {
            label(label, about);
            if (ui.button(null, shown, x + LABEL, y, w - LABEL - 1, ROW - 2, false, about)) screen.open(open.get());
        }
        y += ROW;
    }
}
