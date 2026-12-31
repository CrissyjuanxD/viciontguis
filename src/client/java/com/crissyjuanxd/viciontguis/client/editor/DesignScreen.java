package com.crissyjuanxd.viciontguis.client.editor;

import com.crissyjuanxd.viciontguis.client.gui.GuiElement;
import com.crissyjuanxd.viciontguis.client.gui.GuiView;
import com.crissyjuanxd.viciontguis.client.gui.OverlayManager;
import com.crissyjuanxd.viciontguis.client.gui.engine.GuiTextures;
import com.crissyjuanxd.viciontguis.client.gui.engine.GuiVars;
import com.crissyjuanxd.viciontguis.client.gui.engine.Json;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Donde se diseña una gui: a la izquierda sus objetos, en medio cómo se ve y a la derecha lo que se puede cambiar. */
final class DesignScreen extends EditorScreen {
    private static final int TOP = 20, LEFT = 122, RIGHT = 190, LAYER = 12;
    private static final Pattern VARIABLE = Pattern.compile("\\{([A-Za-z0-9_.\\-]+)(?::[^}]*)?}");
    /** Los objetos bloqueados de cada gui, mientras dure la sesión. */
    private static final Map<String, Set<String>> LOCKS = new HashMap<>();
    private static final Set<String> FOLDED = new HashSet<>();
    private static List<JsonObject> clipboard = List.of();
    private static JsonObject clipboardGroup;

    final Doc doc;
    private final Canvas canvas;
    private boolean fresh, panels = true, hiding, hudWas;
    /** La fila de una lista, si es eso lo que se diseña. */
    float rowW = 120, rowH = 16;
    /** Hasta dónde llegaron las propiedades, para poder bajar por ellas. */
    int bottom;
    String newVar = "";
    // El nombre a medio escribir de un objeto: solo se usa cuando vale
    JsonObject renaming;
    String newId = "";
    private boolean playTip;
    private int sampled = -1;

    /** fresh: todavía no existe en el server. */
    DesignScreen(Doc doc, boolean fresh, Screen parent) {
        super("ViciontGuis", parent);
        this.doc = doc;
        this.fresh = fresh;
        doc.dirty = fresh;
        canvas = new Canvas(this, doc);
        canvas.window = ViewPopup.mine();
    }

    @Override
    protected void init() {
        // Lo que se está editando no debe confundirse con lo que hay puesto en el HUD
        if (hiding) return;
        hiding = true;
        hudWas = client.options.hudHidden;
        client.options.hudHidden = true;
        OverlayManager.paused = true;
    }

    @Override
    public void removed() {
        if (!hiding) return;
        hiding = false;
        client.options.hudHidden = hudWas;
        OverlayManager.paused = false;
        GuiVars.TEST.clear();
        sampled = -1;
    }

    Map<String, String> ownVars() {
        Map<String, String> m = new LinkedHashMap<>();
        JsonObject own = Json.object(doc.gui, "vars");
        if (own != null) for (var e : own.entrySet()) if (e.getValue().isJsonPrimitive()) m.put(e.getKey(), e.getValue().getAsString());
        return m;
    }

    // ---- Dibujar ----

    @Override
    void draw(Ui ui) {
        int side = panels ? LEFT : 0, props = panels ? RIGHT : 0;
        canvas.x = side;
        canvas.y = TOP;
        canvas.w = ui.w - side - props;
        canvas.h = ui.h - TOP;
        samples();
        GuiView.simulated = canvas.window;
        try {
            canvas.draw(ui);
            status(ui);
            if (panels) {
                layers(ui, 0, TOP, LEFT, ui.h - TOP);
                properties(ui, ui.w - RIGHT, TOP, RIGHT, ui.h - TOP);
            }
        } finally {
            GuiView.simulated = null;
        }
        top(ui);
        if (ui.released()) doc.settle();
    }

    void playTooltip(GuiView v) { playTip = true; }

    @Override
    public void render(net.minecraft.client.gui.DrawContext c, int mouseX, int mouseY, float delta) {
        super.render(c, mouseX, mouseY, delta);
        // Los recuadros de texto del juego van en las medidas de la ventana, no en las del editor
        if (playTip && canvas.play != null && !hasPopup()) canvas.play.tooltip(c, textRenderer, mouseX, mouseY);
        playTip = false;
    }

