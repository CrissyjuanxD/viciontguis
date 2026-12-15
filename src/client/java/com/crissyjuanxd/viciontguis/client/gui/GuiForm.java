package com.crissyjuanxd.viciontguis.client.gui;

import com.google.gson.JsonObject;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.KeyInput;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/** Local editing for screen inputs. Only an explicit submit sends a value. */
final class GuiForm {
    private final Map<String, Field> fields = new LinkedHashMap<>();
    private final Map<String, Binding> buttons = new LinkedHashMap<>();
    private final Map<String, Integer> hoverColors = new LinkedHashMap<>();
    private final java.util.Set<String> disabled = new java.util.HashSet<>();
    private String focus;

    boolean disabled(String id) { return disabled.contains(id); }

    void decorate(GuiElement e, DrawContext ctx, int sw, int sh, boolean hovered) {
        int color = disabled(e.id) ? 0x88101010 : hovered ? hoverColors.getOrDefault(e.id, 0) : 0;
        if (color == 0) return;
        int x = e.getRenderX(sw, 0), y = e.getRenderY(sh, 0);
        ctx.fill(x, y, x + e.width, y + e.height, color);
    }
    private record Binding(String field, String edit) {}

    private static final class Field {
        final String hint, action;
        final boolean digits, secret, metal;
        final long errorUntil;
        final int limit;
        String value = "";
        int cursor;
        boolean visible;

        Field(JsonObject o) {
            metal = "metal".equals(string(o, "input_style"));
            errorUntil = flag(o, "invalid") ? Util.getMeasuringTimeMs() + 1500L : Long.MIN_VALUE;
            hint = string(o, "placeholder");
            action = string(o, "action");
            digits = flag(o, "numeric");
            secret = flag(o, "password");
            limit = Math.clamp(o.has("max_length") ? o.get("max_length").getAsInt() : 64, 1, 256);
        }

        void insert(String text) {
            if (value.length() >= limit) return;
            StringBuilder accepted = new StringBuilder();
            for (int i = 0; i < text.length();) {
                int c = text.codePointAt(i);
                i += Character.charCount(c);
                if (digits && (c < '0' || c > '9')) continue;
                if (Character.isISOControl(c) || c == '§') continue;
                if (value.length() + accepted.length() + Character.charCount(c) > limit) break;
                accepted.appendCodePoint(c);
            }
            value = value.substring(0, cursor) + accepted + value.substring(cursor);
            cursor += accepted.length();
        }

        void erase(boolean back) {
            if (back && cursor == 0 || !back && cursor == value.length()) return;
            int other = value.offsetByCodePoints(cursor, back ? -1 : 1);
            value = value.substring(0, Math.min(cursor, other)) + value.substring(Math.max(cursor, other));
            cursor = Math.min(cursor, other);
        }
    }

    private static String string(JsonObject o, String key) {
        return o.has(key) ? o.get(key).getAsString() : "";
    }

    private static boolean flag(JsonObject o, String key) {
        return o.has(key) && o.get(key).getAsBoolean();
    }

    void load(JsonObject gui) {
        var old = new LinkedHashMap<>(fields);
        fields.clear();
        buttons.clear();
        hoverColors.clear();
        disabled.clear();
        if (!gui.has("elements")) return;
        for (var json : gui.getAsJsonArray("elements")) {
            var o = json.getAsJsonObject();
            String id = string(o, "id");
            if (o.has("hover_color")) hoverColors.put(id, o.get("hover_color").getAsInt());
            if (flag(o, "disabled")) {
                disabled.add(id);
                if ("text_input".equals(string(o, "type"))) continue;
            }
            if ("text_input".equals(string(o, "type"))) {
                Field f = new Field(o);
                Field prev = old.get(id);
                if (prev != null && prev.digits == f.digits && prev.secret == f.secret && prev.action.equals(f.action) && !flag(o, "reset")) {
                    f.insert(prev.value);
                    f.cursor = Math.min(prev.cursor, f.value.length());
                } else if (!f.secret) f.insert(string(o, "value"));
                fields.put(id, f);
                if (flag(o, "autofocus") && !old.containsKey(id)) focus = id;
            } else if (o.has("field") && o.has("edit")) {
                buttons.put(id, new Binding(string(o, "field"), string(o, "edit")));
            }
        }
        if (!fields.containsKey(focus)) focus = null;
    }

    boolean type(String text) {
        Field f = fields.get(focus);
        if (f == null) return false;
        f.insert(text);
        return true;
    }

    boolean click(String id, Consumer<String> send) {
        if (fields.containsKey(id)) { focus = id; return true; }
        var b = buttons.get(id);
        if (b == null) return false;
        Field f = fields.get(b.field);
        if (f == null) return true;
        focus = b.field;
        switch (b.edit) {
            case "submit" -> submit(f, send);
            case "backspace" -> f.erase(true);
            case "clear" -> { f.value = ""; f.cursor = 0; }
            case "reveal" -> f.visible = !f.visible;
            default -> f.insert(b.edit);
        }
        return true;
    }

