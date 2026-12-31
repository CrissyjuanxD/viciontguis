package com.crissyjuanxd.viciontguis.client.editor;

import com.crissyjuanxd.viciontguis.client.gui.engine.Colors;
import com.crissyjuanxd.viciontguis.client.gui.engine.GuiTexts;
import com.crissyjuanxd.viciontguis.client.gui.engine.Json;
import com.crissyjuanxd.viciontguis.client.gui.engine.TextLook;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/** El tipo de letra: su borde, sus colores y cómo se mueve, todo a la vista. */
final class LookPopup extends Popup {
    private static final int CELL_W = 88, CELL_H = 28;

    private final JsonObject o;
    private final BiConsumer<String, com.google.gson.JsonElement> set;
    private final String sample;
    private final List<Fonts.Entry> fonts = Fonts.all();
    private final long openedAt = net.minecraft.util.Util.getMeasuringTimeMs();

    /** o: el objeto de texto (solo se lee). set: guarda un cambio. */
    LookPopup(JsonObject o, BiConsumer<String, com.google.gson.JsonElement> set) {
        super("Tipo de letra, fuente y efectos", 560, 330);
        this.o = o.deepCopy();
        this.set = set;
        String s = Json.string(o, "text", "").replace("\n", " ").replaceAll("§.|[&§]<[^>]*>|[&§][+\\-]|\\[(left|center|right|justify)]|-?\\d+%", "");
        sample = s.isBlank() || s.contains("{") ? "Viciont Hardcore" : s.length() > 26 ? s.substring(0, 26) : s;
    }

    static String name(String key) {
        for (TextLook.Border b : TextLook.Border.values()) if (b.key.equals(key)) return b.label;
        for (TextLook.Effect e : TextLook.Effect.values()) if (e.key.equals(key)) return e.label;
        return key;
    }

    private void put(String key, com.google.gson.JsonElement value) {
        Doc.put(o, key, value);
        set.accept(key, value);
    }

    private void example(Ui ui, JsonObject look, String text, float cx, float cy, float scale, long since) {
        TextLook l = new TextLook(look, Json.flag(look, "outline", false));
        TextLook.Line line = new TextLook.Line(Text.empty().setStyle(l.apply(Text.empty().getStyle().withBold(Json.flag(look, "bold", false)).withItalic(Json.flag(look, "italic", false)))).append(GuiTexts.parse(text)).asOrderedText(), ui.tr, l);
        var m = ui.c.getMatrices();
        m.pushMatrix();
        m.translate(cx, cy);
        m.scale(scale, scale);
        l.draw(ui.c, ui.tr, line, -line.width / 2f, -4, Colors.parse(Json.string(look, "color", null), -1), 1f, ui.now, since, 0);
        m.popMatrix();
    }

    @Override
    void draw(Ui ui) {
        int left = x + 6, top = y + 20, side = 150, gw = w - side - 20;
        ui.box(left, top, w - 12, 40, 0xFF0C0713, Ui.EDGE);
        ui.clip(left + 1, top + 1, w - 14, 38);
        // Los efectos que solo pasan una vez se repiten para poder verlos
        example(ui, o, sample, x + w / 2f, top + 20, Math.min(2.4f, (w - 40f) / Math.max(1, ui.width(sample))), ui.now - (ui.now - openedAt) % 3200);
        ui.unclip();
        top += 45;

        List<String> effects = Json.strings(o, "effects");
        int columns = Math.max(1, (gw - 4) / CELL_W), at = ui.beginScroll("letra/efectos", left, top, gw, y + h - 6 - top), row = at;
        ui.text("Borde", left + 1, row + 1, Ui.SOFT);
        row += 12;
        String border = Json.string(o, "style", Json.flag(o, "outline", false) ? "xp" : "normal");
        TextLook.Border[] bs = TextLook.Border.values();
        for (int i = 0; i < bs.length; i++) {
            TextLook.Border b = bs[i];
            JsonObject j = new JsonObject();
            j.addProperty("style", b.key);
            j.addProperty("color", "#FFD54A");
            if (tile(ui, j, b.label, left + i % columns * CELL_W, row + i / columns * CELL_H, b.key.equals(border))) {
                put("style", new com.google.gson.JsonPrimitive(b.key));
                put("outline", null);
            }
        }
        row += (bs.length + columns - 1) / columns * CELL_H + 3;
        ui.text("Fuente", left + 1, row + 1, Ui.SOFT);
        row += 12;
        String font = Json.string(o, "font", "minecraft:default");
        for (int i = 0; i < fonts.size(); i++) {
            Fonts.Entry f = fonts.get(i);
            if (font(ui, f, left + i % columns * CELL_W, row + i / columns * CELL_H, f.id().equals(font))) put("font", f.id().equals("minecraft:default") ? null : new com.google.gson.JsonPrimitive(f.id()));
        }
        row += (fonts.size() + columns - 1) / columns * CELL_H + 3;
        for (boolean color : new boolean[]{true, false}) {
            ui.text(color ? "Colores animados" : "Movimiento", left + 1, row + 1, Ui.SOFT);
            row += 12;
            List<TextLook.Effect> list = new ArrayList<>();
            for (TextLook.Effect e : TextLook.Effect.values()) if (e.color == color) list.add(e);
            for (int i = 0; i < list.size(); i++) {
                TextLook.Effect e = list.get(i);
                JsonObject j = new JsonObject();
                j.addProperty("effects", e.key);
                if (Json.has(o, "colors")) j.add("colors", o.get("colors"));
                j.addProperty("effect_repeat", 2600);
                if (tile(ui, j, e.label, left + i % columns * CELL_W, row + i / columns * CELL_H, effects.contains(e.key))) {
                    List<String> next = new ArrayList<>(effects);
                    if (!next.remove(e.key)) {
                        // Dos colores animados a la vez se taparían: el nuevo reemplaza al anterior
                        if (color && e != TextLook.Effect.SHINE && e != TextLook.Effect.NEON) next.removeIf(k -> replaces(k));
                        next.add(e.key);
                    }
                    JsonArray a = new JsonArray();
                    next.forEach(a::add);
                    put("effects", a.isEmpty() ? null : a);
                }
            }
            row += (list.size() + columns - 1) / columns * CELL_H + 3;
        }
        ui.endScroll("letra/efectos", at, row);
        side(ui, x + w - side - 6, top, side, effects);
    }