    private void top(Ui ui) {
        ui.fill(0, 0, ui.w, TOP - 1, 0xFF170E24);
        ui.fill(0, TOP - 1, ui.w, 1, Ui.EDGE);
        int x = 3, y = 2;
        if (ui.icon(Icon.BACK, x, y, 15, false, "Volver")) close();
        x += 20;
        Icon.ofTarget(doc.target()).draw(ui.c, x, y + 3, Ui.ACCENT);
        x += 12;
        int room = Math.max(60, ui.w - 460);
        ui.text((doc.dirty ? "* " : "") + (doc.row() ? "Fila de la lista" : doc.name()), x, y + 4, room, Ui.TEXT);
        x += room + 6;
        boolean play = canvas.play != null;
        if (ui.icon(Icon.UNDO, x, y, 15, false, "Deshacer (Ctrl+Z)", !play && doc.canUndo())) doc.undo();
        if (ui.icon(Icon.REDO, x + 17, y, 15, false, "Rehacer (Ctrl+Y)", !play && doc.canRedo())) doc.redo();
        x += 40;
        if (ui.icon(Icon.GRID, x, y, 15, Prefs.grid, "Cuadrícula (G)")) toggleGrid();
        if (ui.icon(Icon.MAGNET, x + 17, y, 15, Prefs.snapObjects || Prefs.snapGrid, "Que se pegue al mover (M)")) toggleSnap();
        if (ui.icon(Icon.GEAR, x + 34, y, 15, false, "Cuadrícula, imanes, fondo y tamaño de ventana")) open(new ViewPopup(x + 34, TOP + 1, canvas));
        x += 57;
        if (ui.icon(Icon.MINUS, x, y, 15, false, "Alejar")) canvas.zoom = Math.max(0.3f, canvas.zoom / 1.25f);
        if (ui.button(null, Math.round(canvas.zoom * 100) + "%", x + 17, y, 34, 15, false, "Ajustar a la vista (F)")) canvas.fit();
        if (ui.icon(Icon.PLUS, x + 53, y, 15, false, "Acercar")) canvas.zoom = Math.min(24f, canvas.zoom * 1.25f);

        x = ui.w - 3;
        x -= 66;
        if (ui.button(doc.row() ? Icon.CHECK : Icon.SAVE, doc.row() ? "Listo" : "Guardar", x, y, 66, 15, doc.dirty, doc.row() ? "Volver a la gui con la fila cambiada" : "Se guarda y les llega a todos al momento (Ctrl+S)")) save(null);
        if (!doc.row()) {
            x -= 60;
            if (ui.button(Icon.PLAY, play ? "Parar" : "Probar", x, y, 58, 15, play, "Ver las animaciones y usar los botones aquí mismo (P)")) play();
        }
        if (doc.created() && !doc.replaces()) {
            x -= 88;
            int n = doc.def.has("when") ? doc.def.getAsJsonArray("when").size() : 0;
            if (ui.button(Icon.CLOCK, "Cuándo sale", x, y, 86, 15, false, n == 0 ? "Ahora solo si algo la abre" : null)) {
                boolean overlay = !doc.menu();
                open(new WhenPopup(doc.id, Json.number(doc.gui, "seconds", 0), Json.array(doc.def, "when"), overlay, overlay, a -> doc.edit("cuando", () -> doc.def.add("when", a))));
            }
        }
    }

    private void play() {
        canvas.play(canvas.play == null);
        if (canvas.play != null) notice(true, "Pasa el cursor y haz clic en la gui. Nada sale de aquí: ningún comando ni item de verdad.");
    }

    private void toggleGrid() {
        Prefs.grid = !Prefs.grid;
        Prefs.save();
    }

    private void toggleSnap() {
        Prefs.snapObjects = !(Prefs.snapObjects || Prefs.snapGrid);
        if (!Prefs.snapObjects) Prefs.snapGrid = false;
        Prefs.save();
    }

    private void status(Ui ui) {
        ui.fill(canvas.x, ui.h - 11, canvas.w, 11, 0xE0120A1C);
        ui.text(canvas.status(), canvas.x + 4, ui.h - 9, canvas.w - 8, Ui.FAINT);
    }

    private void properties(Ui ui, int x, int y, int w, int h) {
        ui.fill(x, y, w, h, 0xFF140C1E);
        ui.fill(x, y, 1, h, Ui.EDGE);
        String id = "propiedades/" + (doc.group != null ? "grupo" : doc.selected.isEmpty() ? "" : doc.selected.size() > 1 ? "varios" : Json.string(doc.selected.getFirst(), "type", "image"));
        int at = ui.beginScroll(id, x + 1, y, w - 1, h);
        Props.draw(this, ui, x + 7, at + 4, w - 15);
        ui.endScroll(id, at, bottom + 10);
    }

    // ---- Capas ----

    private record Layer(JsonObject element, String group, boolean header) {}

