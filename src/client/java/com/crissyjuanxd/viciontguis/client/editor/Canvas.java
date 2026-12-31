package com.crissyjuanxd.viciontguis.client.editor;

import com.crissyjuanxd.viciontguis.client.gui.GuiActions;
import com.crissyjuanxd.viciontguis.client.gui.GuiElement;
import com.crissyjuanxd.viciontguis.client.gui.GuiView;
import com.crissyjuanxd.viciontguis.client.gui.engine.GuiGroup;
import com.crissyjuanxd.viciontguis.client.gui.engine.Json;
import com.google.gson.JsonObject;
import net.minecraft.client.gui.cursor.StandardCursors;
import net.minecraft.client.util.InputUtil;
import org.joml.Matrix3x2f;
import org.joml.Vector2f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** La pantalla de mentira del editor: enseña la gui como se verá y deja mover, estirar y girar lo que tiene. */
final class Canvas {
    private static final Set<String> SQUARE = Set.of("item", "head", "custom_slot"), FIXED = Set.of("slots", "ranking");
    private static final int GRAB = 4, SPIN = 15;

    /** Un recuadro en las medidas de la gui. */
    record Box(float x1, float y1, float x2, float y2) {
        float cx() { return (x1 + x2) / 2f; }
        float cy() { return (y1 + y2) / 2f; }
        Box with(Box b) { return b == null ? this : new Box(Math.min(x1, b.x1), Math.min(y1, b.y1), Math.max(x2, b.x2), Math.max(y2, b.y2)); }
        boolean holds(Box b) { return x1 <= b.x1 && y1 <= b.y1 && x2 >= b.x2 && y2 >= b.y2; }
        boolean touches(Box b) { return x1 <= b.x2 && x2 >= b.x1 && y1 <= b.y2 && y2 >= b.y1; }
    }

    private final DesignScreen screen;
    private final Doc doc;
    int x, y, w, h;
    /** La ventana que se imita: ancho, alto y escala de GUI. */
    int[] window;
    float zoom = 1f, panX, panY;
    private float k, left, top, sw, sh;
    GuiView view;
    /** Mientras se prueba, una copia que sí se anima y se puede usar. */
    GuiView play;
    private int revision = -1;
    private final Map<JsonObject, GuiElement> built = new IdentityHashMap<>();
    private final Map<JsonObject, JsonObject> source = new IdentityHashMap<>();

    // Lo que se está arrastrando
    private final Map<JsonObject, JsonObject> before = new IdentityHashMap<>();
    private Box startBox;
    private boolean moved;
    private JsonObject clicked;
    private int handle, drags;
    private Matrix3x2f startMatrix;
    private float startW, startH, startAngle;
    private final Vector2f startPivot = new Vector2f();
    private final List<Float> guidesX = new ArrayList<>(), guidesY = new ArrayList<>();
    private boolean panning;
    private float panFromX, panFromY;

    Canvas(DesignScreen screen, Doc doc) {
        this.screen = screen;
        this.doc = doc;
    }

    GuiElement built(JsonObject e) { return built.get(e); }

    // ---- Armar la vista ----

    private void rebuild(Ui ui) {
        if (view == null || revision != doc.revision) {
            revision = doc.revision;
            JsonObject json = doc.view();
            GuiView next = new GuiView(doc.id, json);
            next.editing = true;
            if (view != null) next.inherit(view);
            view = next;
            built.clear();
            source.clear();
            List<JsonObject> mine = doc.elements(), shown = EditorData.objects(Json.array(json, "elements"));
            for (int i = 0; i < mine.size() && i < shown.size(); i++) source.put(shown.get(i), mine.get(i));
            for (GuiElement e : view.elements) if (source.containsKey(e.json)) built.put(source.get(e.json), e);
        }
        size();
        place(view);
        view.calm = !Prefs.motion;
        view.refresh(ui.tr, ui.now, false);
        view.layout(ui.now);
    }

    private void size() {
        if (doc.row()) {
            sw = screen.rowW;
            sh = screen.rowH;
        } else {
            sw = window[0] / (float) window[2];
            sh = window[1] / (float) window[2];
        }
        float fit = Math.min((w - 12) / sw, (h - 22) / sh);
        if (doc.row()) fit = Math.min(5f, fit * 0.9f);
        k = fit * zoom;
        left = x + (w - sw * k) / 2f + panX;
        top = y + (h - 10 - sh * k) / 2f + panY;
    }

