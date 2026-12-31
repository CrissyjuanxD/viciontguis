package com.crissyjuanxd.viciontguis.client.gui.engine;

import com.crissyjuanxd.viciontguis.client.gui.GuiElement;
import com.crissyjuanxd.viciontguis.client.gui.GuiElementFactory;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.font.TextRenderer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Una lista de puestos: cada fila sube o baja sola cuando cambia el orden. Cómo se ve una fila se arma con objetos
 * normales en "row", que leen {puesto}, {nombre}, {valor}, {yo} y lo demás que traiga cada entrada.
 */
public final class Ranking {
    /** Cómo viaja una fila de un puesto a otro. */
    public enum Travel {
        SLIDE("slide", "Deslizar"), ARC("arc", "Rodear a la otra"), JUMP("jump", "Saltar"), FADE("fade", "Desvanecer y aparecer"),
        FLIP("flip", "Voltear"), STEP("step", "Puesto por puesto"), NONE("none", "Cambiar de golpe");

        public final String key, label;
        Travel(String key, String label) { this.key = key; this.label = label; }

        static Travel of(String key) {
            for (Travel t : values()) if (t.key.equalsIgnoreCase(key)) return t;
            return SLIDE;
        }
    }

    public static final class Row {
        public final String id;
        public List<GuiElement> elements = List.of();
        public final Map<String, String> vars = new HashMap<>();
        float from, to;
        long movedAt, bornAt, leftAt;
        /** 1 si subió, -1 si bajó. */
        int direction;
        JsonObject entry;

        Row(String id) { this.id = id; }
    }

    public final float rowWidth, rowHeight, rowStep;
    public final int maxRows;
    private final boolean horizontal, reversed;
    private final JsonArray template;
    private final JsonElement source;
    public final Travel travel;
    public final int travelMs, flashMs, stagger, upColor, downColor;
    private final Easing travelEasing;
    private final Anim up, down, enter, exit;
    private final Map<String, Row> rows = new LinkedHashMap<>();
    private String lastSource;
    /** Lo que falta desde la lista entera hasta cada borde de la pantalla, para las filas que entran o salen por ahí. */
    public final Pose edges = new Pose();
    public final boolean edge;

    public Ranking(JsonObject o) {
        rowWidth = Json.number(o, "row_width", 120f);
        rowHeight = Json.number(o, "row_height", 16f);
        rowStep = Json.number(o, "row_step", 18f);
        maxRows = Math.max(1, Json.integer(o, "max_rows", 10));
        String direction = Json.string(o, "direction", "down");
        horizontal = direction.equals("left") || direction.equals("right");
        reversed = direction.equals("up") || direction.equals("left");
        template = Json.array(o, "row") == null ? new JsonArray() : Json.array(o, "row");
        source = o.get("entries");
        JsonObject change = Json.object(o, "change");
        travel = Travel.of(change == null ? Json.string(o, "change", "slide") : Json.string(change, "type", "slide"));
        travelMs = Math.max(1, Json.integer(change, "duration", 500));
        travelEasing = Easing.of(Json.string(change, "easing", null), Easing.SMOOTH);
        flashMs = Math.max(1, Json.integer(o, "flash_ms", 700));
        upColor = Colors.parse(Json.string(o, "up_color", null), 0);
        downColor = Colors.parse(Json.string(o, "down_color", null), 0);
        up = Anim.parse(o.get("up"), flashMs);
        down = Anim.parse(o.get("down"), flashMs);
        enter = Anim.parse(o.get("row_enter"), Anim.DEFAULT_ENTER_MS);
        exit = Anim.parse(o.get("row_exit"), Anim.DEFAULT_ENTER_MS);
        stagger = Json.integer(o, "row_stagger", 0);
        edge = enter != null && enter.edge || exit != null && exit.edge;
    }

    public void inherit(Ranking old) {
        rows.putAll(old.rows);
        // La plantilla pudo cambiar: se vuelven a armar las filas, cada objeto con lo que ya llevaba animado
        if (!template.equals(old.template)) for (Row r : rows.values()) r.elements = build(r.elements);
    }

    private List<GuiElement> build(List<GuiElement> before) {
        List<GuiElement> list = GuiElementFactory.elements(template);
        for (GuiElement e : list) for (GuiElement b : before) if (b.id.equals(e.id)) e.inheritStateFrom(b);
        return list;
    }

    public void refresh(TextRenderer tr, Map<String, String> own, long now) {
        String s = source == null ? "" : source.isJsonPrimitive() ? GuiVars.fill(source.getAsString(), own) : source.toString();
        if (!s.equals(lastSource)) {
            boolean first = lastSource == null && rows.isEmpty();
            lastSource = s;
            read(s, first, now);
        }
        rows.values().removeIf(r -> r.leftAt > 0 && now - r.leftAt >= (exit == null ? 0 : exit.total()));
        for (Row r : rows.values()) {
            Map<String, String> vars = own == null || own.isEmpty() ? r.vars : new HashMap<>(own);
            if (vars != r.vars) vars.putAll(r.vars);
            for (GuiElement e : r.elements) e.refresh(tr, vars, now);
        }
    }