    private static boolean replaces(String key) {
        for (TextLook.Effect e : TextLook.Effect.values()) if (e.key.equals(key)) return e.color && e != TextLook.Effect.SHINE && e != TextLook.Effect.NEON;
        return false;
    }

    private boolean tile(Ui ui, JsonObject look, String label, int cx, int cy, boolean on) {
        if (!ui.visible(cy, CELL_H)) return false;
        boolean over = ui.hover(cx, cy, CELL_W - 3, CELL_H - 3);
        ui.box(cx, cy, CELL_W - 3, CELL_H - 3, on ? 0xFF33195A : over ? Ui.LIGHT : 0xFF1A1224, on ? Ui.ACCENT : over ? 0xFF7A52AE : 0xFF33224B);
        ui.clip(cx + 1, cy + 1, CELL_W - 5, CELL_H - 5);
        String s = ui.fit(label, CELL_W - 10);
        example(ui, look, s, cx + (CELL_W - 3) / 2f, cy + (CELL_H - 3) / 2f, 1f, 0);
        ui.unclip();
        if (over) ui.hint(label);
        if (!ui.press(cx, cy, CELL_W - 3, CELL_H - 3)) return false;
        Ui.click();
        return true;
    }

    private boolean font(Ui ui, Fonts.Entry f, int cx, int cy, boolean on) {
        if (!ui.visible(cy, CELL_H)) return false;
        boolean over = ui.hover(cx, cy, CELL_W - 3, CELL_H - 3);
        ui.box(cx, cy, CELL_W - 3, CELL_H - 3, on ? 0xFF33195A : over ? Ui.LIGHT : 0xFF1A1224, on ? Ui.ACCENT : over ? 0xFF7A52AE : 0xFF33224B);
        ui.clip(cx + 1, cy + 1, CELL_W - 5, CELL_H - 5);
        String name = ui.fit(f.name(), CELL_W - 10);
        ui.text(name, cx + (CELL_W - 3 - ui.width(name)) / 2, cy + 3, on || over ? Ui.TEXT : Ui.SOFT);
        if (f.letters()) {
            JsonObject j = new JsonObject();
            j.addProperty("font", f.id());
            example(ui, j, "Abc 123", cx + (CELL_W - 3) / 2f, cy + 18, 1f, 0);
        } else ui.text("solo símbolos", cx + 5, cy + 14, CELL_W - 12, Ui.FAINT);
        ui.unclip();
        if (over) ui.hint(f.name() + ": " + f.id() + ". Las fuentes que agregues al texture pack salen aquí solas");
        if (!ui.press(cx, cy, CELL_W - 3, CELL_H - 3)) return false;
        Ui.click();
        return true;
    }