    private void place(GuiView v) {
        if (doc.row()) {
            v.factor = 1f;
            v.frameOn(sw, sh, null);
        } else v.frame(sw, sh, Backdrop.container(doc.gui, sw, sh));
    }

    // ---- Entre la pantalla y la gui ----

    private float uiX(float vx) { return left + (view.originX + vx * view.factor) * k; }

    private float uiY(float vy) { return top + (view.originY + vy * view.factor) * k; }

    private float viewX(float mx) { return ((mx - left) / k - view.originX) / view.factor; }

    private float viewY(float my) { return ((my - top) / k - view.originY) / view.factor; }

    private float unit() { return k * view.factor; }

    Box box(JsonObject e) {
        GuiElement g = built.get(e);
        return g == null ? null : box(view.stillMatrix(g), g.rx, g.ry, g.rw, g.rh);
    }

    private static Box box(Matrix3x2f m, float rx, float ry, float rw, float rh) {
        Box b = null;
        Vector2f v = new Vector2f();
        for (int i = 0; i < 4; i++) {
            m.transformPosition(rx + (i & 1) * rw, ry + (i >> 1) * rh, v);
            Box p = new Box(v.x, v.y, v.x, v.y);
            b = b == null ? p : b.with(p);
        }
        return b;
    }

    Box selection() {
        Box b = null;
        for (JsonObject e : doc.selected) {
            Box x = box(e);
            if (x != null) b = x.with(b);
        }
        return b;
    }

    /** Contra qué se centra algo: la pantalla del juego que hay debajo, o la ventana entera. */
    Box frame() {
        float[] c = doc.row() ? null : Backdrop.container(doc.gui, sw, sh);
        if (c == null) return new Box(0, 0, view.frameW, view.frameH);
        float x1 = (c[0] - view.originX) / view.factor, y1 = (c[1] - view.originY) / view.factor;
        return new Box(x1, y1, x1 + c[2] / view.factor, y1 + c[3] / view.factor);
    }

    /** Mueve un objeto en las medidas de la gui, aunque su grupo esté girado o agrandado. */
    void move(JsonObject target, double dx, double dy) {
        Vector2f d = new Vector2f((float) dx, (float) dy);
        GuiElement e = built.get(target);
        GuiGroup g = e == null ? null : view.group(e);
        if (g != null && (g.scale.value != 1f || g.rotation.value != 0f) && g.scale.value > 0.001f)
            new Matrix3x2f().rotate((float) Math.toRadians(g.rotation.value)).scale(g.scale.value).invert().transformDirection(d);
        Doc.moveKey(target, "x", d.x, view.frameW);
        Doc.moveKey(target, "y", d.y, view.frameH);
    }

    /** Lo que se mueve al arrastrar: el grupo entero o cada objeto elegido. */
    List<JsonObject> targets() {
        JsonObject g = doc.group == null ? null : doc.groupJson(doc.group);
        return g != null ? List.of(g) : List.copyOf(doc.selected);
    }

    /** Lo elegido y lo que va con ello: una zona que se desplaza se lleva lo que tiene dentro. */
    List<JsonObject> moving() {
        List<JsonObject> all = new ArrayList<>(targets());
        for (JsonObject z : List.copyOf(all)) if (Json.string(z, "type", "").equals("scroll")) for (JsonObject m : doc.inside(Doc.id(z))) if (!all.contains(m)) all.add(m);
        return all;
    }

    // ---- Dibujar y usar ----

    void draw(Ui ui) {
        rebuild(ui);
        ui.clip(x, y, w, h);
        backdrop(ui);
        var m = ui.c.getMatrices();
        m.pushMatrix();
        m.translate(left, top);
        m.scale(k, k);
        if (Prefs.vanilla && !doc.row()) Backdrop.draw(ui.c, doc.gui, (int) sw, (int) sh, Json.strings(doc.gui, "hide_hud"));
        int px = (int) Math.floor((ui.mx - left) / k), py = (int) Math.floor((ui.my - top) / k);
        if (play == null) view.render(ui.c, ui.tr, -1, -1, false);
        else {
            place(play);
            play.render(ui.c, ui.tr, px, py, ui.hover(x, y, w, h));
            float wheel = ui.wheel(x, y, w, h);
            if (wheel != 0 && !play.wheel(px, py, 0, wheel)) ui.scrolled(wheel);
        }
        m.popMatrix();
        zooming(ui);
        if (play != null) playing(ui, px, py);
        else {
            if (Prefs.grid) grid(ui);
            ui.c.createNewRootLayer();
            edit(ui);
            marks(ui);
        }
        ui.unclip();
    }