    private List<Layer> layerList() {
        List<Layer> out = new ArrayList<>();
        List<JsonObject> all = doc.elements().reversed();
        Set<String> done = new HashSet<>();
        for (JsonObject e : all) {
            String g = Json.string(e, "group", null);
            if (g == null || doc.groupJson(g) == null) {
                out.add(new Layer(e, null, false));
                continue;
            }
            if (!done.add(g)) continue;
            out.add(new Layer(null, g, true));
            if (!FOLDED.contains(doc.id + "/" + g)) for (JsonObject m : all) if (g.equals(Json.string(m, "group", null))) out.add(new Layer(m, g, false));
        }
        return out;
    }

    private void layers(Ui ui, int x, int y, int w, int h) {
        ui.fill(x, y, w, h, 0xFF140C1E);
        ui.fill(x + w - 1, y, 1, h, Ui.EDGE);
        if (ui.button(Icon.PLUS, "Agregar", x + 4, y + 4, w - 9, 15, true, "Imágenes, textos, botones, items, barras, slots... (A)")) openAdd();
        int top = y + 23, height = h - 23 - 20;
        List<Layer> layers = layerList();
        int at = ui.beginScroll("capas", x, top, w - 1, height), row = at, drop = -1;
        boolean dragging = ui.holding("capas/mover") && Math.abs(ui.my - ui.heldY) > 4;
        for (int i = 0; i < layers.size(); i++) {
            if (ui.visible(row, LAYER)) layer(ui, layers.get(i), x + 2, row, w - 8);
            if (dragging && ui.my >= row - (i == 0 ? 200 : 0) && ui.my < row + LAYER) drop = ui.my < row + LAYER / 2f ? i : i + 1;
            row += LAYER;
        }
        if (dragging && drop < 0) drop = layers.size();
        if (layers.isEmpty()) row += ui.wrapped("Todavía no hay nada. Pulsa Agregar.", x + 6, row + 4, w - 14, Ui.FAINT) + 6;
        if (dragging) {
            ui.fill(x + 3, at + drop * LAYER - 1, w - 11, 2, Ui.ACCENT);
            if (ui.released()) drop(layers, drop);
        }
        if (ui.press(x, Math.max(top, row), w - 6, top + height - row)) doc.select(null, false);
        ui.endScroll("capas", at, row);
        int by = y + h - 17, bw = (w - 9) / 5;
        boolean any = !doc.selected.isEmpty();
        if (ui.button(Icon.UP, null, x + 4, by, bw - 1, 14, false, "Una capa más arriba (Re Pág)", any)) doc.order(1);
        if (ui.button(Icon.DOWN, null, x + 4 + bw, by, bw - 1, 14, false, "Una capa más abajo (Av Pág)", any)) doc.order(-1);
        if (ui.button(Icon.GROUP, null, x + 4 + bw * 2, by, bw - 1, 14, false, "Unir en uno solo (Ctrl+G)", doc.selected.size() > 1 && doc.group == null)) doc.join();
        if (ui.button(Icon.COPY, null, x + 4 + bw * 3, by, bw - 1, 14, false, "Duplicar (Ctrl+D)", any)) duplicate();
        if (ui.button(Icon.TRASH, null, x + 4 + bw * 4, by, bw - 1, 14, false, "Borrar (Supr)", any)) doc.delete();
    }