    private void read(String s, boolean first, long now) {
        List<JsonObject> entries = new ArrayList<>();
        try {
            JsonElement json = s.isBlank() ? new JsonArray() : JsonParser.parseString(s);
            if (json.isJsonArray()) for (JsonElement e : json.getAsJsonArray()) if (e.isJsonObject() && entries.size() < maxRows) entries.add(e.getAsJsonObject());
        } catch (RuntimeException e) {
            // Todavía no llegó la variable, o viene mal escrita: se queda sin filas
        }
        Map<String, Row> seen = new HashMap<>();
        for (int i = 0; i < entries.size(); i++) {
            JsonObject e = entries.get(i);
            String id = Json.string(e, "id", Json.string(e, "nombre", String.valueOf(i)));
            Row r = rows.get(id);
            float place = Json.number(e, "slot", i);
            if (r == null || r.leftAt > 0) {
                r = new Row(id);
                r.elements = build(List.of());
                r.bornAt = now + (long) i * stagger * (first ? 1 : 0);
                r.from = r.to = place;
                rows.remove(id);
                rows.put(id, r);
            } else if (r.to != place) {
                float at = place(r, now);
                r.direction = place < r.to ? 1 : -1;
                r.from = at;
                r.to = place;
                r.movedAt = now;
            }
            if (!e.equals(r.entry)) {
                r.entry = e;
                r.vars.clear();
                for (Map.Entry<String, JsonElement> x : e.entrySet()) if (x.getValue().isJsonPrimitive()) r.vars.put(x.getKey(), x.getValue().getAsString());
                r.vars.putIfAbsent("nombre", id);
            }
            r.vars.put("puesto", Json.string(e, "puesto", String.valueOf(i + 1)));
            seen.put(id, r);
        }
        for (Row r : rows.values()) if (!seen.containsKey(r.id) && r.leftAt == 0) r.leftAt = now;
    }

    private float place(Row r, long now) {
        if (r.movedAt == 0) return r.to;
        float t = Math.clamp((now - r.movedAt) / (float) travelMs, 0f, 1f);
        if (t >= 1f || travel == Travel.NONE) return r.to;
        if (travel == Travel.FADE || travel == Travel.FLIP) return t < 0.5f ? r.from : r.to;
        if (travel == Travel.STEP) {
            float steps = Math.abs(r.to - r.from), at = t * steps, whole = (float) Math.floor(at);
            float k = whole + travelEasing.at(Math.min(1f, (at - whole) * 1.6f));
            return r.from + Math.signum(r.to - r.from) * k;
        }
        return r.from + (r.to - r.from) * travelEasing.at(t);
    }

    /** Las filas en el orden en que se dibujan: las que suben van encima de las que bajan. */
    public List<Row> ordered(long now) {
        List<Row> list = new ArrayList<>(rows.values());
        list.sort((a, b) -> Integer.compare(layer(a, now), layer(b, now)));
        return list;
    }

    private int layer(Row r, long now) {
        if (r.leftAt > 0) return 0;
        return r.movedAt > 0 && now - r.movedAt < travelMs ? r.direction > 0 ? 3 : 1 : 2;
    }

    /** Lo que se corre la fila y cómo va su animación. */
    public void pose(Row r, Pose p, long now) {
        float place = place(r, now), along = place * rowStep * (reversed ? -1 : 1);
        float moving = r.movedAt == 0 ? 1f : Math.clamp((now - r.movedAt) / (float) travelMs, 0f, 1f);
        if (edge) {
            float rest = horizontal ? spanX() - rowWidth : spanY() - rowHeight, off = reversed ? rest + along : along;
            p.left = edges.left - (horizontal ? rest - off : 0f);
            p.right = edges.right - (horizontal ? off : 0f);
            p.up = edges.up - (horizontal ? 0f : rest - off);
            p.down = edges.down - (horizontal ? 0f : off);
        }
        if (r.leftAt > 0) {
            if (exit != null) exit.exit(p, now - r.leftAt);
        } else if (enter != null) enter.enter(p, now - r.bornAt);
        if (moving < 1f) {
            float hump = (float) Math.sin(moving * Math.PI);
            switch (travel) {
                case ARC -> { if (horizontal) p.dy -= hump * rowHeight * 0.9f * r.direction; else p.dx -= hump * rowWidth * 0.14f * r.direction; }
                case JUMP -> p.scale(1f + hump * 0.12f * r.direction);
                case FADE -> p.alpha *= Math.abs(1f - moving * 2f);
                case FLIP -> { if (horizontal) p.sx *= Math.abs(1f - moving * 2f); else p.sy *= Math.abs(1f - moving * 2f); }
                default -> { }
            }
        }
        if (r.movedAt > 0 && now - r.movedAt < flashMs) {
            Anim a = r.direction > 0 ? up : down;
            if (a != null) a.hover(p, (float) Math.sin((now - r.movedAt) / (double) flashMs * Math.PI), now);
        }
        if (horizontal) p.dx += along;
        else p.dy += along;
    }

    /** Color que se le pone encima al subir o bajar; 0 si no toca. */
    public int flash(Row r, long now) {
        if (r.movedAt == 0 || now - r.movedAt >= flashMs) return 0;
        int color = r.direction > 0 ? upColor : downColor;
        return Colors.fade(color, 1f - (now - r.movedAt) / (float) flashMs);
    }

    public int size() { return rows.size(); }

    public float spanX() { return rowWidth + (horizontal ? (maxRows - 1) * rowStep : 0); }

    public float spanY() { return rowHeight + (horizontal ? 0 : (maxRows - 1) * rowStep); }

    public boolean backwards() { return reversed; }
}