    private void backdrop(Ui ui) {
        int x1 = Math.round(left), y1 = Math.round(top), x2 = Math.round(left + sw * k), y2 = Math.round(top + sh * k);
        int out = 0xF20B0712;
        ui.c.fill(x, y, x + w, Math.max(y, y1), out);
        ui.c.fill(x, Math.min(y + h, y2), x + w, y + h, out);
        ui.c.fill(x, Math.max(y, y1), Math.max(x, x1), Math.min(y + h, y2), out);
        ui.c.fill(Math.min(x + w, x2), Math.max(y, y1), x + w, Math.min(y + h, y2), out);
        switch (Prefs.back) {
            case 1 -> ui.c.fill(x1, y1, x2, y2, 0xFF2A2433);
            case 2 -> {
                ui.c.fill(x1, y1, x2, y2, 0xFF3A3444);
                int s = 6, a = Math.max(x, x1), b = Math.max(y, y1);
                for (int i = (b - y1) / s; y1 + i * s < Math.min(y2, y + h); i++)
                    for (int j = (a - x1) / s; x1 + j * s < Math.min(x2, x + w); j++)
                        if ((i + j) % 2 == 0) ui.c.fill(x1 + j * s, y1 + i * s, Math.min(x2, x1 + j * s + s), Math.min(y2, y1 + i * s + s), 0xFF4B4457);
            }
            default -> { }
        }
        ui.c.drawStrokedRectangle(x1 - 1, y1 - 1, x2 - x1 + 2, y2 - y1 + 2, Ui.EDGE);
    }

    private void zooming(Ui ui) {
        float wheel = ui.wheel(x, y, w, h);
        if (wheel != 0) {
            float ax = (ui.mx - left) / k, ay = (ui.my - top) / k;
            zoom = Math.clamp(zoom * (float) Math.pow(1.18, wheel), 0.3f, 24f);
            size();
            panX += ui.mx - (left + ax * k);
            panY += ui.my - (top + ay * k);
            size();
        }
        boolean space = !ui.typing() && InputUtil.isKeyPressed(EditorScreen.mc().getWindow(), GLFW.GLFW_KEY_SPACE);
        if (ui.pressMiddle(x, y, w, h) || space && ui.press(x, y, w, h)) {
            panning = true;
            panFromX = ui.mx - panX;
            panFromY = ui.my - panY;
        }
        if (panning && !ui.downMiddle && !(space && ui.down)) panning = false;
        if (panning) {
            panX = ui.mx - panFromX;
            panY = ui.my - panFromY;
            ui.c.setCursor(StandardCursors.RESIZE_ALL);
        }
    }

    void fit() {
        zoom = 1f;
        panX = panY = 0f;
    }

    private void grid(Ui ui) {
        float step = Prefs.gridSize * unit();
        while (step < 5f) step *= 2f;
        float cx = uiX(GuiView.anchorX("center", view.frameW)), cy = uiY(GuiView.anchorY("center", view.frameH));
        int x1 = Math.max(x, Math.round(left)), y1 = Math.max(y, Math.round(top)), x2 = Math.min(x + w, Math.round(left + sw * k)), y2 = Math.min(y + h, Math.round(top + sh * k));
        for (int i = (int) Math.ceil((x1 - cx) / step); cx + i * step < x2; i++) ui.c.fill(Math.round(cx + i * step), y1, Math.round(cx + i * step) + 1, y2, i % 5 == 0 ? 0x3CC79BFF : 0x1EC79BFF);
        for (int i = (int) Math.ceil((y1 - cy) / step); cy + i * step < y2; i++) ui.c.fill(x1, Math.round(cy + i * step), x2, Math.round(cy + i * step) + 1, i % 5 == 0 ? 0x3CC79BFF : 0x1EC79BFF);
        if (!Prefs.centers) return;
        ui.c.fill(Math.round(cx), y1, Math.round(cx) + 1, y2, 0x90FF5FD2);
        ui.c.fill(x1, Math.round(cy), x2, Math.round(cy) + 1, 0x90FF5FD2);
    }

    // ---- Probar ----

