package com.crissyjuanxd.viciontguis.client.editor;

import com.crissyjuanxd.viciontguis.client.gui.engine.Json;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

/** La gui que se está editando: sus objetos, lo que hay elegido y cómo deshacer cada cambio. */
final class Doc {
    private static final int UNDO_MAX = 120;
    static final String LIKE = "_like";

    final String id;
    /** created: hecha aquí; plugin: la arma un plugin y solo se guardan los cambios; row: la fila de una lista de puestos. */
    final String kind;
    /** Lo que mandó el plugin, sin cambios. */
    final JsonObject base;
    /** Nombre, cuándo sale, inventario... Solo en las creadas. */
    JsonObject def;
    JsonObject gui;
    /** Los elegidos, por identidad: son los mismos objetos que están en gui. */
    final List<JsonObject> selected = new ArrayList<>();
    /** El grupo elegido entero, o null. */
    String group;
    boolean dirty;
    /** Cambia con cada edición, para saber cuándo volver a armar la vista. */
    int revision;
    Consumer<JsonObject> commit;

    private record Snapshot(String gui, String def, List<Integer> selected, String group) {}

    private final Deque<Snapshot> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
    private String lastKey;
    private long lastAt;

    Doc(String id, String kind, JsonObject gui, JsonObject def, JsonObject base) {
        this.id = id;
        this.kind = kind;
        this.gui = gui;
        this.def = def;
        this.base = base;
        if (Json.array(gui, "elements") == null) gui.add("elements", new JsonArray());
        Set<String> used = new HashSet<>();
        // Los objetos sin id propio reciben uno al vuelo, para poder distinguirlos en la lista
        for (JsonObject e : elements()) if (!Json.has(e, "id") && !plugin()) e.addProperty("id", free(Json.string(e, "type", "objeto"), used));
    }

    boolean created() { return kind.equals("created"); }

    boolean plugin() { return kind.equals("plugin"); }

    boolean row() { return kind.equals("row"); }

    String target() { return Json.string(gui, "target", "screen"); }

    boolean container() { return target().equals("container"); }

    boolean menu() { return target().equals("screen") || container(); }

    boolean replaces() { return container() && !Json.strings(gui, "replace").isEmpty(); }

    String name() { return def == null ? id : Json.string(def, "name", id); }

    List<JsonObject> elements() { return EditorData.objects(Json.array(gui, "elements")); }

    List<JsonObject> groups() { return EditorData.objects(Json.array(gui, "groups")); }

    JsonObject groupJson(String id) {
        for (JsonObject g : groups()) if (Json.string(g, "id", "").equals(id)) return g;
        return null;
    }

    List<JsonObject> members(String group) {
        List<JsonObject> list = new ArrayList<>();
        for (JsonObject e : elements()) if (Objects.equals(Json.string(e, "group", null), group)) list.add(e);
        return list;
    }

    static String id(JsonObject e) { return Json.string(e, "id", Json.string(e, "type", "?")); }

    String free(String wanted, Set<String> more) {
        String clean = wanted.toLowerCase().replaceAll("[^a-z0-9_]+", "_");
        Set<String> used = new HashSet<>(more);
        for (JsonObject e : elements()) used.add(id(e));
        for (JsonObject g : groups()) used.add(Json.string(g, "id", ""));
        String base = clean.replaceAll("_?\\d+$", "");
        if (base.isEmpty()) base = "objeto";
        String name = used.contains(clean) ? null : clean;
        for (int n = 2; name == null; n++) if (!used.contains(base + "_" + n)) name = base + "_" + n;
        more.add(name);
        return name;
    }

    // ---- Elegir ----

    void select(JsonObject e, boolean more) {
        if (!more) selected.clear();
        group = null;
        if (e == null) return;
        if (more && isSelected(e)) selected.removeIf(x -> x == e);
        else selected.add(e);
    }

    void selectGroup(String id) {
        selected.clear();
        selected.addAll(members(id));
        group = id;
    }

    boolean isSelected(JsonObject e) {
        for (JsonObject s : selected) if (s == e) return true;
        return false;
    }

    // ---- Cambiar ----

    /** key igual a la del cambio anterior y poco después: cuenta como el mismo, así arrastrar es un solo paso atrás. */
    void edit(String key, Runnable change) {
        long now = System.currentTimeMillis();
        if (key == null || !key.equals(lastKey) || now - lastAt > 1200 && !key.startsWith("drag")) {
            undo.push(snapshot());
            while (undo.size() > UNDO_MAX) undo.removeLast();
        }
        redo.clear();
        lastKey = key;
        lastAt = now;
        change.run();
        touch();
    }

