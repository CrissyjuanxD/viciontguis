package com.crissyjuanxd.viciontguis.client.editor;

import com.crissyjuanxd.viciontguis.client.gui.engine.Anim;
import com.crissyjuanxd.viciontguis.client.gui.engine.Colors;
import com.crissyjuanxd.viciontguis.client.gui.engine.Easing;
import com.crissyjuanxd.viciontguis.client.gui.engine.Json;
import com.crissyjuanxd.viciontguis.client.gui.engine.Pose;
import com.crissyjuanxd.viciontguis.client.gui.engine.Ranking;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Las animaciones ya hechas, moviéndose, para verlas antes de elegir. Se pueden juntar varias. */
final class AnimPopup extends Popup {
    enum Kind {
        ENTER("Al aparecer", Anim.DEFAULT_ENTER_MS), EXIT("Al irse", Anim.DEFAULT_ENTER_MS), IDLE("En reposo", 1000),
        HOVER("Con el cursor encima", 130), PRESS("Al hacer clic", 140), MOVE("Al cambiar de sitio", 400),
        TRAVEL("Al subir o bajar de puesto", 500), UP("Efecto al subir", 700), DOWN("Efecto al bajar", 700);

        final String label;
        final int duration;
        Kind(String label, int duration) { this.label = label; this.duration = duration; }

        boolean one() { return this == TRAVEL || this == MOVE; }

        boolean enters() { return this == ENTER || this == EXIT; }

        boolean hovers() { return this == HOVER || this == PRESS || this == UP || this == DOWN; }
    }

    private static final int CELL_W = 74, CELL_H = 50;

    private final Kind kind;
    private final Consumer<JsonElement> change;
    private final List<String> types;
    private int duration, delay;
    private float distance, speed, strength;
    private Easing easing;
    private Anim live;

    AnimPopup(Kind kind, JsonElement now, Consumer<JsonElement> change) {
        super(kind.label, 480, 300);
        this.kind = kind;
        this.change = change;
        JsonObject o = now != null && now.isJsonObject() ? now.getAsJsonObject() : null;
        types = Anim.types(o == null ? now : o.get("type"));
        duration = Json.integer(o, "duration", kind.duration);
        delay = Json.integer(o, "delay", 0);
        distance = Json.number(o, "distance", 40f);
        speed = Json.number(o, "speed", 1f);
        strength = Json.number(o, "strength", 1f);
        easing = Easing.of(Json.string(o, "easing", null), null);
    }

    static String label(Kind kind, String type) {
        if (type.equals("none")) return "Ninguna";
        for (ListPopup.Option o : all(kind)) if (o.key().equals(type)) return o.label();
        return type;
    }

    private static List<ListPopup.Option> all(Kind kind) {
        List<ListPopup.Option> list = new ArrayList<>();
        switch (kind) {
            case ENTER, EXIT -> { for (Anim.Enter a : Anim.Enter.values()) list.add(new ListPopup.Option(a.key, a.label)); }
            case IDLE -> { for (Anim.Idle a : Anim.Idle.values()) list.add(new ListPopup.Option(a.key, a.label)); }
            case TRAVEL -> { for (Ranking.Travel a : Ranking.Travel.values()) list.add(new ListPopup.Option(a.key, a.label)); }
            case MOVE -> { list.add(new ListPopup.Option("none", "De golpe")); list.add(new ListPopup.Option("slide", "Deslizarse")); }
            default -> { for (Anim.Hover a : Anim.Hover.values()) list.add(new ListPopup.Option(a.key, a.label)); }
        }
        return list;
    }

    private JsonElement json() {
        // "none" se guarda tal cual: así también se quita la que viene puesta de fábrica
        if (types.isEmpty()) return new com.google.gson.JsonPrimitive("none");
        JsonObject o = new JsonObject();
        if (types.size() == 1) o.addProperty("type", types.getFirst());
        else {
            JsonArray a = new JsonArray();
            types.forEach(a::add);
            o.add("type", a);
        }
        if (kind != Kind.IDLE) o.addProperty("duration", duration);
        if (delay > 0) o.addProperty("delay", delay);
        if (easing != null) o.addProperty("easing", easing.key);
        if (distance != 40f) o.add("distance", Doc.number(distance));
        if (speed != 1f) o.add("speed", Doc.number(speed));
        if (strength != 1f) o.add("strength", Doc.number(strength));
        return o;
    }