    void play(boolean on) {
        play = null;
        if (!on) return;
        play = new GuiView(doc.id, doc.view());
        play.trial = s -> EditorScreen.notice(true, s);
    }

    private void playing(Ui ui, int px, int py) {
        if (ui.press(x, y, w, h) && play.usable()) {
            GuiElement e = play.buttonAt(px, py);
            if (e != null && !e.disabled) {
                GuiActions.click(play, e, 0, ui.shift);
                ui.hold("lienzo/probar");
            }
        }
        if (ui.pressRight(x, y, w, h) && play.usable()) {
            GuiElement e = play.buttonAt(px, py);
            if (e != null && !e.disabled) GuiActions.click(play, e, 1, ui.shift);
        }
        if (ui.holding("lienzo/probar")) {
            GuiActions.drag(play, (ui.mx - left) / k, (ui.my - top) / k);
            if (ui.released()) GuiActions.drop(play);
        }
        if (play.hovered != null && ui.hover(x, y, w, h)) {
            if (play.hovered.isButton) ui.c.setCursor(StandardCursors.POINTING_HAND);
            screen.playTooltip(play);
        }
    }

    // ---- Editar con el ratón ----

    private JsonObject at(float vx, float vy) {
        // Una zona que se desplaza se elige solo donde no hay nada más
        for (int pass = 0; pass < 3; pass++)
            for (int i = view.elements.size() - 1; i >= 0; i--) {
                GuiElement e = view.elements.get(i);
                JsonObject o = source.get(e.json);
                GuiGroup g = view.group(e);
                if (o == null || (e.scroll != null) != (pass == 2) || pass < 2 && e.front != (pass == 0) || !e.visible || g != null && !g.visible || screen.locked(o)) continue;
                if (view.contains(e, vx, vy)) return o;
                // Lo muy pequeño también se tiene que poder agarrar
                Box b = box(o);
                float extra = 2.5f / unit();
                if ((b.x2 - b.x1) * unit() < 6 || (b.y2 - b.y1) * unit() < 6)
                    if (vx >= b.x1 - extra && vx <= b.x2 + extra && vy >= b.y1 - extra && vy <= b.y2 + extra) return o;
            }
        return null;
    }

    /** Los puntos para estirar: 0 a 7 desde arriba a la izquierda en sentido del reloj, y el 8 gira. null si no se puede. */
    private float[][] handles() {
        JsonObject g = doc.group == null ? null : doc.groupJson(doc.group);
        if (g == null && doc.selected.size() != 1) return null;
        Matrix3x2f m;
        float rx, ry, rw, rh;
        boolean corners = true;
        if (g != null) {
            Box b = selection();
            if (b == null) return null;
            m = new Matrix3x2f();
            rx = b.x1; ry = b.y1; rw = b.x2 - b.x1; rh = b.y2 - b.y1;
        } else {
            JsonObject o = doc.selected.getFirst();
            GuiElement e = built.get(o);
            if (e == null || screen.locked(o)) return null;
            m = view.stillMatrix(e);
            rx = e.rx; ry = e.ry; rw = e.rw; rh = e.rh;
            corners = e.isText();
            if (FIXED.contains(e.type)) return new float[][]{null, null, null, null, null, null, null, null, spin(m, rx + rw / 2f, ry)};
        }
        float[][] out = new float[9][];
        float[] px = {0, 0.5f, 1, 1, 1, 0.5f, 0, 0}, py = {0, 0, 0, 0.5f, 1, 1, 1, 0.5f};
        Vector2f v = new Vector2f();
        for (int i = 0; i < 8; i++) {
            if (corners && i % 2 == 1) continue;
            m.transformPosition(rx + rw * px[i], ry + rh * py[i], v);
            out[i] = new float[]{uiX(v.x), uiY(v.y)};
        }
        out[8] = spin(m, rx + rw / 2f, ry);
        return out;
    }

    private float[] spin(Matrix3x2f m, float lx, float ly) {
        Vector2f v = new Vector2f(), up = new Vector2f(0, -1);
        m.transformPosition(lx, ly, v);
        m.transformDirection(up).normalize();
        return new float[]{uiX(v.x) + up.x * SPIN, uiY(v.y) + up.y * SPIN, uiX(v.x), uiY(v.y)};
    }

