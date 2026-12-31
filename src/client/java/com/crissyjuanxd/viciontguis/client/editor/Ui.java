package com.crissyjuanxd.viciontguis.client.editor;

import com.crissyjuanxd.viciontguis.client.ViciontGuisClient;
import com.crissyjuanxd.viciontguis.client.gui.engine.GuiTexts;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.cursor.StandardCursors;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Los controles del editor. Todo se dibuja en cada fotograma y el propio control dice si lo tocaron, así la
 * interfaz siempre muestra lo que hay de verdad en la gui.
 */
final class Ui {
    static final int BACK = 0xF2110A19, BOX = 0xFF1B1127, LIGHT = 0xFF291A3B, EDGE = 0xFF4A2F6E, ACCENT = 0xFFB04DFF;
    static final int TEXT = 0xFFEFE6F9, SOFT = 0xFF9C88B6, FAINT = 0xFF6E5A88, ON = 0xFF55278A, BAD = 0xFFFF7A8A, GOOD = 0xFF8BE8A4;

    DrawContext c;
    TextRenderer tr;
    int w, h;
    float mx, my;
    /** Esta capa recibe el ratón: las que tienen una ventana encima, no. */
    boolean live;
    boolean down, downRight, downMiddle, shift, ctrl;
    long now;

    private boolean press, pressRight, pressMiddle, twice, released, focusClaimed, focusSeen;
    private float wheel;
    private final List<Object> typed = new ArrayList<>();
    private final Deque<int[]> clips = new ArrayDeque<>();
    private final Map<String, Float> scrolls = new HashMap<>();
    private final Map<String, Integer> heights = new HashMap<>();
    private String hint;

    /** El control que se está arrastrando. */
    String held;
    float heldX, heldY;
    double heldValue;

    // El campo donde se escribe
    String focus;
    // El último campo donde se escribió y por dónde iba, para poner ahí lo que se elija en una lista
    private String lastField = "";
    private int lastFrom, lastTo;
    private String buffer = "";
    private int cursor, anchor;
    private float slide;
    private int slideLine;
    private boolean fresh;

    // ---- Entrada ----

    void clicked(int button, boolean twice) {
        if (button == 0) { press = true; down = true; this.twice = twice; }
        else if (button == 1) { pressRight = true; downRight = true; }
        else if (button == 2) { pressMiddle = true; downMiddle = true; }
    }

    void released(int button) {
        if (button == 0) { released = true; down = false; }
        else if (button == 1) downRight = false;
        else if (button == 2) downMiddle = false;
    }

    void scrolled(double amount) { wheel += (float) amount; }

    void type(Object key) { typed.add(key); }

    void begin(DrawContext c, TextRenderer tr, int w, int h, float mx, float my) {
        this.c = c;
        this.tr = tr;
        this.w = w;
        this.h = h;
        this.mx = mx;
        this.my = my;
        now = Util.getMeasuringTimeMs();
        hint = null;
        focusClaimed = focusSeen = false;
        live = true;
    }

    void end() {
        if (press && !focusClaimed || focus != null && !focusSeen) focus = null;
        if (released || !down) held = null;
        press = pressRight = pressMiddle = twice = released = false;
        wheel = 0;
        typed.clear();
        if (hint != null && held == null) drawHint();
    }

    boolean hover(float x, float y, float w, float h) {
        if (!live || mx < x || my < y || mx >= x + w || my >= y + h) return false;
        int[] k = clips.peek();
        return k == null || mx >= k[0] && my >= k[1] && mx < k[2] && my < k[3];
    }

    /** El clic izquierdo dentro de ese sitio. Quien lo recibe se lo queda. */
    boolean press(float x, float y, float w, float h) {
        if (!press || held != null || !hover(x, y, w, h)) return false;
        press = false;
        // Soltó el campo donde escribía
        if (!focusClaimed) focus = null;
        return true;
    }

    boolean pressRight(float x, float y, float w, float h) {
        if (!pressRight || !hover(x, y, w, h)) return false;
        pressRight = false;
        focus = null;
        return true;
    }

