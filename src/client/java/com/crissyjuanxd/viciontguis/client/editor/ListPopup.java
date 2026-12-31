package com.crissyjuanxd.viciontguis.client.editor;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import net.minecraft.client.input.KeyInput;
import org.lwjgl.glfw.GLFW;

/** Una lista para elegir, con buscador si es larga. Sirve para opciones, guis, variables, letras y lo que haga falta. */
class ListPopup extends Popup {
    record Option(String key, String label, String about, Icon icon) {
        Option(String key, String label) { this(key, label, null, null); }
        Option(String key, String label, String about) { this(key, label, about, null); }
    }

    private static final int ROW = 13, SEARCH_FROM = 11;

    private final List<Option> options;
    private final Set<String> chosen = new LinkedHashSet<>();
    private final Consumer<Set<String>> done;
    private final boolean many;
    private String search = "";
    private boolean opened, follow;
    /** La fila marcada con las flechas, y lo que se ve con lo que se lleva buscado. */
    private int marked = -1;
    private List<Option> found = List.of();

    private ListPopup(int x, int y, int w, List<Option> options, Set<String> chosen, boolean many, Consumer<Set<String>> done) {
        super(null, w, 0);
        this.x = x;
        this.y = y;
        this.options = options;
        this.chosen.addAll(chosen);
        this.many = many;
        this.done = done;
        light = true;
        h = Math.min(190, options.size() * ROW + 6 + (options.size() >= SEARCH_FROM ? 16 : 0));
        if (options.stream().anyMatch(o -> o.about != null)) this.w = Math.max(w, 210);
    }

    static ListPopup one(int x, int y, int w, List<Option> options, String current, Consumer<String> done) {
        return new ListPopup(x, y, w, options, current == null ? Set.of() : Set.of(current), false, s -> done.accept(s.iterator().next()));
    }

    /** Se pueden marcar varias; avisa con cada cambio. */
    static ListPopup many(int x, int y, int w, List<Option> options, Iterable<String> current, Consumer<Set<String>> done) {
        Set<String> set = new LinkedHashSet<>();
        current.forEach(set::add);
        return new ListPopup(x, y, w, options, set, true, done);
    }

    static List<Option> options(Map<String, String> labels) {
        List<Option> list = new ArrayList<>();
        labels.forEach((k, v) -> list.add(new Option(k, v)));
        return list;
    }

    @Override
    void draw(Ui ui) {
        int top = y + 3;
        if (options.size() >= SEARCH_FROM) {
            if (!opened) ui.focus("lista/buscar", search);
            opened = true;
            if (search.isEmpty() && !ui.typing()) Icon.SEARCH.draw(ui.c, x + w - 15, top + 2, Ui.FAINT);
            String now = ui.field("lista/buscar", search, x + 3, top, w - 6, 13, "Buscar...");
            if (!now.equals(search)) marked = now.isEmpty() ? -1 : 0;
            search = now;
            top += 16;
        }
        String find = search.trim().toLowerCase(Locale.ROOT);
        String id = "lista" + System.identityHashCode(this);
        if (follow) ui.reveal(id, marked * ROW, ROW, y + h - 3 - top);
        follow = false;
        int at = ui.beginScroll(id, x + 2, top, w - 4, y + h - 3 - top), line = at;
        found = find.isEmpty() ? options : options.stream().filter(o -> (o.label + " " + o.key + " " + o.about).toLowerCase(Locale.ROOT).contains(find)).toList();
        for (int i = 0; i < found.size(); i++) {
            if (ui.visible(line, ROW)) row(ui, found.get(i), line, i == marked);
            line += ROW;
        }
        if (line == at) {
            ui.text("Nada con ese nombre", x + 8, line + 3, Ui.FAINT);
            line += ROW;
        }
        ui.endScroll(id, at, line);
    }

    @Override
    boolean key(KeyInput input) {
        switch (input.key()) {
            case GLFW.GLFW_KEY_ESCAPE -> close();
            case GLFW.GLFW_KEY_DOWN -> marked = Math.min(marked + 1, found.size() - 1);
            case GLFW.GLFW_KEY_UP -> marked = Math.max(marked - 1, 0);
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> { if (marked >= 0 && marked < found.size()) pick(found.get(marked)); }
            default -> { return false; }
        }
        follow = marked >= 0;
        return true;
    }

    private void row(Ui ui, Option o, int line, boolean marked) {
        boolean on = chosen.contains(o.key), over = ui.hover(x + 2, line, w - 8, ROW) || marked;
        if (on || over) ui.fill(x + 3, line, w - 10, ROW, on ? 0xFF3C1F63 : Ui.LIGHT);
        int tx = x + 7;
        if (many) {
            ui.box(tx, line + 2, 9, 9, on ? Ui.ACCENT : Ui.BOX, on ? 0xFFFFFFFF : Ui.EDGE);
            tx += 13;
        }
        if (o.icon != null) {
            o.icon.draw(ui.c, tx, line + 2, on || over ? Ui.TEXT : Ui.SOFT);
            tx += 13;
        }
        int right = x + w - 9;
        if (o.about != null && !o.about.isEmpty()) {
            int half = Math.max(70, (right - tx) * 6 / 10);
            String label = ui.fit(o.label, half);
            ui.text(label, tx, line + 3, on || over ? Ui.TEXT : 0xFFD9CBEA);
            int from = tx + Math.max(ui.width(label), 0) + 8;
            String about = ui.fit(o.about, right - from);
            ui.text(about, right - ui.width(about), line + 3, Ui.FAINT);
            if (over && !marked) ui.hint(o.about);
        } else ui.text(o.label, tx, line + 3, right - tx, on || over ? Ui.TEXT : 0xFFD9CBEA);
        if (ui.press(x + 2, line, w - 8, ROW)) pick(o);
    }

    private void pick(Option o) {
        Ui.click();
        if (many) {
            if (!chosen.remove(o.key)) chosen.add(o.key);
            done.accept(new LinkedHashSet<>(chosen));
            return;
        }
        close();
        done.accept(Set.of(o.key));
    }
}