    private void edit(Ui ui) {
        guidesX.clear();
        guidesY.clear();
        if (panning) return;
        float vx = viewX(ui.mx), vy = viewY(ui.my);
        float[][] handles = handles();
        int over = -1;
        if (handles != null && ui.held == null && ui.hover(x, y, w, h))
            for (int i = 8; i >= 0; i--) if (handles[i] != null && Math.abs(ui.mx - handles[i][0]) <= GRAB && Math.abs(ui.my - handles[i][1]) <= GRAB) { over = i; break; }
        if (over >= 0) ui.c.setCursor(over == 8 ? StandardCursors.CROSSHAIR : over % 4 == 1 ? StandardCursors.RESIZE_NS : over % 4 == 3 ? StandardCursors.RESIZE_EW : StandardCursors.RESIZE_ALL);
        if (over >= 0 && ui.press(x, y, w, h)) {
            handle = over;
            begin(ui);
            ui.hold(over == 8 ? "lienzo/girar" : "lienzo/estirar");
        }
        JsonObject under = ui.held == null && ui.hover(x, y, w, h) ? at(vx, vy) : null;
        if (under != null && !doc.isSelected(under)) outline(ui, under, 0x80D9A6FF);
        boolean twice = ui.twice();
        if (ui.press(x, y, w, h)) {
            clicked = under;
            // Un panel de fondo no estorba: arrastrar encima marca lo de dentro, y con un clic se elige
            if (under == null || !doc.isSelected(under) && !twice && panel(under)) {
                if (!ui.shift) doc.select(null, false);
                ui.hold("lienzo/marco");
            } else {
                pick(under, ui.shift, twice);
                begin(ui);
                ui.hold("lienzo/mover");
            }
        }
        if (ui.pressRight(x, y, w, h)) {
            if (under != null && !doc.isSelected(under)) pick(under, false, false);
            screen.menu((int) ui.mx, (int) ui.my);
        }
        if (ui.holding("lienzo/mover")) dragging(ui);
        else if (ui.holding("lienzo/estirar")) resizing(ui);
        else if (ui.holding("lienzo/girar")) spinning(ui);
        else if (ui.holding("lienzo/marco")) {
            float x1 = Math.min(ui.heldX, ui.mx), y1 = Math.min(ui.heldY, ui.my), x2 = Math.max(ui.heldX, ui.mx), y2 = Math.max(ui.heldY, ui.my);
            if (x2 - x1 > 2 || y2 - y1 > 2) {
                ui.box((int) x1, (int) y1, (int) (x2 - x1) + 1, (int) (y2 - y1) + 1, 0x22B04DFF, Ui.ACCENT);
                if (ui.released()) {
                    Box area = new Box(viewX(x1), viewY(y1), viewX(x2), viewY(y2));
                    for (JsonObject e : doc.elements()) {
                        GuiElement g = built.get(e);
                        Box b = box(e);
                        if (b != null && g.visible && !screen.locked(e) && !doc.isSelected(e) && b.touches(area) && (!b.holds(area) || !panel(e))) doc.select(e, true);
                    }
                    whole();
                }
            } else if (ui.released() && clicked != null) pick(clicked, ui.shift, false);
        }
        if (under != null && ui.held == null && over < 0) ui.c.setCursor(StandardCursors.RESIZE_ALL);
    }

    /** Lo que hace de fondo de otros objetos. */
    private boolean panel(JsonObject e) {
        Box b = box(e);
        int inside = 0;
        if (b != null) for (JsonObject o : doc.elements()) {
            Box x = o == e ? null : box(o);
            if (x != null && b.holds(x) && ++inside > 1) return true;
        }
        return false;
    }

    /** Si lo marcado es justo un grupo entero, se elige como grupo. */
    private void whole() {
        if (doc.selected.isEmpty()) return;
        String g = Json.string(doc.selected.getFirst(), "group", null);
        if (g == null || doc.groupJson(g) == null) return;
        List<JsonObject> members = doc.members(g);
        if (members.size() != doc.selected.size()) return;
        for (JsonObject e : members) if (!doc.isSelected(e)) return;
        doc.selectGroup(g);
    }

    private void pick(JsonObject e, boolean more, boolean twice) {
        String g = Json.string(e, "group", null);
        if (g != null && doc.groupJson(g) == null) g = null;
        if (more) {
            doc.select(e, true);
            return;
        }
        if (g != null && twice) {
            doc.select(e, false);
            clicked = null;
            return;
        }
        if (doc.isSelected(e)) return;
        // Ya dentro de un grupo, los demás de ese grupo se eligen sueltos
        boolean inside = g != null && doc.group == null && !doc.selected.isEmpty() && g.equals(Json.string(doc.selected.getFirst(), "group", null));
        if (g != null && !inside) doc.selectGroup(g);
        else doc.select(e, false);
    }