    private void changed() {
        live = null;
        change.accept(json());
    }

    @Override
    void draw(Ui ui) {
        int top = y + 20, left = x + 6, side = 142, gw = w - side - 18;
        List<ListPopup.Option> options = all(kind);
        int columns = Math.max(1, (gw - 4) / CELL_W);
        int at = ui.beginScroll("anim/rejilla", left, top, gw, h - 26);
        for (int i = 0; i < options.size(); i++) {
            int cx = left + i % columns * CELL_W, cy = at + i / columns * CELL_H;
            if (ui.visible(cy, CELL_H)) tile(ui, options.get(i), cx, cy);
        }
        ui.endScroll("anim/rejilla", at, at + (options.size() + columns - 1) / columns * CELL_H);

        int sx = x + w - side - 6, row = top;
        if (kind != Kind.IDLE) row = slider(ui, "Duración", duration, 50, 3000, sx, row, side, duration + " ms", v -> duration = Math.round(v / 10) * 10, "Cuánto tarda");
        if (kind.enters() || kind == Kind.MOVE) row = slider(ui, "Espera", delay, 0, 3000, sx, row, side, delay + " ms", v -> delay = Math.round(v / 10) * 10, "Lo que tarda en empezar. Sirve para que los objetos salgan uno detrás de otro");
        if (kind == Kind.IDLE) row = slider(ui, "Velocidad", speed, 0.1f, 4f, sx, row, side, "x" + Doc.number(speed).getAsString(), v -> speed = Math.round(v * 20) / 20f, null);
        if (kind != Kind.MOVE && kind != Kind.TRAVEL) row = slider(ui, "Fuerza", strength, 0.1f, 4f, sx, row, side, "x" + Doc.number(strength).getAsString(), v -> strength = Math.round(v * 20) / 20f, "Cuánto se nota");
        if (kind.enters()) row = slider(ui, "Distancia", distance, 5, 400, sx, row, side, Math.round(distance) + "", v -> distance = Math.round(v), "Desde cuán lejos llega, en las que se deslizan");
        if (kind.enters() || kind == Kind.MOVE || kind == Kind.TRAVEL) {
            ui.text("Curva", sx, row + 2, Ui.SOFT);
            row += 12;
            Easing[] es = Easing.values();
            for (int i = 0; i < es.length; i++) curve(ui, es[i], sx + i % 4 * 36, row + i / 4 * 28);
            row += 58;
        }
        ui.wrapped(kind.one() ? "" : "Se pueden marcar varias a la vez.", sx, row + 4, side, Ui.FAINT);
        if (ui.button("Listo", sx, y + h - 21, side, 15)) close();
    }

    private int slider(Ui ui, String label, float value, float min, float max, int sx, int row, int w, String shown, Consumer<Float> set, String about) {
        ui.text(label, sx, row + 2, Ui.SOFT);
        ui.text(shown, sx + w - ui.width(shown), row + 2, Ui.TEXT);
        if (ui.hover(sx, row, w, 24)) ui.hint(about);
        float next = ui.slider("anim/" + label, value, min, max, sx, row + 12, w);
        if (next != value) {
            set.accept(next);
            changed();
        }
        return row + 26;
    }

    private void curve(Ui ui, Easing e, int cx, int cy) {
        boolean on = e == easing, over = ui.hover(cx, cy, 34, 26);
        ui.box(cx, cy, 34, 26, on ? Ui.ON : over ? Ui.LIGHT : Ui.BOX, on ? Ui.ACCENT : Ui.EDGE);
        for (int i = 0; i < 30; i++) {
            int py = cy + 21 - Math.round(Math.clamp(e.at(i / 29f), -0.1f, 1.2f) * 15);
            ui.fill(cx + 2 + i, py, 1, 2, on ? 0xFFFFFFFF : Ui.SOFT);
        }
        if (over) ui.hint(e.label);
        if (ui.press(cx, cy, 34, 26)) {
            Ui.click();
            easing = on ? null : e;
            changed();
        }
    }