    private void side(Ui ui, int sx, int row, int w, List<String> effects) {
        ui.text("Color del borde", sx, row + 3, Ui.SOFT);
        String edge = Json.string(o, "outline_color", null);
        if (swatch(ui, sx + w - 22, row, 22, edge, 0xFF000000)) {
            screen.open(new ColorPopup(sx - 40, row + 14, edge, 0xFF000000, true, c -> put("outline_color", c == null ? null : new com.google.gson.JsonPrimitive(c))));
        }
        row += 17;
        ui.text("Colores del degradado", sx, row + 2, Ui.SOFT);
        row += 13;
        List<String> colors = Json.strings(o, "colors");
        if (colors.isEmpty()) colors = new ArrayList<>(List.of("#B04DFF", "#FF8AD8"));
        List<String> now = colors;
        for (int i = 0; i < now.size(); i++) {
            int n = i, cx = sx + i % 6 * 24, cy = row + i / 6 * 15;
            if (swatch(ui, cx, cy, 22, now.get(i), -1)) screen.open(new ColorPopup(cx - 60, cy + 14, now.get(i), -1, now.size() > 1, c -> {
                List<String> next = new ArrayList<>(now);
                if (c == null) next.remove(n);
                else next.set(n, c);
                now.clear();
                now.addAll(next);
                colors(next);
            }));
        }
        if (now.size() < 12 && ui.icon(Icon.PLUS, sx + now.size() % 6 * 24, row + now.size() / 6 * 15, 13, false, "Agregar un color")) {
            List<String> next = new ArrayList<>(now);
            next.add("#FFFFFF");
            colors(next);
        }
        row += (now.size() / 6 + 1) * 15 + 5;
        row = slider(ui, "Velocidad", "effect_speed", 0.1f, 4f, sx, row, w, "Qué tan rápido va el efecto");
        row = slider(ui, "Fuerza", "effect_strength", 0.1f, 4f, sx, row, w, "Cuánto se mueven las letras");
        int repeat = Json.integer(o, "effect_repeat", 0);
        ui.text("Repetir cada", sx, row + 2, Ui.SOFT);
        String r = repeat == 0 ? "no" : repeat / 1000f + " s";
        ui.text(r, sx + w - ui.width(r), row + 2, Ui.TEXT);
        if (ui.hover(sx, row, w, 24)) ui.hint("Para los que pasan una sola vez: tecleando, una a una, cayendo, descifrar...");
        int next = Math.round(ui.slider("letra/repetir", repeat, 0, 15000, sx, row + 12, w) / 250f) * 250;
        if (next != repeat) put("effect_repeat", next == 0 ? null : Doc.number(next));
        row += 26;
        float spacing = Json.number(o, "spacing", 0f), wide = Math.round(ui.slider("letra/espacio", spacing, -2, 12, sx, row + 12, w) * 2) / 2f;
        ui.text("Espacio entre letras", sx, row + 2, Ui.SOFT);
        String shown = Doc.number(spacing).getAsString();
        ui.text(shown, sx + w - ui.width(shown), row + 2, Ui.TEXT);
        if (wide != spacing) put("spacing", wide == 0 ? null : Doc.number(wide));
        if (ui.button("Listo", sx, y + h - 21, w, 15)) close();
    }

    private void colors(List<String> next) {
        JsonArray a = new JsonArray();
        next.forEach(a::add);
        put("colors", a);
    }

    private int slider(Ui ui, String label, String key, float min, float max, int sx, int row, int w, String about) {
        float value = Json.number(o, key, 1f);
        ui.text(label, sx, row + 2, Ui.SOFT);
        String shown = "x" + Doc.number(value).getAsString();
        ui.text(shown, sx + w - ui.width(shown), row + 2, Ui.TEXT);
        if (ui.hover(sx, row, w, 24)) ui.hint(about);
        float next = Math.round(ui.slider("letra/" + key, value, min, max, sx, row + 12, w) * 20) / 20f;
        if (Math.abs(next - value) > 0.001f) put(key, next == 1f ? null : Doc.number(next));
        return row + 26;
    }

    static boolean swatch(Ui ui, int sx, int sy, int w, String color, int fallback) {
        boolean over = ui.hover(sx, sy, w, 12);
        ColorPopup.checker(ui, sx + 1, sy + 1, w - 2, 10);
        ui.box(sx, sy, w, 12, Colors.parse(color, fallback), over ? 0xFFFFFFFF : Ui.EDGE);
        if (color == null) ui.fill(sx + 3, sy + 5, w - 6, 1, Ui.SOFT);
        if (over) ui.c.setCursor(net.minecraft.client.gui.cursor.StandardCursors.POINTING_HAND);
        if (!ui.press(sx, sy, w, 12)) return false;
        Ui.click();
        return true;
    }
}