    private void begin(Ui ui) {
        moved = false;
        drags++;
        before.clear();
        for (JsonObject t : moving()) before.put(t, t.deepCopy());
        startBox = selection();
        if (doc.group != null && doc.groupJson(doc.group) != null) {
            GuiGroup g = view.groups.get(doc.group);
            startMatrix = new Matrix3x2f();
            startPivot.set(startBox == null ? 0 : startBox.cx(), startBox == null ? 0 : startBox.cy());
            startAngle = g == null ? 0 : g.rotation.value;
        } else if (doc.selected.size() == 1) {
            GuiElement e = built.get(doc.selected.getFirst());
            if (e == null) return;
            startMatrix = view.stillMatrix(e);
            startMatrix.transformPosition(e.px, e.py, startPivot);
            startAngle = e.rotation.value;
            startW = e.rw;
            startH = e.rh;
        }
    }

    private void restore(JsonObject target, String... keys) {
        JsonObject b = before.get(target);
        for (String key : keys) Doc.put(target, key, b == null ? null : b.get(key));
    }

    private void change(Runnable r) { doc.edit("drag" + drags, r); }

    private boolean far(Ui ui) {
        moved |= Math.abs(ui.mx - ui.heldX) > 2 || Math.abs(ui.my - ui.heldY) > 2;
        return moved;
    }

    private void dragging(Ui ui) {
        if (!far(ui)) {
            // Un clic sin mover, con varios elegidos, deja solo ese
            if (ui.released() && clicked != null && !ui.shift && doc.group == null && doc.selected.size() > 1) doc.select(clicked, false);
            return;
        }
        ui.c.setCursor(StandardCursors.RESIZE_ALL);
        double dx = (ui.mx - ui.heldX) / unit(), dy = (ui.my - ui.heldY) / unit();
        if (ui.shift) { if (Math.abs(dx) > Math.abs(dy)) dy = 0; else dx = 0; }
        if (startBox != null) {
            Float sx = ui.ctrl || ui.shift && dx == 0 ? null : snap(true, dx, startBox.x1, startBox.cx(), startBox.x2), sy = ui.ctrl || ui.shift && dy == 0 ? null : snap(false, dy, startBox.y1, startBox.cy(), startBox.y2);
            dx = sx != null ? sx : Math.rint(dx);
            dy = sy != null ? sy : Math.rint(dy);
        }
        double fx = dx, fy = dy;
        change(() -> {
            for (JsonObject t : before.keySet()) {
                restore(t, "x", "y");
                move(t, fx, fy);
            }
        });
    }

    /** Busca una línea cerca de alguno de esos puntos ya movidos. Devuelve el movimiento que la toca, o null. */
    private Float snap(boolean across, double by, float... points) {
        List<Float> lines = new ArrayList<>();
        if (Prefs.snapObjects) {
            Box f = new Box(0, 0, view.frameW, view.frameH), g = frame();
            for (Box b : new Box[]{f, g}) lines.addAll(across ? List.of(b.x1, b.cx(), b.x2) : List.of(b.y1, b.cy(), b.y2));
            lines.add(across ? GuiView.anchorX("center", view.frameW) : GuiView.anchorY("center", view.frameH));
            for (JsonObject e : doc.elements()) {
                if (doc.isSelected(e)) continue;
                GuiElement ge = built.get(e);
                if (ge == null || !ge.visible) continue;
                Box b = box(e);
                lines.addAll(across ? List.of(b.x1, b.cx(), b.x2) : List.of(b.y1, b.cy(), b.y2));
            }
        }
        float near = 5f / unit(), best = near, line = 0;
        Float out = null;
        for (float l : lines) for (float p : points) {
            float gap = Math.abs(l - (float) (p + by));
            if (gap < best) { best = gap; out = l - p; line = l; }
        }
        if (out != null) {
            (across ? guidesX : guidesY).add(line);
            return out;
        }
        if (!Prefs.snapGrid) return null;
        float middle = across ? GuiView.anchorX("center", view.frameW) : GuiView.anchorY("center", view.frameH), least = Float.MAX_VALUE;
        for (float p : points) {
            float at = (float) (p + by), l = middle + Math.round((at - middle) / Prefs.gridSize) * Prefs.gridSize;
            if (Math.abs(l - at) < least) { least = Math.abs(l - at); out = l - p; }
        }
        return out;
    }