    private void tile(Ui ui, ListPopup.Option o, int cx, int cy) {
        boolean none = o.key().equals("none"), on = none ? types.isEmpty() : types.contains(o.key()), over = ui.hover(cx, cy, CELL_W - 3, CELL_H - 3);
        ui.box(cx, cy, CELL_W - 3, CELL_H - 3, on ? 0xFF33195A : over ? Ui.LIGHT : 0xFF1A1224, on ? Ui.ACCENT : over ? 0xFF7A52AE : 0xFF33224B);
        ui.clip(cx + 1, cy + 1, CELL_W - 5, CELL_H - 15);
        sample(ui, o.key(), cx + (CELL_W - 3) / 2f, cy + (CELL_H - 13) / 2f, over || on);
        ui.unclip();
        ui.center(o.label(), cx, cy + CELL_H - 13, CELL_W - 3, on || over ? Ui.TEXT : Ui.SOFT);
        if (over) ui.hint(o.label());
        if (!ui.press(cx, cy, CELL_W - 3, CELL_H - 3)) return;
        Ui.click();
        if (none) types.clear();
        else if (kind.one()) {
            types.clear();
            types.add(o.key());
        } else if (!types.remove(o.key())) types.add(o.key());
        changed();
    }

    private void sample(Ui ui, String type, float cx, float cy, boolean bright) {
        Anim a = Anim.parse(sampleJson(type), kind.duration);
        Pose p = new Pose();
        var m = ui.c.getMatrices();
        if (kind == Kind.TRAVEL) {
            travel(ui, type, cx, cy);
            return;
        }
        if (kind == Kind.MOVE) {
            float t = (ui.now % 2400) / 2400f, k = (easing == null ? Easing.SMOOTH : easing).at(Math.clamp((t % 0.5f) * 2400f / Math.max(50, duration), 0f, 1f));
            p.dx = type.equals("none") ? t < 0.5f ? -18 : 18 : (t < 0.5f ? -18 + 36 * k : 18 - 36 * k);
        } else if (a != null) switch (kind) {
            case ENTER -> a.enter(p, ui.now % (a.total() + 700));
            case EXIT -> a.exit(p, ui.now % (a.total() + 700) - 500);
            case IDLE -> a.idle(p, ui.now, 0);
            default -> a.hover(p, (float) Math.clamp(Math.sin(ui.now / 350d) * 1.6, 0, 1), ui.now);
        }
        m.pushMatrix();
        m.translate(cx, cy);
        p.apply(m, 0, 0);
        int back = Colors.fade(Colors.mix(bright ? 0xFF8A3DDB : 0xFF5A3390, 0xFFFFFFFF, p.light), p.alpha);
        ui.fill(-15, -9, 30, 18, back);
        Icon.SPARK.draw(ui.c, -4, -4, Colors.fade(0xFFFFFFFF, p.alpha));
        m.popMatrix();
    }

    private JsonObject sampleJson(String type) {
        JsonObject o = new JsonObject();
        o.addProperty("type", type);
        o.addProperty("duration", kind.enters() ? Math.max(duration, 200) : duration);
        if (easing != null) o.addProperty("easing", easing.key);
        o.addProperty("distance", Math.min(distance, 60f));
        o.addProperty("speed", speed);
        o.addProperty("strength", strength);
        return o;
    }

    // Dos filas que se cambian de puesto
    private void travel(Ui ui, String type, float cx, float cy) {
        long cycle = Math.max(duration, 200) + 700L;
        float t = Math.clamp(ui.now % cycle / (float) Math.max(duration, 200), 0f, 1f), k = (easing == null ? Easing.SMOOTH : easing).at(t), hump = (float) Math.sin(t * Math.PI);
        boolean swapped = ui.now / cycle % 2 == 0;
        var m = ui.c.getMatrices();
        for (int i = 1; i >= 0; i--) {
            float from = i == 0 ? 8 : -8, to = -from, py = from + (to - from) * k, sy = 1f, dx = 0, a = 1f, s = 1f;
            int dir = i == 0 ? 1 : -1;
            switch (type) {
                case "none" -> py = to;
                case "arc" -> dx = -hump * 12 * dir;
                case "jump" -> s = 1f + hump * 0.18f * dir;
                case "fade" -> { py = t < 0.5f ? from : to; a = Math.abs(1f - t * 2f); }
                case "flip" -> { py = t < 0.5f ? from : to; sy = Math.abs(1f - t * 2f); }
                default -> { }
            }
            m.pushMatrix();
            m.translate(cx + dx, cy + py);
            m.scale(s, s * sy);
            ui.fill(-24, -6, 48, 12, Colors.fade((i == 0) == swapped ? 0xFF8A3DDB : 0xFF3E6FB5, a));
            m.popMatrix();
        }
    }
}
