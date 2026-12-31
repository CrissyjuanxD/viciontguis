package com.crissyjuanxd.viciontguis.client.editor;

import com.crissyjuanxd.viciontguis.client.gui.GuiView;
import com.crissyjuanxd.viciontguis.client.gui.engine.GuiVars;
import com.crissyjuanxd.viciontguis.client.gui.engine.Json;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Una gui, o unos objetos sueltos, dibujados en pequeño dentro de un recuadro. */
final class Preview {
    /** Una ventana normal: 1080p con la escala de GUI que pone el juego por su cuenta en la mitad de las PC. */
    static final int[] WINDOW = {1920, 1080, 3};

    final GuiView view;
    private final boolean loose;

    /** Lo que enseñan las barras de jefe cuando no hay ninguno. */
    static final Map<String, String> BOSS = Map.of("bossbar_hay", "si", "bossbar_nombre", "Jefe de ejemplo", "bossbar_vida", "0.7", "bossbar_color", "#9A4DF0");
    private static final Pattern VARIABLE = Pattern.compile("\\{([A-Za-z0-9_.\\-]+)(?::[^}]*)?}");

    private Preview(JsonObject gui, boolean loose) {
        examples(gui);
        view = new GuiView("viciontguis_muestra", gui);
        view.editing = view.cut = true;
        this.loose = loose;
    }

    static Preview gui(JsonObject gui) { return new Preview(gui, false); }

    static Preview elements(List<JsonObject> elements) {
        JsonObject o = new JsonObject();
        JsonArray a = new JsonArray();
        elements.forEach(a::add);
        o.add("elements", a);
        o.addProperty("target", "hud");
        return new Preview(o, true);
    }

    void draw(Ui ui, int x, int y, int w, int h) { draw(ui, x, y, w, h, false); }

    /** close: se acerca a lo que hay, porque un HUD pequeño en una pantalla entera no se distingue. */
    void draw(Ui ui, int x, int y, int w, int h, boolean close) {
        GuiView.simulated = WINDOW;
        ui.clip(x, y, w, h);
        var m = ui.c.getMatrices();
        m.pushMatrix();
        try {
            float sw = WINDOW[0] / (float) WINDOW[2], sh = WINDOW[1] / (float) WINDOW[2];
            if (loose) {
                view.refresh(ui.tr, ui.now, false);
                view.frame(sw, sh, null);
                view.layout(ui.now);
                float[] b = view.bounds();
                if (b == null) return;
                float k = Math.min(1.6f, Math.min(w / Math.max(1f, b[2] - b[0]), h / Math.max(1f, b[3] - b[1])) * 0.9f);
                m.translate(x + w / 2f, y + h / 2f);
                m.scale(k, k);
                m.translate(-view.originX - (b[0] + b[2]) / 2f * view.factor, -view.originY - (b[1] + b[3]) / 2f * view.factor);
            } else {
                float k = Math.min(w / sw, h / sh);
                m.translate(x + (w - sw * k) / 2f, y + (h - sh * k) / 2f);
                m.scale(k, k);
                view.frame(sw, sh, Backdrop.container(view.json, sw, sh));
                if (close) near(ui, m, sw, sh);
            }
            view.render(ui.c, ui.tr, -1, -1, false);
        } finally {
            m.popMatrix();
            ui.unclip();
            GuiView.simulated = null;
        }
    }

    private void near(Ui ui, org.joml.Matrix3x2f m, float sw, float sh) {
        view.refresh(ui.tr, ui.now, false);
        view.layout(ui.now);
        float[] b = view.bounds();
        if (b == null) return;
        float bw = (b[2] - b[0]) * view.factor * 1.25f, bh = (b[3] - b[1]) * view.factor * 1.25f;
        float zoom = Math.min(5f, Math.min(sw / Math.max(1f, bw), sh / Math.max(1f, bh)));
        if (zoom <= 1.1f) return;
        // Sin salirse de la pantalla: así se nota en qué borde está
        float seenW = sw / zoom, seenH = sh / zoom;
        float left = Math.clamp(view.originX + (b[0] + b[2]) / 2f * view.factor - seenW / 2f, 0, sw - seenW), top = Math.clamp(view.originY + (b[1] + b[3]) / 2f * view.factor - seenH / 2f, 0, sh - seenH);
        m.scale(zoom, zoom);
        m.translate(-left, -top);
    }

    /** A una muestra vacía se le ponen datos de ejemplo: solo en este dibujo, no en la gui. */
    private static void examples(JsonObject gui) {
        JsonObject vars = Json.object(gui, "vars") == null ? new JsonObject() : Json.object(gui, "vars");
        for (JsonObject e : EditorData.objects(Json.array(gui, "elements"))) {
            String name = Json.string(e, "type", "").equals("ranking") ? source(e) : null, now = name == null ? null : GuiVars.get(name, null);
            if (name != null && !vars.has(name) && (now == null || now.isBlank() || now.trim().equals("[]"))) vars.addProperty(name, rows(e).toString());
            String drag = Json.string(e, "drag_var", null);
            if (drag != null && !vars.has(drag)) vars.addProperty(drag, "50");
        }
        if ("no".equals(GuiVars.get("bossbar_hay", null))) BOSS.forEach(vars::addProperty);
        if ("0".equals(GuiVars.get("xp", null))) vars.addProperty("xp", "0.6");
        gui.add("vars", vars);
    }

    static String source(JsonObject ranking) {
        Matcher m = VARIABLE.matcher(Json.string(ranking, "entries", ""));
        return m.matches() ? m.group(1) : null;
    }

    /** Filas de mentira para una lista que aún no tiene datos, con lo que pida su diseño. */
    static JsonArray rows(JsonObject ranking) {
        String[] names = {"Crissy", "Alex", "Steve", "Luna", "Nico", "Sofi", "Dani", "Leo", "Mara", "Iker"};
        if ("bossbars".equals(source(ranking))) names = new String[]{"Rey Corrupto", "Reina Abeja", "Ultra Wither", "Guardián"};
        String[] colors = {"#9A4DF0", "#F0453A", "#3FB6F2", "#4FD65A"};
        Set<String> used = new HashSet<>();
        for (Matcher m = VARIABLE.matcher(String.valueOf(ranking.get("row"))); m.find(); ) used.add(m.group(1));
        JsonArray list = new JsonArray();
        int n = Math.min(names.length, Json.integer(ranking, "max_rows", 10));
        for (int i = 0; i < n; i++) {
            JsonObject o = new JsonObject();
            o.addProperty("id", names[i]);
            o.addProperty("nombre", names[i]);
            o.addProperty("valor", String.valueOf(120 - i * 11));
            for (String k : used) {
                if (o.has(k) || k.equals("puesto") || GuiVars.LOCALS.containsKey(k) && !k.equals("vida")) continue;
                o.addProperty(k, k.contains("color") ? colors[i % colors.length] : k.contains("vida") || k.contains("progreso") ? String.valueOf(Math.max(0.15, 1 - i * 0.22)) : k.equals("yo") ? i == 1 ? "si" : "no" : String.valueOf(120 - i * 11));
            }
            list.add(o);
        }
        return list;
    }

    static List<JsonObject> copies(JsonElement list) {
        return EditorData.objects(list.deepCopy().getAsJsonArray());
    }
}