    private void layer(Ui ui, Layer l, int x, int y, int w) {
        boolean on = l.header ? l.group.equals(doc.group) : doc.isSelected(l.element), over = ui.hover(x, y, w, LAYER);
        if (on || over) ui.fill(x, y, w, LAYER, on ? 0xFF3C1F63 : Ui.LIGHT);
        int tx = x + (l.group != null && !l.header ? 10 : 2);
        JsonObject o = l.header ? doc.groupJson(l.group) : l.element;
        boolean visible = Json.flag(o, "visible", true), locked = !l.header && locked(l.element);
        if (l.header) {
            String key = doc.id + "/" + l.group;
            boolean folded = FOLDED.contains(key);
            if (ui.bare(folded ? Icon.RIGHT : Icon.DOWN, tx, y + 2, Ui.FAINT, null) && !FOLDED.remove(key)) FOLDED.add(key);
            tx += 11;
        }
        (l.header ? Icon.GROUP : Icon.ofType(Json.string(o, "type", "image"))).draw(ui.c, tx, y + 2, on ? Ui.TEXT : Ui.SOFT);
        int right = x + w - 11;
        if (over || !visible) {
            if (ui.bare(visible ? Icon.EYE : Icon.EYE_OFF, right, y + 2, Ui.FAINT, visible ? "Ocultar" : "Mostrar")) doc.edit(null, () -> { if (visible) o.addProperty("visible", false); else o.remove("visible"); });
            right -= 11;
        }
        if (!l.header && (over || locked)) {
            if (ui.bare(locked ? Icon.LOCK : Icon.UNLOCK, right, y + 2, locked ? 0xFFE8B95A : Ui.FAINT, locked ? "Desbloquear" : "Bloquear, para no moverlo sin querer")) {
                Set<String> set = LOCKS.computeIfAbsent(doc.id, k -> new HashSet<>());
                if (!set.remove(Doc.id(l.element))) set.add(Doc.id(l.element));
            }
            right -= 11;
        }
        ui.text(l.header ? l.group : Doc.id(o), tx + 12, y + 3, right - tx - 4, visible ? on ? Ui.TEXT : 0xFFD9CBEA : Ui.FAINT);
        if (ui.press(x, y, w, LAYER)) {
            if (l.header) doc.selectGroup(l.group);
            else if (ui.shift || ui.ctrl || !doc.isSelected(l.element) || doc.selected.size() == 1 || doc.group != null) doc.select(l.element, ui.shift || ui.ctrl);
            ui.hold("capas/mover");
        }
        if (ui.pressRight(x, y, w, LAYER)) {
            if (l.header) doc.selectGroup(l.group);
            else if (!doc.isSelected(l.element)) doc.select(l.element, false);
            menu((int) ui.mx, (int) ui.my);
        }
    }

    private void drop(List<Layer> layers, int at) {
        // Lo que queda justo encima en la lista se dibuja después
        JsonObject before = null;
        for (int i = at - 1; i >= 0 && before == null; i--) {
            Layer l = layers.get(i);
            JsonObject e = l.header ? doc.members(l.group).getFirst() : l.element;
            if (!doc.isSelected(e)) before = e;
        }
        doc.place(before);
    }

    boolean locked(JsonObject e) {
        Set<String> set = LOCKS.get(doc.id);
        return set != null && set.contains(Doc.id(e));
    }

    // ---- Lo que hacen los botones ----

    private void openAdd() {
        JsonObject zone = doc.group == null && doc.selected.size() == 1 && Json.string(doc.selected.getFirst(), "type", "").equals("scroll") ? doc.selected.getFirst() : null;
        open(new AddPopup(doc.container(), p -> {
            doc.paste(p.elements(), p.group(), 0, 0);
            JsonObject e = doc.selected.getFirst();
            if (zone != null && !Json.string(e, "type", "").equals("scroll")) intoZone(zone);
            String drag = Json.string(e, "drag_var", null);
            if (drag != null) {
                JsonObject own = Json.object(doc.gui, "vars");
                if (own == null) doc.gui.add("vars", own = new JsonObject());
                if (!own.has(drag)) own.addProperty(drag, "50");
            }
            if (p.elements().toString().contains("{bossbar") && doc.target().equals("hud") && !Json.strings(doc.gui, "hide_hud").contains("bossbar")) {
                List<String> hide = new ArrayList<>(Json.strings(doc.gui, "hide_hud"));
                hide.add("bossbar");
                doc.gui.add("hide_hud", Fields.strings(hide));
                notice(true, "Mientras salga esta gui se oculta la barra de jefe del juego. Se cambia en los ajustes de la gui.");
            }
            if (Json.string(e, "type", "").equals("image")) open(new TexturePopup(Json.string(e, "texture", null), t -> setTexture(List.of(e), "texture", t)));
        }));
    }

    /** Lo que se agrega con una zona elegida nace dentro de ella. */
    private void intoZone(JsonObject zone) {
        GuiElement z = canvas.built(zone);
        for (JsonObject t : canvas.targets()) {
            t.addProperty("scroll_in", Doc.id(zone));
            if (z == null || Json.has(t, "anchor")) continue;
            Doc.moveKey(t, "x", z.rx + z.rw / 2f - GuiView.anchorX("center", canvas.view.frameW), canvas.view.frameW);
            Doc.moveKey(t, "y", z.ry + z.rh / 2f - GuiView.anchorY("center", canvas.view.frameH), canvas.view.frameH);
        }
    }

