package com.crissyjuanxd.viciontguis.client.gui;

import com.google.gson.JsonObject;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.util.Identifier;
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
    private final Runnable editSound;

    GuiForm(Runnable editSound) {
        this.editSound = editSound;
    }

    // Solo las ediciones del jugador, nunca la carga del campo ni teclas rechazadas.
    private void soundIfChanged(Field field, int previousLength) {
        if (field.value.length() != previousLength) editSound.run();
    }

    boolean disabled(String id) { return disabled.contains(id); }

    void decorate(GuiElement e, DrawContext ctx, int sw, int sh, boolean hovered) {
        int color = disabled(e.id) ? 0x88101010 : hovered ? hoverColors.getOrDefault(e.id, 0) : 0;
        if (color == 0) return;
        int x = e.getRenderX(sw, 0), y = e.getRenderY(sh, 0);
        ctx.fill(x, y, x + e.width, y + e.height, color);
    }
    private record Binding(String field, String edit) {}

    private static Identifier texture(JsonObject o, String key, Identifier fallback) {
        if (!o.has(key)) return fallback;
        Identifier id = Identifier.tryParse(string(o, key));
        return id != null && MinecraftClient.getInstance().getResourceManager().getResource(id).isPresent()
                ? id : fallback;
    }

    private static final class Field {
        final Identifier normal, focused, invalid;
        final String hint, action;
        final boolean digits, secret, metal;
        final long errorUntil;
        final int limit;
        String value = "";
        int cursor;
        boolean visible;

        Field(JsonObject o) {
            metal = "metal".equals(string(o, "input_style"));
            String base = "viciontguis:textures/gui/" + (metal ? "cofre_campo" : "campo_texto");
            Identifier standard = Identifier.of(base + ".png");
            normal = texture(o, "input_texture", standard);
            boolean custom = !normal.equals(standard);
            focused = texture(o, "input_focus_texture", custom ? normal : Identifier.of(base + "_activo.png"));
            invalid = texture(o, "input_error_texture", custom ? normal : Identifier.of(base + "_error.png"));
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
        int previousLength = f.value.length();
        f.insert(text);
        soundIfChanged(f, previousLength);
        return true;
    }

    boolean click(String id, Consumer<String> send) {
        if (fields.containsKey(id)) { focus = id; return true; }
        var b = buttons.get(id);
        if (b == null) return false;
        Field f = fields.get(b.field);
        if (f == null) return true;
        focus = b.field;
        int previousLength = f.value.length();
        switch (b.edit) {
            case "submit" -> submit(f, send);
            case "backspace" -> f.erase(true);
            case "clear" -> { f.value = ""; f.cursor = 0; }
            case "reveal" -> f.visible = !f.visible;
            default -> f.insert(b.edit);
        }
        soundIfChanged(f, previousLength);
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
        int previousLength = f.value.length();
        switch (key) {
            case GLFW.GLFW_KEY_BACKSPACE -> f.erase(true);
            case GLFW.GLFW_KEY_DELETE -> f.erase(false);
            case GLFW.GLFW_KEY_HOME -> f.cursor = 0;
            case GLFW.GLFW_KEY_END -> f.cursor = f.value.length();
            case GLFW.GLFW_KEY_LEFT -> { if (f.cursor > 0) f.cursor = f.value.offsetByCodePoints(f.cursor, -1); }
            case GLFW.GLFW_KEY_RIGHT -> { if (f.cursor < f.value.length()) f.cursor = f.value.offsetByCodePoints(f.cursor, 1); }
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> submit(f, send);
        }
        soundIfChanged(f, previousLength);
        return true;
    }

    void render(GuiElement e, DrawContext ctx, TextRenderer font, int sw, int sh) {
        Field f = fields.get(e.id);
        if (f == null) return;
        int x = e.getRenderX(sw, 0), y = e.getRenderY(sh, 0);
        boolean active = e.id.equals(focus);
        boolean metal = f.metal && e.width >= 24 && e.height >= 18;
        boolean error = Util.getMeasuringTimeMs() < f.errorUntil;
        int accent = error ? 0xFFFF4B61 : metal ? 0xFF97ED53 : 0xFFEEEEEE;
        Identifier background = error ? f.invalid : active ? f.focused : f.normal;
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, background, x, y, 0f, 0f,
                e.width, e.height, e.width, e.height);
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
        if (value.isEmpty()) ctx.drawTextWithShadow(font, font.trimToWidth(f.hint, width), x + padding, top, metal ? 0xFFC6B8D7 : 0xFFAAAAAA);
        int start = metal ? x + (e.width - font.getWidth(text)) / 2 : x + padding;
        if (!value.isEmpty()) ctx.drawTextWithShadow(font, text, start, top, metal ? 0xFFF1E4FF : 0xFFFFFFFF);
        if (active && Util.getMeasuringTimeMs() % 1000 < 550) {
            int caret = (value.isEmpty() ? x + padding : start) - 1 + font.getWidth(left);
            ctx.fill(caret, top - 1, caret + 1, top + 9, accent);
        }
    }
}