    /** Termina el cambio que se estaba juntando: lo siguiente será otro paso. */
    void settle() { lastKey = null; }

    void touch() {
        dirty = true;
        revision++;
    }

    private Snapshot snapshot() {
        List<JsonObject> all = elements();
        List<Integer> at = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) if (isSelected(all.get(i))) at.add(i);
        return new Snapshot(gui.toString(), def == null ? null : def.toString(), at, group);
    }

    private void restore(Snapshot s) {
        gui = JsonParser.parseString(s.gui).getAsJsonObject();
        if (s.def != null) def = JsonParser.parseString(s.def).getAsJsonObject();
        selected.clear();
        List<JsonObject> all = elements();
        for (int i : s.selected) if (i < all.size()) selected.add(all.get(i));
        group = s.group;
        lastKey = null;
        touch();
    }

    boolean canUndo() { return !undo.isEmpty(); }

    boolean canRedo() { return !redo.isEmpty(); }

    void undo() {
        if (undo.isEmpty()) return;
        redo.push(snapshot());
        restore(undo.pop());
    }

    void redo() {
        if (redo.isEmpty()) return;
        undo.push(snapshot());
        restore(redo.pop());
    }

    /** null quita la clave. */
    static void put(JsonObject o, String key, JsonElement value) {
        if (value == null || value.isJsonNull()) o.remove(key);
        else o.add(key, value);
    }

    static JsonPrimitive number(double d) {
        d = Math.round(d * 100) / 100d;
        return d == Math.rint(d) ? new JsonPrimitive((long) d) : new JsonPrimitive(d);
    }

    void add(JsonObject e, int at) {
        JsonArray a = Json.array(gui, "elements");
        List<JsonElement> all = new ArrayList<>(a.asList());
        all.add(Math.clamp(at, 0, all.size()), e);
        setElements(all);
    }

    private void setElements(List<? extends JsonElement> all) {
        JsonArray a = new JsonArray();
        all.forEach(a::add);
        gui.add("elements", a);
    }

    /** Los objetos y grupos metidos en una zona que se desplaza. */
    List<JsonObject> inside(String zone) {
        List<JsonObject> list = new ArrayList<>();
        for (JsonObject e : elements()) if (zone.equals(Json.string(e, "scroll_in", null))) list.add(e);
        for (JsonObject g : EditorData.objects(Json.array(gui, "groups"))) if (zone.equals(Json.string(g, "scroll_in", null))) list.add(g);
        return list;
    }

    void delete() {
        if (selected.isEmpty()) return;
        edit(null, () -> {
            for (JsonObject e : selected) if (Json.string(e, "type", "").equals("scroll")) inside(id(e)).forEach(m -> m.remove("scroll_in"));
            List<JsonObject> keep = new ArrayList<>();
            for (JsonObject e : elements()) if (!isSelected(e)) keep.add(e);
            setElements(keep);
            selected.clear();
            group = null;
            cleanGroups();
        });
    }

    /** Copias de los elegidos, puestas un poco más allá. */
    void paste(List<JsonObject> copies, JsonObject groupCopy, double dx, double dy) {
        if (copies.isEmpty()) return;
        edit(null, () -> {
            Set<String> used = new HashSet<>();
            String g = null;
            if (groupCopy != null) {
                JsonObject n = groupCopy.deepCopy();
                g = free(Json.string(n, "id", "grupo"), used);
                n.addProperty("id", g);
                shift(n, dx, dy);
                groupList().add(n);
            }
            List<JsonObject> fresh = new ArrayList<>();
            Map<String, String> renamed = new HashMap<>();
            for (JsonObject c : copies) {
                JsonObject n = c.deepCopy();
                n.addProperty("id", free(id(n), used));
                if (Json.string(n, "type", "").equals("scroll")) renamed.put(id(c), id(n));
                n.remove(LIKE);
                ownSlots(n);
                if (g != null) n.addProperty("group", g);
                else {
                    if (groupJson(Json.string(n, "group", "")) == null) n.remove("group");
                    shift(n, dx, dy);
                }
                add(n, Integer.MAX_VALUE);
                fresh.add(n);
            }
            for (JsonObject n : fresh) if (n.has("scroll_in") && renamed.containsKey(Json.string(n, "scroll_in", ""))) n.addProperty("scroll_in", renamed.get(Json.string(n, "scroll_in", "")));
            selected.clear();
            selected.addAll(fresh);
            group = g;
        });
    }

    /** Cuántos slots propios hacen falta para los que enseña el diseño. */
    int slotCount() {
        int n = 0;
        for (JsonObject e : elements()) if (showsOwn(e)) n = Math.max(n, slotEnd(e));
        return n;
    }

    /** Unos slots repetidos enseñarían los mismos items dos veces: la copia sigue contando desde el último. */
    private void ownSlots(JsonObject n) {
        if (!container() || replaces() || !showsOwn(n)) return;
        int from = Json.integer(n, "first_slot", 0), to = slotEnd(n), last = slotCount();
        for (JsonObject e : elements()) {
            if (!showsOwn(e) || from >= slotEnd(e) || to <= Json.integer(e, "first_slot", 0)) continue;
            if (last < 54) n.addProperty("first_slot", last);
            return;
        }
    }

    private static boolean showsOwn(JsonObject e) {
        return Json.string(e, "type", "").equals("slots") && Json.string(e, "inventory", "container").equals("container");
    }

    private static int slotEnd(JsonObject e) {
        return Json.integer(e, "first_slot", 0) + Math.max(1, Json.integer(e, "columns", 1)) * Math.max(1, Json.integer(e, "rows", 1));
    }

    static void shift(JsonObject o, double dx, double dy) {
        moveKey(o, "x", dx, 0);
        moveKey(o, "y", dy, 0);
    }

    /** Suma a un número; si está en porcentaje, whole dice cuánto es el 100%. Las cuentas con variables no se tocan. */
    static void moveKey(JsonObject o, String key, double by, double whole) {
        if (by == 0) return;
        String s = Json.string(o, key, "0").trim();
        try {
            if (s.endsWith("%")) {
                if (whole > 0) o.addProperty(key, number(Double.parseDouble(s.substring(0, s.length() - 1)) + by / whole * 100).getAsString() + "%");
            } else o.add(key, number(Double.parseDouble(s) + by));
        } catch (NumberFormatException e) {
            if (s.startsWith("{") || s.contains("{")) o.addProperty(key, shiftExpression(s, by));
        }
    }

    // "{vida}*4" movido 10 es "{vida}*4+10"; moverlo otra vez cambia ese último número
    private static String shiftExpression(String s, double by) {
        var m = java.util.regex.Pattern.compile("^\\((.*)\\)([+-]\\d+(?:\\.\\d+)?)$").matcher(s);
        double now = 0;
        if (m.matches()) {
            s = m.group(1);
            now = Double.parseDouble(m.group(2));
        }
        double next = Math.round((now + by) * 100) / 100d;
        return next == 0 ? s : "(" + s + ")" + (next > 0 ? "+" : "") + number(next).getAsString();
    }

    private JsonArray groupList() {
        JsonArray a = Json.array(gui, "groups");
        if (a == null) gui.add("groups", a = new JsonArray());
        return a;
    }

    /** Une los elegidos en un solo objeto. */
    void join() {
        if (selected.size() < 2) return;
        edit(null, () -> {
            JsonObject g = new JsonObject();
            String id = free("grupo", new HashSet<>());
            g.addProperty("id", id);
            groupList().add(g);
            // Quedan seguidos en las capas, a la altura del que estaba más arriba
            List<JsonObject> all = elements(), out = new ArrayList<>(), mine = new ArrayList<>();
            int last = 0;
            for (int i = 0; i < all.size(); i++) if (isSelected(all.get(i))) last = i;
            for (int i = 0; i < all.size(); i++) {
                JsonObject e = all.get(i);
                if (isSelected(e)) {
                    e.addProperty("group", id);
                    mine.add(e);
                } else out.add(e);
                if (i == last) out.addAll(mine);
            }
            setElements(out);
            group = id;
            cleanGroups();
        });
    }

    /** Vuelve a separar un grupo, dejando cada objeto donde se ve. */
    void split() {
        if (group == null) return;
        edit(null, () -> {
            JsonObject g = groupJson(group);
            double dx = Json.number(g, "x", 0), dy = Json.number(g, "y", 0);
            for (JsonObject e : members(group)) {
                e.remove("group");
                shift(e, dx, dy);
            }
            group = null;
            cleanGroups();
        });
    }

    private void cleanGroups() {
        JsonArray a = Json.array(gui, "groups");
        if (a == null) return;
        JsonArray keep = new JsonArray();
        for (JsonObject g : EditorData.objects(a)) if (!members(Json.string(g, "id", "")).isEmpty()) keep.add(g);
        if (keep.isEmpty()) gui.remove("groups");
        else gui.add("groups", keep);
    }

    /** by: 1 un paso hacia delante, -1 hacia atrás, y los extremos del todo. */
    void order(int by) {
        if (selected.isEmpty()) return;
        edit(null, () -> {
            List<JsonObject> all = new ArrayList<>(elements()), mine = new ArrayList<>();
            for (JsonObject e : all) if (isSelected(e)) mine.add(e);
            int first = all.size();
            for (int i = all.size() - 1; i >= 0; i--) if (isSelected(all.get(i))) first = i;
            all.removeIf(this::isSelected);
            int to = by == Integer.MAX_VALUE ? all.size() : by == Integer.MIN_VALUE ? 0 : Math.clamp((long) first + by, 0, all.size());
            all.addAll(to, mine);
            setElements(all);
        });
    }

    /** Cambia un objeto por otros en su misma capa, y los deja elegidos. */
    void replace(JsonObject old, List<JsonObject> by) {
        List<JsonObject> all = new ArrayList<>();
        Set<String> used = new HashSet<>();
        for (JsonObject n : by) n.addProperty("id", free(id(n), used));
        for (JsonObject e : elements()) {
            if (e == old) all.addAll(by);
            else all.add(e);
        }
        setElements(all);
        selected.clear();
        selected.addAll(by);
        group = null;
    }

    /** Pone los elegidos justo antes de otro en el orden de dibujo; null los deja encima de todos. */
    void place(JsonObject before) {
        if (isSelected(before)) return;
        edit(null, () -> {
            List<JsonObject> all = new ArrayList<>(elements()), mine = new ArrayList<>();
            for (JsonObject e : all) if (isSelected(e)) mine.add(e);
            all.removeIf(this::isSelected);
            int to = all.size();
            for (int i = 0; i < all.size(); i++) if (all.get(i) == before) to = i;
            all.addAll(to, mine);
            setElements(all);
        });
    }

    // ---- Parecidos: un cambio que vale para fila_1, fila_2... ----

    /** "fila_3" y "fila_12_texto" dan "fila_*" y "fila_*"... solo si hay otros iguales; null si no. */
    String pattern(JsonObject e) {
        String id = id(e);
        var m = java.util.regex.Pattern.compile("^(.*?[^0-9])\\d+$").matcher(id);
        if (!m.matches()) return null;
        String p = m.group(1) + "*";
        int n = 0;
        for (JsonObject x : elements()) if (like(p, id(x)) && Objects.equals(Json.string(x, "type", ""), Json.string(e, "type", ""))) n++;
        return n > 1 ? p : null;
    }

    static boolean like(String pattern, String id) {
        return pattern.endsWith("*") ? id.startsWith(pattern.substring(0, pattern.length() - 1)) : pattern.equals(id);
    }

    /** Lo que cambió de un objeto respecto a como lo manda el plugin. */
    private static JsonObject changes(JsonObject base, JsonObject now) {
        JsonObject out = new JsonObject();
        Set<String> keys = new HashSet<>(base.keySet());
        keys.addAll(now.keySet());
        keys.remove("id");
        keys.remove(LIKE);
        for (String k : keys) if (!Objects.equals(base.get(k), now.get(k))) out.add(k, now.has(k) ? now.get(k) : JsonNull.INSTANCE);
        return out;
    }

    /** La gui como se va a ver: con los cambios de "parecidos" puestos en todos y {original} resuelto. */
    JsonObject view() {
        JsonObject out = gui.deepCopy();
        if (base == null) return out;
        List<JsonObject> before = EditorData.objects(Json.array(base, "elements")), now = EditorData.objects(Json.array(out, "elements"));
        for (JsonObject e : now) {
            JsonObject b = find(before, id(e));
            String text = Json.string(e, "text", "");
            if (b != null && text.contains("{original}")) e.addProperty("text", text.replace("{original}", Json.string(b, "text", "")));
        }
        for (JsonObject e : now) {
            String pattern = Json.string(e, LIKE, null);
            JsonObject b = pattern == null ? null : find(before, id(e));
            if (b == null) continue;
            JsonObject changes = changes(b, e);
            for (JsonObject x : now) {
                JsonObject bx = x == e || !like(pattern, id(x)) ? null : find(before, id(x));
                if (bx != null) for (Map.Entry<String, JsonElement> c : changes.entrySet()) {
                    String k = c.getKey();
                    if (!Objects.equals(bx.get(k), x.get(k))) continue;
                    if (k.equals("x") || k.equals("y")) moveKey(x, k, Json.number(e, k, 0) - Json.number(b, k, 0), 0);
                    else put(x, k, c.getValue());
                }
            }
        }
        return out;
    }

    private static JsonObject find(List<JsonObject> list, String id) {
        for (JsonObject e : list) if (id(e).equals(id)) return e;
        return null;
    }

    /** Cómo lo manda el plugin, para enseñar qué se cambió y poder volver atrás. */
    JsonObject original(JsonObject e) {
        return base == null ? null : find(EditorData.objects(Json.array(base, "elements")), id(e));
    }
}