    /** Mete en una zona lo que cae en ella y lo que sigue en la dirección en la que se mueve. */
    void fillZone(JsonObject zone) {
        Canvas.Box a = canvas.box(zone);
        if (a == null) return;
        boolean across = Json.string(zone, "direction", "vertical").equals("horizontal");
        doc.edit(null, () -> {
            for (JsonObject e : doc.elements()) {
                Canvas.Box b = canvas.box(e);
                if (e == zone || b == null || b.holds(a) || Json.string(e, "type", "").equals("scroll") || Json.has(e, "group")) continue;
                if (across ? b.cy() >= a.y1() && b.cy() <= a.y2() && b.x2() > a.x1() : b.cx() >= a.x1() && b.cx() <= a.x2() && b.y2() > a.y1()) e.addProperty("scroll_in", Doc.id(zone));
            }
            for (JsonObject g : EditorData.objects(Json.array(doc.gui, "groups"))) {
                Canvas.Box b = null;
                for (JsonObject m : doc.members(Json.string(g, "id", ""))) if (canvas.box(m) != null) b = canvas.box(m).with(b);
                if (b != null && !b.holds(a) && (across ? b.cy() >= a.y1() && b.cy() <= a.y2() && b.x2() > a.x1() : b.cx() >= a.x1() && b.cx() <= a.x2() && b.y2() > a.y1())) g.addProperty("scroll_in", Doc.id(zone));
            }
        });
    }

    void add(JsonObject e) { doc.paste(List.of(e), null, 0, 0); }

    void textureChosen(Fields f, String key, Identifier id) { setTexture(f.targets, key, id); }

    private void setTexture(List<JsonObject> targets, String key, Identifier id) {
        GuiTextures.Info info = GuiTextures.info(id);
        doc.edit(null, () -> {
            for (JsonObject t : targets) {
                boolean had = Json.has(t, "texture");
                t.addProperty(key, id.toString());
                if (!key.equals("texture")) continue;
                // La textura nueva mide otra cosa: se ve entera, y con su proporción si es una imagen suelta
                t.remove("texture_width");
                t.remove("texture_height");
                String type = Json.string(t, "type", "image");
                if (!type.equals("image") || !info.exists) continue;
                float w = info.frameWidth, h = info.frameHeight, k = Math.min(1f, 200f / Math.max(w, h));
                if (Json.string(t, "width", "").endsWith("%")) continue;
                float now = Math.max(Json.number(t, "width", 0), Json.number(t, "height", 0));
                if (now > 0 && (had || Math.max(w, h) < now)) k = now / Math.max(w, h);
                t.add("width", Doc.number(Math.round(w * k)));
                t.add("height", Doc.number(Math.round(h * k)));
            }
        });
    }

    /** Cambiar de dónde cuelga algo no debe moverlo de su sitio. */
    void corner(Fields f, String key, String value, String fallback) {
        doc.edit(null, () -> {
            for (JsonObject t : f.targets) {
                GuiElement e = canvas.built(t);
                String was = Json.string(t, key, fallback);
                if (e != null) {
                    if (key.equals("anchor")) {
                        Doc.moveKey(t, "x", GuiView.anchorX(was, canvas.view.frameW) - GuiView.anchorX(value, canvas.view.frameW), canvas.view.frameW);
                        Doc.moveKey(t, "y", GuiView.anchorY(was, canvas.view.frameH) - GuiView.anchorY(value, canvas.view.frameH), canvas.view.frameH);
                    } else {
                        var m = canvas.view.stillMatrix(e);
                        var d = m.transformDirection(new org.joml.Vector2f(GuiView.anchorX(value, e.rw) - GuiView.anchorX(was, e.rw), GuiView.anchorY(value, e.rh) - GuiView.anchorY(was, e.rh)));
                        canvas.move(t, d.x, d.y);
                    }
                }
                t.addProperty(key, value);
            }
        });
    }

    /** Los botones de alinear, al principio de las propiedades. */
    void align(Fields f) {
        Icon[] icons = {Icon.AL_LEFT, Icon.AL_CENTER, Icon.AL_RIGHT, Icon.AL_TOP, Icon.AL_MIDDLE, Icon.AL_BOTTOM};
        String[] names = {"A la izquierda", "Al centro, de lado a lado", "A la derecha", "Arriba", "Al centro, de arriba abajo", "Abajo"};
        List<JsonObject> targets = canvas.targets();
        boolean several = targets.size() > 1;
        int each = (f.w - 1) / 8;
        for (int i = 0; i < 6; i++)
            if (f.ui.button(icons[i], null, f.x + i * each, f.y, each - 1, 14, false, names[i] + (several ? ", entre ellos" : ""))) alignTo(i, targets);
        if (f.ui.button(Icon.MOVE, null, f.x + 6 * each, f.y, each - 1, 14, false, "Repartir con la misma distancia de lado a lado", targets.size() > 2)) spread(true, targets);
        if (f.ui.button(Icon.DOTS, null, f.x + 7 * each, f.y, each - 1, 14, false, "Repartir con la misma distancia de arriba abajo", targets.size() > 2)) spread(false, targets);
        f.y += 19;
    }