    private void submit(Field f, Consumer<String> send) {
        if (send != null && !f.action.isEmpty()) send.accept(f.action + f.value);
    }

    boolean key(KeyInput input, Consumer<String> send) {
        if (fields.isEmpty()) return false;
        int key = input.key();
        if (key == GLFW.GLFW_KEY_TAB) {
            var ids = new ArrayList<>(fields.keySet());
            int step = (input.modifiers() & GLFW.GLFW_MOD_SHIFT) != 0 ? -1 : 1;
            int index = focus == null && step < 0 ? 0 : ids.indexOf(focus);
            focus = ids.get(Math.floorMod(index + step, ids.size()));
            return true;
        }
        Field f = fields.get(focus);
        if (f == null || key == GLFW.GLFW_KEY_ESCAPE) return false;
        switch (key) {
            case GLFW.GLFW_KEY_BACKSPACE -> f.erase(true);
            case GLFW.GLFW_KEY_DELETE -> f.erase(false);
            case GLFW.GLFW_KEY_HOME -> f.cursor = 0;
            case GLFW.GLFW_KEY_END -> f.cursor = f.value.length();
            case GLFW.GLFW_KEY_LEFT -> { if (f.cursor > 0) f.cursor = f.value.offsetByCodePoints(f.cursor, -1); }
            case GLFW.GLFW_KEY_RIGHT -> { if (f.cursor < f.value.length()) f.cursor = f.value.offsetByCodePoints(f.cursor, 1); }
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> submit(f, send);
        }
        return true;
    }

    void render(GuiElement e, DrawContext ctx, TextRenderer font, int sw, int sh) {
        Field f = fields.get(e.id);
        if (f == null) return;
        int x = e.getRenderX(sw, 0), y = e.getRenderY(sh, 0);
        boolean active = e.id.equals(focus);
        boolean metal = f.metal && e.width >= 24 && e.height >= 18;
        int accent = !metal ? 0xFF62EAD1 : Util.getMeasuringTimeMs() < f.errorUntil
                ? 0xFFFF4B61 : active ? 0xFF97ED53 : 0xFF9750D0;
        if (metal) {
            metalFrame(ctx, x, y, e.width, e.height, accent);
        } else {
            ctx.fill(x, y, x + e.width, y + e.height, 0xEE101927);
            ctx.fill(x, y + e.height - 2, x + e.width, y + e.height, active ? accent : 0xFF587188);
        }
        String value = f.value;
        int cursor = f.cursor;
        if (f.secret && !f.visible) {
            cursor = value.codePointCount(0, cursor);
            value = "●".repeat(value.codePointCount(0, value.length()));
        }
        int padding = metal ? 10 : 6;
        int width = Math.max(1, e.width - 2 * padding);
        String left = font.trimToWidth(value.substring(0, cursor), width, true);
        String text = font.trimToWidth(left + value.substring(cursor), width);
        int top = y + (e.height - 8) / 2;
        if (value.isEmpty()) ctx.drawTextWithShadow(font, font.trimToWidth(f.hint, width), x + padding, top, metal ? 0xFFC6B8D7 : 0xFF94AFBC);
        int start = metal ? x + (e.width - font.getWidth(text)) / 2 : x + padding;
        if (!value.isEmpty()) ctx.drawTextWithShadow(font, text, start, top, metal ? 0xFFF1E4FF : 0xFFFFFFFF);
        if (active && Util.getMeasuringTimeMs() % 1000 < 550) {
            int caret = (value.isEmpty() ? x + padding : start) - 1 + font.getWidth(left);
            ctx.fill(caret, top - 1, caret + 1, top + 9, accent);
        }
    }

    private static void metalFrame(DrawContext ctx, int x, int y, int w, int h, int accent) {
        int r = x + w, b = y + h;
        ctx.fill(x + 2, y, r - 2, b, 0xFF494550);
        ctx.fill(x, y + 2, r, b - 2, 0xFF494550);
        ctx.fill(x + 3, y, r - 3, y + 1, 0xFF88828E);
        ctx.fill(x + 3, b - 1, r - 3, b, 0xFF29262F);
        ctx.fill(x + 2, y + 2, r - 2, b - 2, accent);
        ctx.fill(x + 3, y + 3, r - 3, b - 3, 0xFF121116);
        for (int side = 0; side < 2; side++) {
            int edge = side == 0 ? x : r - 4;
            int tip = side == 0 ? x : r - 8;
            ctx.fill(edge, y + 4, edge + 4, b - 4, 0xFF32213F);
            ctx.fill(tip, y + 2, tip + 8, y + 4, 0xFFAE58EE);
            ctx.fill(tip, b - 4, tip + 8, b - 2, 0xFFAE58EE);
            ctx.fill(edge, y + h / 2 - 2, edge + 4, y + h / 2 + 2, accent);
        }
    }
}