    boolean pressMiddle(float x, float y, float w, float h) {
        if (!pressMiddle || !hover(x, y, w, h)) return false;
        pressMiddle = false;
        return true;
    }

    boolean twice() { return twice; }

    boolean released() { return released; }

    float wheel(float x, float y, float w, float h) {
        if (wheel == 0 || !hover(x, y, w, h)) return 0;
        float k = wheel;
        wheel = 0;
        return k;
    }

    void hold(String id) {
        held = id;
        heldX = mx;
        heldY = my;
    }

    boolean holding(String id) { return id.equals(held); }

    void hint(String text) { if (text != null && !text.isEmpty()) hint = text; }

    static void click() {
        MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.UI_BUTTON_CLICK.value(), 1f, 0.2f * ViciontGuisClient.MENU_VOLUME));
    }

    // ---- Dibujar ----

    void clip(int x, int y, int w, int h) {
        c.enableScissor(x, y, x + w, y + h);
        int[] p = clips.peek();
        clips.push(p == null ? new int[]{x, y, x + w, y + h} : new int[]{Math.max(x, p[0]), Math.max(y, p[1]), Math.min(x + w, p[2]), Math.min(y + h, p[3])});
    }

    void unclip() {
        c.disableScissor();
        clips.pop();
    }

    void fill(int x, int y, int w, int h, int color) { c.fill(x, y, x + w, y + h, color); }

    void box(int x, int y, int w, int h, int back, int edge) {
        c.fill(x + 1, y + 1, x + w - 1, y + h - 1, back);
        c.drawStrokedRectangle(x, y, w, h, edge);
    }

    String fit(String s, int width) {
        return tr.getWidth(s) <= width ? s : tr.trimToWidth(s, Math.max(0, width - tr.getWidth("…"))) + "…";
    }

    int width(String s) { return tr.getWidth(s); }

    void text(String s, int x, int y, int color) { c.drawText(tr, s, x, y, color, false); }

    void text(String s, int x, int y, int maxWidth, int color) { c.drawText(tr, fit(s, maxWidth), x, y, color, false); }

    void center(String s, int x, int y, int w, int color) {
        String f = fit(s, w - 2);
        c.drawText(tr, f, x + (w - tr.getWidth(f) + 1) / 2, y, color, false);
    }

    /** Texto de varias líneas. Devuelve lo que ocupa de alto. */
    int wrapped(String s, int x, int y, int width, int color) {
        int top = y;
        for (String line : s.split("\n", -1)) {
            if (line.isEmpty()) { y += 5; continue; }
            for (var part : tr.wrapLines(net.minecraft.text.Text.literal(line), width)) {
                c.drawText(tr, part, x, y, color, false);
                y += 10;
            }
        }
        return y - top;
    }

    private void drawHint() {
        c.createNewRootLayer();
        int width = 170;
        List<net.minecraft.text.OrderedText> lines = new ArrayList<>();
        for (String s : hint.split("\n")) lines.addAll(tr.wrapLines(net.minecraft.text.Text.literal(s), width));
        int tw = 0;
        for (var l : lines) tw = Math.max(tw, tr.getWidth(l));
        int bw = tw + 9, bh = lines.size() * 10 + 6;
        int x = Math.clamp((int) mx + 9, 2, Math.max(2, w - bw - 2)), y = (int) my + 12;
        if (y + bh > h - 2) y = Math.max(2, (int) my - bh - 5);
        box(x, y, bw, bh, 0xFA150D20, ACCENT);
        for (int i = 0; i < lines.size(); i++) c.drawText(tr, lines.get(i), x + 5, y + 4 + i * 10, TEXT, false);
    }

    // ---- Zonas que se desplazan ----

    /** Devuelve la y del primer renglón. */
    int beginScroll(String id, int x, int y, int w, int h) {
        int content = heights.getOrDefault(id, 0);
        float at = scrolls.getOrDefault(id, 0f), max = Math.max(0, content - h);
        if (max > 0) {
            String bar = id + "/bar";
            int size = Math.max(12, h * h / content), top = y + Math.round((h - size) * (at / max));
            boolean over = hover(x + w - 5, y, 5, h);
            if (press(x + w - 5, y, 5, h)) {
                hold(bar);
                if (my < top || my >= top + size) at = Math.clamp((my - y - size / 2f) / (h - size), 0f, 1f) * max;
                heldValue = at;
            }
            if (holding(bar)) at = (float) heldValue + (my - heldY) / Math.max(1f, h - size) * max;
            fill(x + w - 3, y, 2, h, 0xFF20152E);
            fill(x + w - 3, y + Math.round((h - size) * (Math.clamp(at, 0f, max) / max)), 2, size, over || holding(bar) ? ACCENT : EDGE);
        }
        scrolls.put(id, at);
        clip(x, y, w, h);
        scrollX = x;
        scrollY = y;
        scrollW = w;
        scrollH = h;
        return y - Math.round(Math.clamp(at, 0f, max));
    }

    private int scrollX, scrollY, scrollW, scrollH;

    /** top: lo que devolvió beginScroll; bottom: donde terminó el contenido. */
    void endScroll(String id, int top, int bottom) {
        unclip();
        int content = bottom - top;
        heights.put(id, content);
        float max = Math.max(0, content - scrollH);
        scrolls.put(id, Math.clamp(scrolls.getOrDefault(id, 0f) - wheel(scrollX, scrollY, scrollW, scrollH) * 26f, 0f, max));
    }

    /** Baja o sube lo justo para que se vea una fila que está a esa altura del contenido. */
    void reveal(String id, int row, int size, int h) {
        float at = scrolls.getOrDefault(id, 0f);
        scrolls.put(id, Math.clamp(at, Math.min(row + size - h, row), row));
    }

    void scrollTo(String id, float at) { scrolls.put(id, at); }

    boolean visible(int y, int h) {
        int[] k = clips.peek();
        return k == null || y + h > k[1] && y < k[3];
    }

    // ---- Controles ----

    boolean button(String label, int x, int y, int w, int h) { return button(null, label, x, y, w, h, false, null); }

    boolean button(Icon icon, String label, int x, int y, int w, int h, boolean on, String about) {
        return button(icon, label, x, y, w, h, on, about, true);
    }

    boolean button(Icon icon, String label, int x, int y, int w, int h, boolean on, String about, boolean enabled) {
        boolean over = hover(x, y, w, h);
        if (over) {
            hint(about);
            if (enabled) c.setCursor(StandardCursors.POINTING_HAND);
        }
        over &= enabled;
        box(x, y, w, h, on ? ON : over ? LIGHT : BOX, on ? ACCENT : over ? 0xFF7A52AE : EDGE);
        int color = !enabled ? 0xFF5B4A70 : on || over ? TEXT : SOFT;
        if (label == null || label.isEmpty()) {
            if (icon != null) icon.draw(c, x + (w - 9) / 2, y + (h - 9) / 2, color);
        } else if (icon == null) center(label, x, y + (h - 7) / 2, w, color);
        else {
            String f = fit(label, w - 18);
            int tw = width(f) + 12, tx = x + (w - tw) / 2;
            icon.draw(c, tx, y + (h - 9) / 2, color);
            text(f, tx + 12, y + (h - 7) / 2, color);
        }
        if (enabled && press(x, y, w, h)) {
            click();
            return true;
        }
        return false;
    }

    boolean icon(Icon icon, int x, int y, int size, boolean on, String about) { return button(icon, null, x, y, size, size, on, about); }

    boolean icon(Icon icon, int x, int y, int size, boolean on, String about, boolean enabled) { return button(icon, null, x, y, size, size, on, about, enabled); }

    /** Un dibujo suelto que se puede pulsar, sin caja. */
    boolean bare(Icon icon, int x, int y, int color, String about) {
        boolean over = hover(x - 1, y - 1, 11, 11);
        if (over) {
            hint(about);
            c.setCursor(StandardCursors.POINTING_HAND);
        }
        icon.draw(c, x, y, over ? TEXT : color);
        if (press(x - 1, y - 1, 11, 11)) {
            click();
            return true;
        }
        return false;
    }

    boolean toggle(boolean on, int x, int y, String about) {
        boolean over = hover(x, y, 20, 10);
        if (over) {
            hint(about);
            c.setCursor(StandardCursors.POINTING_HAND);
        }
        box(x, y, 20, 10, on ? 0xFF6D2FB3 : 0xFF241833, on || over ? ACCENT : EDGE);
        int dot = on ? x + 11 : x + 2;
        fill(dot, y + 2, 7, 6, on ? 0xFFFFFFFF : 0xFF77628F);
        if (press(x, y, 20, 10)) {
            click();
            return !on;
        }
        return on;
    }

    /** Un interruptor con su texto delante, de lado a lado. */
    boolean flag(String label, boolean on, int x, int y, int w, String about) {
        boolean over = hover(x, y, w, 12);
        if (over) hint(about);
        text(label, x, y + 2, w - 24, over ? TEXT : SOFT);
        boolean pressed = press(x, y, w - 21, 12);
        if (pressed) click();
        boolean next = toggle(on, x + w - 20, y + 1, about);
        return pressed ? !on : next;
    }

    float slider(String id, float value, float min, float max, int x, int y, int w) {
        boolean over = hover(x, y, w, 10);
        if (over) c.setCursor(StandardCursors.RESIZE_EW);
        if (press(x, y, w, 10)) hold(id);
        if (holding(id)) value = min + Math.clamp((mx - x - 2) / (w - 4), 0f, 1f) * (max - min);
        int dot = x + Math.round(Math.clamp((value - min) / (max - min), 0f, 1f) * (w - 4));
        fill(x, y + 4, w, 2, 0xFF2C1D40);
        fill(x, y + 4, dot - x + 2, 2, ACCENT);
        fill(dot, y + 1, 4, 8, over || holding(id) ? 0xFFFFFFFF : 0xFFDCC5F7);
        return value;
    }

    /** Una pestaña o fila de opciones; devuelve la elegida. */
    int tabs(String[] labels, int current, int x, int y, int each, int h) {
        for (int i = 0; i < labels.length; i++) if (button(null, labels[i], x + i * (each + 2), y, each, h, i == current, null)) current = i;
        return current;
    }

    // ---- Escribir ----

    String field(String id, String value, int x, int y, int w, int h, String placeholder) { return field(id, value, x, y, w, h, placeholder, false); }

    /** Deja un campo listo para escribir, sin hacer clic en él. */
    void focus(String id, String value) {
        focus = id;
        buffer = value;
        slide = slideLine = anchor = 0;
        cursor = value.length();
        fresh = true;
    }

    /**
     * Un campo de texto. Devuelve lo que hay escrito ahora mismo.
     * Con lines, Enter salta de línea; si no, Enter termina de escribir.
     */
    String field(String id, String value, int x, int y, int w, int h, String placeholder, boolean lines) {
        if (value == null) value = "";
        boolean mine = id.equals(focus), over = hover(x, y, w, h);
        if (over) c.setCursor(StandardCursors.IBEAM);
        if (press && held == null && over) {
            press = false;
            focusClaimed = focusSeen = true;
            boolean again = mine;
            if (!mine) {
                focus = id;
                buffer = value;
                slide = 0;
                slideLine = 0;
                fresh = true;
            }
            cursor = at(x, y, lines);
            anchor = shift && again ? anchor : cursor;
            if (!lines && !again || twice) {
                anchor = 0;
                cursor = buffer.length();
            } else hold(id + "/select");
            mine = true;
        }
        box(x, y, w, h, mine ? 0xFF150D20 : 0xFF180F24, mine ? ACCENT : over ? 0xFF7A52AE : EDGE);
        if (!mine) {
            clip(x + 1, y + 1, w - 2, h - 2);
            if (value.isEmpty()) text(placeholder == null ? "" : placeholder, x + 4, lines ? y + 4 : y + (h - 7) / 2, FAINT);
            else if (lines) {
                String[] all = value.split("\n", -1);
                for (int i = 0; i < all.length && 4 + i * 10 < h; i++) text(all[i].replace('§', '&'), x + 4, y + 4 + i * 10, TEXT);
            } else text(value.replace('§', '&').replace("\n", "\\n"), x + 4, y + (h - 7) / 2, w - 8, TEXT);
            unclip();
            return value;
        }

        focusSeen = true;
        if (holding(id + "/select")) cursor = at(x, y, lines);
        boolean leave = false;
        for (Object k : typed) {
            if (k instanceof String s) insert(s);
            else if (k instanceof KeyInput input) leave |= key(input, lines);
        }
        cursor = Math.min(cursor, buffer.length());
        anchor = Math.min(anchor, buffer.length());
        String[] all = lines ? buffer.split("\n", -1) : new String[]{buffer};
        int line = lines ? count(buffer, cursor) : 0, start = lineStart(line, lines);
        float cx = width(all[line].substring(0, cursor - start));
        slide = Math.clamp(slide, cx - (w - 9), cx);
        slide = Math.max(0, slide);
        int fits = Math.max(1, (h - 5) / 10);
        slideLine = Math.clamp(slideLine, Math.max(0, line - fits + 1), line);
        int tx = x + 4 - Math.round(slide), ty = lines ? y + 4 - slideLine * 10 : y + (h - 7) / 2;
        clip(x + 1, y + 1, w - 2, h - 2);
        int from = Math.min(cursor, anchor), to = Math.max(cursor, anchor), pos = 0;
        for (int i = 0; i < all.length; i++) {
            String s = all[i];
            int a = Math.clamp(from - pos, 0, s.length()), b = Math.clamp(to - pos, 0, s.length());
            if (to > from && to >= pos && from <= pos + s.length()) fill(tx + width(s.substring(0, a)), ty + i * 10 - 1, Math.max(1, width(s.substring(a, b))), 10, 0xFF6D2FB3);
            text(s, tx, ty + i * 10, TEXT);
            pos += s.length() + 1;
        }
        if (now / 500 % 2 == 0 || fresh) fill(tx + Math.round(cx), ty + line * 10 - 1, 1, 9, 0xFFFFFFFF);
        fresh = false;
        unclip();
        // El buscador de una lista no cuenta: lo que se elija va al campo de antes
        if (!id.startsWith("lista/")) {
            lastField = id;
            lastFrom = from;
            lastTo = to;
        }
        String out = buffer;
        if (leave) focus = null;
        return out;
    }

    /** Un campo para textos que se leen en la gui: los colores se ven y se escriben con &, y se guardan con §. */
    String rich(String id, String value, int x, int y, int w, int h, String placeholder, boolean lines) {
        String shown = value == null ? "" : value.replace('§', '&'), typed = field(id, shown, x, y, w, h, placeholder, lines);
        return typed.equals(shown) ? value == null ? "" : value : GuiTexts.fromTyped(typed);
    }

    /**
     * Mete algo en un texto por donde iba el cursor, o al final si no se escribió en ese campo.
     * Con end, lo que estaba seleccionado queda en medio de los dos.
     */
    String put(String id, String value, String what, String end) {
        boolean same = id.equals(lastField) && lastTo <= value.length();
        int from = same ? lastFrom : value.length(), to = same ? lastTo : value.length();
        String chosen = value.substring(from, to), added = what + (chosen.isEmpty() ? "" : end == null ? "" : chosen + end);
        lastField = id;
        lastFrom = lastTo = from + added.length();
        return value.substring(0, from) + added + value.substring(to);
    }

    private static int count(String s, int end) {
        int n = 0;
        for (int i = 0; i < end; i++) if (s.charAt(i) == '\n') n++;
        return n;
    }

    private int lineStart(int line, boolean lines) {
        if (!lines) return 0;
        int at = 0;
        while (line-- > 0) at = buffer.indexOf('\n', at) + 1;
        return at;
    }

    /** La letra que hay debajo del ratón. */
    private int at(int x, int y, boolean lines) {
        int line = lines ? Math.clamp((int) ((my - y - 3) / 10) + slideLine, 0, count(buffer, buffer.length())) : 0;
        int start = lineStart(line, lines), end = lines ? buffer.indexOf('\n', start) : -1;
        String s = buffer.substring(start, end < 0 ? buffer.length() : end);
        float want = mx - x - 4 + slide;
        int i = 0;
        while (i < s.length()) {
            float a = width(s.substring(0, i)), b = width(s.substring(0, i + 1));
            if (want < (a + b) / 2f) break;
            i++;
        }
        return start + i;
    }

    void insert(String s) {
        int from = Math.min(cursor, anchor), to = Math.max(cursor, anchor);
        buffer = buffer.substring(0, from) + s + buffer.substring(to);
        cursor = anchor = from + s.length();
        fresh = true;
    }

    private boolean key(KeyInput k, boolean lines) {
        var keyboard = MinecraftClient.getInstance().keyboard;
        String chosen = buffer.substring(Math.min(cursor, anchor), Math.max(cursor, anchor));
        fresh = true;
        if (k.isSelectAll()) { anchor = 0; cursor = buffer.length(); return false; }
        if (k.isCopy()) { if (!chosen.isEmpty()) keyboard.setClipboard(chosen); return false; }
        if (k.isCut()) { if (!chosen.isEmpty()) { keyboard.setClipboard(chosen); insert(""); } return false; }
        if (k.isPaste()) {
            String s = keyboard.getClipboard().replace("\r", "");
            insert(lines ? s : s.replace('\n', ' '));
            return false;
        }
        switch (k.key()) {
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> { if (lines) insert("\n"); else return true; }
            case GLFW.GLFW_KEY_BACKSPACE -> { if (chosen.isEmpty()) anchor = jump(-1, k.hasCtrl()); insert(""); }
            case GLFW.GLFW_KEY_DELETE -> { if (chosen.isEmpty()) anchor = jump(1, k.hasCtrl()); insert(""); }
            case GLFW.GLFW_KEY_LEFT -> move(!k.hasShift() && !chosen.isEmpty() ? Math.min(cursor, anchor) : jump(-1, k.hasCtrl()), k.hasShift());
            case GLFW.GLFW_KEY_RIGHT -> move(!k.hasShift() && !chosen.isEmpty() ? Math.max(cursor, anchor) : jump(1, k.hasCtrl()), k.hasShift());
            case GLFW.GLFW_KEY_HOME -> move(lines ? buffer.lastIndexOf('\n', cursor - 1) + 1 : 0, k.hasShift());
            case GLFW.GLFW_KEY_END -> { int e = lines ? buffer.indexOf('\n', cursor) : -1; move(e < 0 ? buffer.length() : e, k.hasShift()); }
            case GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_DOWN -> {
                if (!lines) return false;
                int line = count(buffer, cursor), to = line + (k.key() == GLFW.GLFW_KEY_UP ? -1 : 1);
                if (to < 0 || to > count(buffer, buffer.length())) return false;
                int col = cursor - lineStart(line, true), start = lineStart(to, true), end = buffer.indexOf('\n', start);
                move(Math.min(start + col, end < 0 ? buffer.length() : end), k.hasShift());
            }
            default -> { }
        }
        return false;
    }

    private void move(int to, boolean select) {
        cursor = to;
        if (!select) anchor = to;
    }

    private int jump(int side, boolean word) {
        int i = cursor;
        do {
            if (side < 0 && i <= 0 || side > 0 && i >= buffer.length()) break;
            i = buffer.offsetByCodePoints(i, side);
        } while (word && i > 0 && i < buffer.length() && Character.isLetterOrDigit(buffer.charAt(side < 0 ? i - 1 : i)));
        return i;
    }

    boolean typing() { return focus != null; }
}