    private Canvas.Box box(JsonObject target) { return doc.group != null ? canvas.selection() : canvas.box(target); }

    private void alignTo(int side, List<JsonObject> targets) {
        Canvas.Box to = targets.size() > 1 ? canvas.selection() : canvas.frame();
        if (to == null) return;
        doc.edit(null, () -> {
            for (JsonObject t : targets) {
                Canvas.Box b = box(t);
                if (b == null) continue;
                float dx = switch (side) { case 0 -> to.x1() - b.x1(); case 1 -> to.cx() - b.cx(); case 2 -> to.x2() - b.x2(); default -> 0; };
                float dy = switch (side) { case 3 -> to.y1() - b.y1(); case 4 -> to.cy() - b.cy(); case 5 -> to.y2() - b.y2(); default -> 0; };
                canvas.move(t, dx, dy);
            }
        });
    }

    private void spread(boolean across, List<JsonObject> targets) {
        List<JsonObject> list = new ArrayList<>(targets);
        list.removeIf(t -> canvas.box(t) == null);
        list.sort((a, b) -> across ? Float.compare(canvas.box(a).cx(), canvas.box(b).cx()) : Float.compare(canvas.box(a).cy(), canvas.box(b).cy()));
        if (list.size() < 3) return;
        Canvas.Box first = canvas.box(list.getFirst()), last = canvas.box(list.getLast());
        float from = across ? first.cx() : first.cy(), step = ((across ? last.cx() : last.cy()) - from) / (list.size() - 1);
        doc.edit(null, () -> {
            for (int i = 1; i < list.size() - 1; i++) {
                Canvas.Box b = canvas.box(list.get(i));
                float by = from + step * i - (across ? b.cx() : b.cy());
                canvas.move(list.get(i), across ? by : 0, across ? 0 : by);
            }
        });
    }

    /** Un cuadro de slots pasa a ser tantos objetos como slots tiene. */
    void explode(JsonObject grid) {
        GuiElement e = canvas.built(grid);
        if (e == null) return;
        List<JsonObject> cells = new ArrayList<>();
        float ax = GuiView.anchorX(e.anchor, canvas.view.frameW), ay = GuiView.anchorY(e.anchor, canvas.view.frameH);
        for (int i = 0; i < e.columns * e.rows; i++) {
            JsonObject o = grid.deepCopy();
            o.addProperty("id", Doc.id(grid) + "_" + (i + 1));
            for (String k : new String[]{"columns", "rows", "gap_x", "gap_y", "pivot"}) o.remove(k);
            o.addProperty("first_slot", e.firstSlot + i);
            o.add("x", Doc.number(e.rx + i % e.columns * e.gapX + 9 - ax));
            o.add("y", Doc.number(e.ry + i / e.columns * e.gapY + 9 - ay));
            cells.add(o);
        }
        doc.edit(null, () -> doc.replace(grid, cells));
    }

    void rename(JsonObject e, String id, String typed) {
        if (renaming == e && !typed.equals(newId) || renaming != e && !typed.equals(id)) {
            renaming = e;
            newId = typed;
        }
        if (renaming != e) return;
        String clean = newId.trim().toLowerCase().replaceAll("[^a-z0-9_]+", "_");
        if (clean.equals(id)) {
            if (!ui.typing()) renaming = null;
            return;
        }
        boolean free = !clean.isEmpty();
        for (JsonObject x : doc.elements()) free &= x == e || !Doc.id(x).equals(clean);
        if (!ui.typing()) renaming = null;
        if (free && !clean.equals("_")) doc.edit("nombre", () -> {
            if (Json.string(e, "type", "").equals("scroll")) for (JsonObject m : doc.inside(id)) m.addProperty("scroll_in", clean);
            e.addProperty("id", clean);
        });
    }

    void renameGroup(String typed) {
        String clean = typed.trim().toLowerCase().replaceAll("[^a-z0-9_]+", "_"), was = doc.group;
        if (clean.isEmpty() || doc.groupJson(clean) != null) return;
        doc.edit("nombre", () -> {
            for (JsonObject m : doc.members(was)) m.addProperty("group", clean);
            doc.groupJson(was).addProperty("id", clean);
            doc.group = clean;
        });
    }