    private void resizing(Ui ui) {
        if (!far(ui)) return;
        float mx = viewX(ui.mx), my = viewY(ui.my);
        JsonObject target = targets().getFirst();
        GuiElement e = built.get(target);
        if (e == null || e.isText()) {
            float a = startPivot.distance(viewX(ui.heldX), viewY(ui.heldY)), b = startPivot.distance(mx, my);
            if (a < 0.5f) return;
            JsonObject was = before.get(target);
            double usual = e == null || e.type.equals("rich_text") ? 1 : 1.5, now = Json.number(was, "scale", (float) usual), next = Math.max(0.05, Math.round(now * b / a * 100) / 100d);
            change(() -> Doc.put(target, "scale", Doc.number(next)));
            return;
        }
        boolean l = handle == 0 || handle == 6 || handle == 7, r = handle >= 2 && handle <= 4, t = handle <= 2, d = handle >= 4 && handle <= 6;
        boolean straight = startAngle == 0f && startMatrix.m01 == 0f;
        if (straight && !ui.ctrl) {
            // El borde que se mueve también se pega a las líneas
            Float sx = l || r ? snap(true, 0, mx) : null, sy = t || d ? snap(false, 0, my) : null;
            if (sx != null) mx += sx;
            if (sy != null) my += sy;
        }
        Vector2f delta = new Vector2f(mx - viewX(ui.heldX), my - viewY(ui.heldY));
        new Matrix3x2f(startMatrix.m00, startMatrix.m01, startMatrix.m10, startMatrix.m11, 0, 0).invert().transformDirection(delta);
        float nw = Math.max(1f, Math.round(startW + (r ? delta.x : l ? -delta.x : 0))), nh = Math.max(1f, Math.round(startH + (d ? delta.y : t ? -delta.y : 0)));
        if (ui.shift || SQUARE.contains(e.type)) {
            float kw = nw / Math.max(1f, startW), kh = nh / Math.max(1f, startH), same = !(l || r) ? kh : !(t || d) ? kw : Math.abs(kw - 1) > Math.abs(kh - 1) ? kw : kh;
            nw = Math.max(1f, Math.round(startW * same));
            nh = Math.max(1f, Math.round(startH * same));
        }
        float fw = nw, fh = nh;
        // El borde contrario se queda en su sitio
        float ox = GuiView.anchorX(e.pivot, fw) - GuiView.anchorX(e.pivot, startW) - (l ? fw - startW : 0), oy = GuiView.anchorY(e.pivot, fh) - GuiView.anchorY(e.pivot, startH) - (t ? fh - startH : 0);
        Vector2f shift = new Vector2f(ox, oy);
        startMatrix.transformDirection(shift);
        change(() -> {
            restore(target, "x", "y", "width", "height", "texture_width", "texture_height", "fill_x", "fill_y", "fill_width", "fill_height");
            size(target, "width", startW, fw, view.frameW);
            size(target, "height", startH, fh, view.frameH);
            grow(target, fw / Math.max(1f, startW), "texture_width", "fill_x", "fill_width");
            grow(target, fh / Math.max(1f, startH), "texture_height", "fill_y", "fill_height");
            move(target, shift.x, shift.y);
        });
    }

    private static void size(JsonObject o, String key, float was, float now, float whole) {
        if (was == now) return;
        if (Json.string(o, key, "").endsWith("%")) Doc.moveKey(o, key, now - was, whole);
        else Doc.put(o, key, Doc.number(now));
    }

    // Lo que se mide junto con el tamaño crece igual, para que la textura se estire y no se recorte
    private static void grow(JsonObject o, float by, String... keys) {
        if (by != 1f) for (String key : keys) if (Json.has(o, key) && Json.number(o, key, 0) != 0) Doc.put(o, key, Doc.number(Math.round(Json.number(o, key, 0) * by)));
    }