    void menu(int x, int y) {
        boolean any = !doc.selected.isEmpty();
        List<ListPopup.Option> o = new ArrayList<>();
        if (any) {
            o.add(new ListPopup.Option("copy", "Copiar", null, Icon.COPY));
            o.add(new ListPopup.Option("double", "Duplicar", null, Icon.PLUS));
            if (doc.group != null) o.add(new ListPopup.Option("split", "Separar el grupo", null, Icon.UNGROUP));
            else if (doc.selected.size() > 1) o.add(new ListPopup.Option("join", "Unir en uno solo", null, Icon.GROUP));
            o.add(new ListPopup.Option("front", "Traer al frente", null, Icon.UP));
            o.add(new ListPopup.Option("back", "Mandar al fondo", null, Icon.DOWN));
            o.add(new ListPopup.Option("center", "Centrar", null, Icon.AL_CENTER));
        }
        if (!clipboard.isEmpty()) o.add(new ListPopup.Option("paste", "Pegar", null, Icon.CHECK));
        if (any) o.add(new ListPopup.Option("delete", "Borrar", null, Icon.TRASH));
        if (o.isEmpty()) {
            openAdd();
            return;
        }
        open(ListPopup.one(x, y, 122, o, null, k -> {
            switch (k) {
                case "copy" -> copy();
                case "double" -> duplicate();
                case "split" -> doc.split();
                case "join" -> doc.join();
                case "front" -> doc.order(Integer.MAX_VALUE);
                case "back" -> doc.order(Integer.MIN_VALUE);
                case "center" -> { alignTo(1, canvas.targets()); alignTo(4, canvas.targets()); }
                case "paste" -> doc.paste(clipboard, clipboardGroup, 6, 6);
                default -> doc.delete();
            }
        }));
    }

    private void copy() {
        if (doc.selected.isEmpty()) return;
        List<JsonObject> list = new ArrayList<>();
        for (JsonObject e : doc.elements()) if (doc.isSelected(e)) list.add(e.deepCopy());
        clipboard = list;
        clipboardGroup = doc.group == null ? null : doc.groupJson(doc.group).deepCopy();
    }

    private void duplicate() {
        List<JsonObject> was = clipboard;
        JsonObject wasGroup = clipboardGroup;
        copy();
        doc.paste(clipboard, clipboardGroup, 6, 6);
        clipboard = was;
        clipboardGroup = wasGroup;
    }

    // ---- Datos de ejemplo ----

    /** Una lista sin datos no enseñaría nada: mientras se edita se le ponen filas de mentira. */
    private void samples() {
        if (sampled == doc.revision || ui.held != null) return;
        sampled = doc.revision;
        String text = doc.gui.toString();
        Map<String, String> own = ownVars();
        for (JsonObject e : doc.elements()) if (Json.string(e, "type", "").equals("ranking")) {
            String name = Preview.source(e);
            if (name == null || GuiVars.TEST.containsKey(name)) continue;
            String now = GuiVars.get(name, own);
            if (now == null || now.isBlank() || now.trim().equals("[]")) GuiVars.TEST.put(name, Preview.rows(e).toString());
        }
        // Las variables que el server aún no le mandó a este jugador, porque ninguna gui suya las usaba
        for (Matcher m = VARIABLE.matcher(text); m.find(); ) {
            String name = m.group(1);
            if (GuiVars.get(name, own) != null) continue;
            String value = EditorData.value(name);
            if (value != null) GuiVars.TEST.put(name, value);
        }
        if (text.contains("{bossbar_") && "no".equals(GuiVars.get("bossbar_hay", null)) && !GuiVars.TEST.containsKey("bossbar_hay")) {
            GuiVars.TEST.putAll(Preview.BOSS);
        }
    }

    private JsonArray entries(JsonObject ranking) {
        try {
            JsonElement e = JsonParser.parseString(GuiVars.fill(Json.string(ranking, "entries", "[]"), ownVars()));
            if (e.isJsonArray() && !e.getAsJsonArray().isEmpty()) return e.getAsJsonArray();
        } catch (RuntimeException ignored) {
            // No trae una lista de verdad: vale la de ejemplo
        }
        return Preview.rows(ranking);
    }

    void shuffle(JsonObject ranking) {
        String name = Preview.source(ranking);
        if (name == null) return;
        List<JsonElement> list = new ArrayList<>(entries(ranking).asList());
        Collections.shuffle(list);
        JsonArray a = new JsonArray();
        for (JsonElement e : list) {
            JsonObject o = e.deepCopy().getAsJsonObject();
            o.remove("puesto");
            o.remove("slot");
            a.add(o);
        }
        GuiVars.TEST.put(name, a.toString());
    }

    void openRow(JsonObject ranking) {
        JsonObject gui = new JsonObject(), vars = new JsonObject();
        gui.addProperty("target", "hud");
        gui.add("elements", ranking.has("row") ? ranking.get("row").deepCopy() : new JsonArray());
        vars.addProperty("puesto", "1");
        for (var e : entries(ranking).get(0).getAsJsonObject().entrySet()) if (e.getValue().isJsonPrimitive()) vars.add(e.getKey(), e.getValue());
        gui.add("vars", vars);
        Doc row = new Doc(doc.id + "/fila", "row", gui, null, null);
        row.commit = g -> doc.edit(null, () -> ranking.add("row", g.get("elements")));
        DesignScreen s = new DesignScreen(row, false, this);
        s.rowW = Math.max(8, Json.number(ranking, "row_width", 120));
        s.rowH = Math.max(8, Json.number(ranking, "row_height", 16));
        client.setScreen(s);
    }

    // ---- Guardar y salir ----

    private void save(Runnable then) {
        if (doc.row()) {
            doc.commit.accept(doc.gui);
            goBack();
            return;
        }
        JsonObject o = doc.created() ? doc.def.deepCopy() : new JsonObject();
        o.addProperty("id", doc.id);
        o.addProperty("kind", doc.kind);
        o.add("gui", doc.gui.deepCopy());
        if (fresh) o.addProperty("new", true);
        int at = doc.revision;
        EditorData.send("gui_save", o, ok -> {
            if (!ok) return;
            fresh = false;
            if (doc.revision == at) doc.dirty = false;
            if (then != null) then.run();
        });
    }

    @Override
    public void close() {
        if (canvas.play != null) canvas.play(false);
        else if (!doc.selected.isEmpty()) doc.select(null, false);
        else if (!doc.dirty) goBack();
        else if (doc.row()) open(new ConfirmPopup("Fila de la lista", "¿Dejar la fila como quedó?", "Sí", () -> save(null), "Descartar", this::goBack));
        else open(new ConfirmPopup("Hay cambios sin guardar", "Si sales ahora se pierde lo que cambiaste en \"" + doc.name() + "\".", "Guardar y salir", () -> save(this::goBack), "Salir sin guardar", this::goBack));
    }

    @Override
    boolean shortcut(KeyInput k) {
        int key = k.key();
        if (key == GLFW.GLFW_KEY_P && !k.hasCtrl() && !doc.row()) { play(); return true; }
        if (canvas.play != null) return false;
        if (k.hasCtrl()) {
            switch (key) {
                case GLFW.GLFW_KEY_Z -> { if (k.hasShift()) doc.redo(); else doc.undo(); }
                case GLFW.GLFW_KEY_Y -> doc.redo();
                case GLFW.GLFW_KEY_C -> copy();
                case GLFW.GLFW_KEY_X -> { copy(); doc.delete(); }
                case GLFW.GLFW_KEY_V -> doc.paste(clipboard, clipboardGroup, 6, 6);
                case GLFW.GLFW_KEY_D -> duplicate();
                case GLFW.GLFW_KEY_G -> { if (k.hasShift()) doc.split(); else if (doc.group == null) doc.join(); }
                case GLFW.GLFW_KEY_S -> save(null);
                case GLFW.GLFW_KEY_A -> { doc.select(null, false); for (JsonObject e : doc.elements()) if (!locked(e)) doc.select(e, true); }
                default -> { return false; }
            }
            return true;
        }
        int step = k.hasShift() ? 10 : 1;
        switch (key) {
            case GLFW.GLFW_KEY_DELETE, GLFW.GLFW_KEY_BACKSPACE -> doc.delete();
            case GLFW.GLFW_KEY_LEFT -> nudge(-step, 0);
            case GLFW.GLFW_KEY_RIGHT -> nudge(step, 0);
            case GLFW.GLFW_KEY_UP -> nudge(0, -step);
            case GLFW.GLFW_KEY_DOWN -> nudge(0, step);
            case GLFW.GLFW_KEY_PAGE_UP -> doc.order(k.hasShift() ? Integer.MAX_VALUE : 1);
            case GLFW.GLFW_KEY_PAGE_DOWN -> doc.order(k.hasShift() ? Integer.MIN_VALUE : -1);
            case GLFW.GLFW_KEY_G -> toggleGrid();
            case GLFW.GLFW_KEY_M -> toggleSnap();
            case GLFW.GLFW_KEY_F -> canvas.fit();
            case GLFW.GLFW_KEY_A -> openAdd();
            case GLFW.GLFW_KEY_TAB -> panels = !panels;
            default -> { return false; }
        }
        return true;
    }

    private void nudge(int dx, int dy) {
        if (doc.selected.isEmpty()) return;
        List<JsonObject> targets = canvas.moving();
        doc.edit("flechas", () -> { for (JsonObject t : targets) canvas.move(t, dx, dy); });
    }
}