    private void spinning(Ui ui) {
        if (!far(ui)) return;
        double from = Math.atan2(viewY(ui.heldY) - startPivot.y, viewX(ui.heldX) - startPivot.x), to = Math.atan2(viewY(ui.my) - startPivot.y, viewX(ui.mx) - startPivot.x);
        double angle = startAngle + Math.toDegrees(to - from), step = ui.shift ? 15 : 1;
        angle = Math.round(angle / step) * step;
        if (!ui.shift && !ui.ctrl) for (int q = -360; q <= 360; q += 90) if (Math.abs(angle - q) <= 3) angle = q;
        angle = ((angle + 180) % 360 + 360) % 360 - 180;
        double end = angle;
        JsonObject target = targets().getFirst();
        change(() -> Doc.put(target, "rotation", end == 0 && doc.base == null ? null : Doc.number(end)));
    }

    // ---- Marcas ----

    private void outline(Ui ui, JsonObject o, int color) {
        GuiElement e = built.get(o);
        if (e == null) return;
        Matrix3x2f m = view.stillMatrix(e);
        if (m.m01 == 0f && m.m00 > 0f) {
            Box b = box(o);
            rect(ui, b, color);
            return;
        }
        float[][] p = new float[4][];
        Vector2f v = new Vector2f();
        for (int i = 0; i < 4; i++) {
            m.transformPosition(e.rx + (i == 1 || i == 2 ? e.rw : 0), e.ry + (i >= 2 ? e.rh : 0), v);
            p[i] = new float[]{uiX(v.x), uiY(v.y)};
        }
        for (int i = 0; i < 4; i++) line(ui, p[i][0], p[i][1], p[(i + 1) % 4][0], p[(i + 1) % 4][1], color);
    }

    private void rect(Ui ui, Box b, int color) {
        int x1 = Math.round(uiX(b.x1)), y1 = Math.round(uiY(b.y1)), x2 = Math.round(uiX(b.x2)), y2 = Math.round(uiY(b.y2));
        ui.c.drawStrokedRectangle(x1 - 1, y1 - 1, Math.max(3, x2 - x1 + 2), Math.max(3, y2 - y1 + 2), color);
    }

    private static void line(Ui ui, float x1, float y1, float x2, float y2, int color) {
        var m = ui.c.getMatrices();
        m.pushMatrix();
        m.translate(x1, y1);
        m.rotate((float) Math.atan2(y2 - y1, x2 - x1));
        ui.c.fill(0, 0, Math.max(1, Math.round((float) Math.hypot(x2 - x1, y2 - y1))), 1, color);
        m.popMatrix();
    }

    private void marks(Ui ui) {
        // Se vuelve a armar por si esto acaba de cambiar: las marcas van siempre pegadas al objeto
        rebuild(ui);
        for (float g : guidesX) ui.c.fill(Math.round(uiX(g)), y, Math.round(uiX(g)) + 1, y + h, 0xFF4DE8FF);
        for (float g : guidesY) ui.c.fill(x, Math.round(uiY(g)), x + w, Math.round(uiY(g)) + 1, 0xFF4DE8FF);
        for (JsonObject e : doc.selected) outline(ui, e, doc.group == null ? 0xFFD07BFF : 0x90D07BFF);
        Box all = selection();
        if (all == null) return;
        if (doc.group != null || doc.selected.size() > 1) rect(ui, all, 0xFFD07BFF);
        float[][] handles = handles();
        if (handles != null && !ui.holding("lienzo/mover")) for (int i = 0; i < 9; i++) {
            if (handles[i] == null) continue;
            int hx = Math.round(handles[i][0]), hy = Math.round(handles[i][1]);
            if (i == 8) line(ui, handles[i][2], handles[i][3], handles[i][0], handles[i][1], 0xFFD07BFF);
            ui.c.fill(hx - 2, hy - 2, hx + 3, hy + 3, 0xFF2A1145);
            ui.c.fill(hx - 1, hy - 1, hx + 2, hy + 2, i == 8 ? 0xFFFF7FD8 : 0xFFFFFFFF);
        }
    }

    /** Lo que se lee abajo: dónde está y cuánto mide lo elegido. */
    String status() {
        Box b = selection();
        if (b == null) return doc.row() ? "Fila de " + num(sw) + " x " + num(sh) : "Ventana de " + window[0] + " x " + window[1] + ", escala " + window[2];
        float cx = GuiView.anchorX("center", view.frameW), cy = GuiView.anchorY("center", view.frameH);
        return "Centro " + num(b.cx() - cx) + ", " + num(b.cy() - cy) + "   Mide " + num(b.x2 - b.x1) + " x " + num(b.y2 - b.y1);
    }

    private static String num(float f) { return Doc.number(Math.round(f * 10) / 10d).getAsString(); }
}
