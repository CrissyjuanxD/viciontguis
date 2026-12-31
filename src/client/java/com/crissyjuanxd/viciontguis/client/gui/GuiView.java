package com.crissyjuanxd.viciontguis.client.gui;

import com.crissyjuanxd.viciontguis.client.ViciontGuisClient;
import com.crissyjuanxd.viciontguis.client.gui.engine.Anim;
import com.crissyjuanxd.viciontguis.client.gui.engine.Colors;
import com.crissyjuanxd.viciontguis.client.gui.engine.Easing;
import com.crissyjuanxd.viciontguis.client.gui.engine.Expr;
import com.crissyjuanxd.viciontguis.client.gui.engine.GuiGroup;
import com.crissyjuanxd.viciontguis.client.gui.engine.GuiItems;
import com.crissyjuanxd.viciontguis.client.gui.engine.GuiTextures;
import com.crissyjuanxd.viciontguis.client.gui.engine.GuiVars;
import com.crissyjuanxd.viciontguis.client.gui.engine.Json;
import com.crissyjuanxd.viciontguis.client.gui.engine.Pose;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.Window;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.sound.SoundEvent;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.joml.Matrix3x2f;
import org.joml.Vector2f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Una gui lista para dibujarse, sea pantalla, HUD, encima de otra pantalla o dentro del editor.
 * Todas pasan por aquí, así se ven y se animan igual en cualquier sitio.
 */
public final class GuiView {
    /** Cómo se adapta al tamaño de la ventana. */
    public enum ScaleMode {
        GAME("game", "Como el juego", "Sigue la escala de GUI de cada jugador"),
        FIXED("fixed", "Igual en toda pantalla", "Ocupa siempre la misma parte de la ventana"),
        FIT("fit", "Que siempre quepa", "Como la anterior, pero se achica si la ventana es angosta"),
        PIXEL("pixel", "Píxeles exactos", "Cada punto de la textura son siempre los mismos píxeles");

        public final String key, label, about;
        ScaleMode(String key, String label, String about) { this.key = key; this.label = label; this.about = about; }

        public static ScaleMode of(String key, ScaleMode fallback) {
            for (ScaleMode m : values()) if (m.key.equalsIgnoreCase(key)) return m;
            return fallback;
        }
    }

    private static final float BASE_MENU_SCALE = 3.2f;
    private static final int REFRESH_MS = 100;
    private static final int GHOSTS_MAX = 64;
    private static final float HIDDEN_ALPHA = 0.35f, STACK_GAP = 4f;
    /** Lo que se pasa del borde algo que sale de la pantalla. */
    private static final float EDGE_MARGIN = 50f;
    private static long lastHoverSound;

    public final String id, target;
    public final JsonObject json;
    public final List<GuiElement> elements;
    public final Map<String, GuiGroup> groups = new LinkedHashMap<>();
    /** Variables propias de esta gui: las que trae y las que cambian sus botones. */
    public final Map<String, String> vars = new HashMap<>();
    public final GuiBackground background;
    public final ScaleMode scaleMode;
    public final String relative;
    public final float x, y, scale, opacity;
    public final int dim, stagger;
    public final boolean blur;
    public final Anim enter, exit;
    public final String openSound, closeSound;
    private final float openPitch, openVolume, closePitch, closeVolume;
    private final Expr showIf;
    private final List<GuiElement> ghosts = new ArrayList<>();
    /** Las zonas que se desplazan, por su id. */
    private final Map<String, GuiElement> zones = new HashMap<>();
    public final GuiForm form;

    /** En el editor todo se ve quieto y entero, también lo que en el juego estaría oculto por su condición. */
    public boolean editing;
    /** Sin las animaciones de los objetos, para colocarlos con calma. */
    public boolean calm;
    /** En las muestras del editor, lo que se sale de una zona que se desplaza no se enseña. */
    public boolean cut;

    /** Al probarla en el editor nada sale de aquí: se le cuenta a esto lo que habría hecho cada botón. */
    public Consumer<String> trial;

    public boolean shown = true;
    public long openedAt, closingAt;
    /** Los segundos que dura puesta, 0 si no se quita sola, y cuándo le toca irse. */
    private final float seconds;
    public long endsAt;
    /** Cambian cuando el plugin quiere que vuelva a salir desde el principio, o solo que cuente el tiempo de nuevo. */
    private final int run, timer;
    /** Las que tienen el mismo nombre aquí se ponen una debajo de otra en vez de taparse. */
    public final String stack;
    float stackTarget, stackHeight;
    private float stackNow = Float.NaN;
    private long stackAt;
    private long refreshedAt, hiddenAt;

    // Dónde cae en la pantalla: esquina, escala y medidas de su zona
    public float originX, originY, factor = 1f, frameW, frameH;
    private float screenW, screenH;
    public GuiElement hovered;
    private final Pose pose = new Pose();
    private final GuiElementRenderer.Brush brush = new GuiElementRenderer.Brush();

    public GuiView(String id, JsonObject json) {
        this.id = id;
        this.json = json;
        target = Json.string(json, "target", "screen");
        boolean screen = target.equals("screen") || target.equals("container");
        elements = GuiElementFactory.elements(Json.array(json, "elements"));
        for (GuiElement e : elements) if (e.scroll != null) zones.put(e.id, e);
        if (Json.array(json, "groups") != null)
            for (JsonElement g : Json.array(json, "groups")) if (g.isJsonObject()) { GuiGroup x = new GuiGroup(g.getAsJsonObject()); groups.put(x.id, x); }
        JsonObject own = Json.object(json, "vars");
        if (own != null) for (var e : own.entrySet()) if (e.getValue().isJsonPrimitive()) vars.put(e.getKey(), e.getValue().getAsString());

        JsonObject bg = Json.object(json, "background");
        Identifier texture = bg == null ? null : Identifier.tryParse(Json.string(bg, "texture", ""));
        if (texture != null && !texture.getPath().isEmpty()) {
            int w = Json.integer(bg, "width", 0), h = Json.integer(bg, "height", 0);
            background = new GuiBackground(texture, w, h, Json.integer(bg, "texture_width", w), Json.integer(bg, "texture_height", h));
        } else background = null;

        // Sin decir nada, cada tipo queda como siempre: las pantallas fijas, el HUD y el inventario según el juego
        ScaleMode usual = screen || Json.flag(json, "fixed_scale", false) ? ScaleMode.FIXED : ScaleMode.GAME;
        scaleMode = ScaleMode.of(Json.string(json, "scale_mode", null), usual);
        relative = Json.string(json, "relative", target.equals("inventory") || target.equals("over") ? "center" : "screen");
        x = Json.number(json, "x", 0f);
        y = Json.number(json, "y", 0f);
        scale = Math.clamp(Json.number(json, "scale", 1f), 0.05f, 20f);
        opacity = Math.clamp(Json.number(json, "opacity", 1f), 0f, 1f);
        dim = Colors.parse(Json.string(json, "dim", null), screen ? 0x99000000 : 0);
        blur = Json.flag(json, "blur", !target.equals("container"));
        stagger = Json.integer(json, "stagger", 0);
        Anim zoom = Anim.of("zoom", Anim.DEFAULT_ENTER_MS, null);
        enter = json.has("enter") ? Anim.parse(json.get("enter"), Anim.DEFAULT_ENTER_MS) : screen ? zoom : null;
        exit = json.has("exit") ? Anim.parse(json.get("exit"), Anim.DEFAULT_ENTER_MS) : screen ? zoom : null;
        showIf = Expr.parse(Json.string(json, "show_if", null));
        openSound = Json.string(json, "open_sound", null);
        openPitch = Json.number(json, "open_pitch", 1f);
        openVolume = Json.number(json, "open_volume", 1f);
        closeSound = Json.string(json, "close_sound", null);
        closePitch = Json.number(json, "close_pitch", 1f);
        closeVolume = Json.number(json, "close_volume", 1f);
        form = new GuiForm(() -> sound("minecraft:block.note_block.hat", 2f, 0.8f));
        form.load(json);
        openedAt = Util.getMeasuringTimeMs();
        seconds = Math.max(0f, Json.number(json, "seconds", 0f));
        run = Json.integer(json, "run", 0);
        timer = Json.integer(json, "timer", 0);
        endsAt = end();
        String pile = Json.string(json, "stack", null);
        stack = pile == null || pile.isBlank() ? null : pile.trim();
    }

    private long end() { return seconds > 0f ? Util.getMeasuringTimeMs() + (long) (seconds * 1000f) : 0L; }

    /** Ya le toca irse, contando lo que tarda su animación de salida. */
    public boolean over(long now) { return endsAt > 0 && now >= endsAt - exitTime(); }

    /** El plugin la mandó otra vez como nueva, no como un cambio de la que ya estaba. */
    public boolean restarts(GuiView old) { return run != old.run; }

    /** Sigue desde donde iba la versión anterior de esta misma gui, para que nada salte. */
    public void inherit(GuiView old) {
        openedAt = old.openedAt;
        if (seconds == old.seconds && timer == old.timer) endsAt = old.endsAt;
        stackNow = old.stackNow;
        stackAt = old.stackAt;
        shown = old.shown;
        hiddenAt = old.hiddenAt;
        // Lo que cambió un botón se conserva, salvo que el plugin haya mandado otro valor
        JsonObject oldVars = Json.object(old.json, "vars"), newVars = Json.object(json, "vars");
        for (var e : old.vars.entrySet()) {
            String was = Json.string(oldVars, e.getKey(), null);
            if (java.util.Objects.equals(was, Json.string(newVars, e.getKey(), null))) vars.put(e.getKey(), e.getValue());
        }
        Map<String, GuiElement> before = new HashMap<>();
        for (GuiElement g : old.ghosts) before.put(g.id, g);
        for (GuiElement e : old.elements) before.put(e.id, e);
        for (GuiElement e : elements) {
            GuiElement b = before.remove(e.id);
            if (b != null) e.inheritStateFrom(b);
        }
        long now = Util.getMeasuringTimeMs();
        for (GuiElement b : before.values()) {
            if (editing || b.exit == null || !b.alive(now) || ghosts.size() >= GHOSTS_MAX) continue;
            b.gone = true;
            ghosts.add(b);
        }
        for (GuiGroup g : groups.values()) {
            GuiGroup b = old.groups.get(g.id);
            if (b != null) g.inherit(b);
        }
        form.adopt(old.form, json);
    }

    // ---- Tamaño y sitio ----

    /** El tamaño "igual en toda pantalla": a 1080p cada unidad son 3.2 píxeles. */
    public static float fixedScale(Window window) {
        return BASE_MENU_SCALE * windowHeight(window) / 1080f / windowScale(window);
    }

    /** La ventana que imita el editor: ancho y alto en píxeles y escala de GUI. null es la de verdad. */
    public static int[] simulated;

    private static float windowWidth(Window w) { return simulated == null ? w.getFramebufferWidth() : simulated[0]; }

    private static float windowHeight(Window w) { return simulated == null ? w.getFramebufferHeight() : simulated[1]; }

    private static float windowScale(Window w) { return simulated == null ? w.getScaleFactor() : simulated[2]; }

    public static float factor(ScaleMode mode, Window window) {
        return switch (mode) {
            case GAME -> 1f;
            case FIXED -> fixedScale(window);
            case FIT -> Math.min(fixedScale(window), BASE_MENU_SCALE * windowWidth(window) / 1920f / windowScale(window));
            case PIXEL -> 3f / windowScale(window);
        };
    }

    /** container: x, y, ancho y alto de la pantalla del juego que hay debajo, o null. */
    public void frame(float screenW, float screenH, float[] container) {
        factor = Math.max(0.01f, factor(scaleMode, MinecraftClient.getInstance().getWindow()) * scale);
        frameOn(screenW, screenH, container);
    }

    public void frameOn(float screenW, float screenH, float[] container) {
        this.screenW = screenW;
        this.screenH = screenH;
        if (container != null && relative.equals("container")) {
            frameW = container[2] / factor;
            frameH = container[3] / factor;
            originX = container[0];
            originY = container[1];
        } else {
            frameW = (int) (screenW / factor);
            frameH = (int) (screenH / factor);
            originX = screenW / 2f - frameW / 2f * factor;
            originY = screenH / 2f - frameH / 2f * factor;
            if (container != null && relative.equals("center")) {
                originX += container[0] + (int) container[2] / 2 - (int) screenW / 2;
                originY += container[1] + (int) container[3] / 2 - (int) screenH / 2;
            }
        }
        originX += x * factor;
        originY += y * factor;
    }

    public static float anchorX(String anchor, float w) {
        return switch (anchor) {
            case "top_left", "bottom_left", "left" -> 0f;
            case "top_right", "bottom_right", "right" -> w;
            default -> (float) Math.floor(w / 2f);
        };
    }

    public static float anchorY(String anchor, float h) {
        return switch (anchor) {
            case "top_left", "top_right", "top_center" -> 0f;
            case "bottom_left", "bottom_right", "bottom_center" -> h;
            default -> (float) Math.floor(h / 2f);
        };
    }

    /** Calcula el recuadro de un objeto dentro de una zona de w por h. */
    static void place(GuiElement e, float w, float h, long now) {
        e.updatePosition(e.x.in(w), e.y.in(h), now);
        e.px = anchorX(e.anchor, w) + e.shownX;
        e.py = anchorY(e.anchor, h) + e.shownY;
        if (e.isText()) {
            e.rw = e.linesWidth * e.textScale;
            e.rh = Math.max(1, e.lines.size()) * e.lineHeight * e.textScale;
            e.rx = e.px - ("right".equalsIgnoreCase(e.textAlign) ? e.rw : "left".equalsIgnoreCase(e.textAlign) ? 0f : e.rw / 2f);
            e.ry = e.py;
            return;
        }
        if (e.ranking != null) {
            e.rw = e.ranking.spanX();
            e.rh = e.ranking.spanY();
            e.rx = e.px - (float) Math.floor(e.ranking.rowWidth / 2f);
            e.ry = e.py - (float) Math.floor(e.ranking.rowHeight / 2f);
            if (e.ranking.backwards()) {
                e.rx -= e.rw - e.ranking.rowWidth;
                e.ry -= e.rh - e.ranking.rowHeight;
            }
            return;
        }
        e.rw = e.width.in(w);
        e.rh = e.height.in(h);
        if (e.box != null) {
            // Sin medidas propias, un cartel es tan grande como su texto
            if (e.rw <= 0f) e.rw = e.box.width + 2 * e.padX;
            if (e.rh <= 0f) e.rh = e.box.height + 2 * e.padY;
        }
        if (e.type.equals("slots")) {
            e.rw = (e.columns - 1) * e.gapX + 18f;
            e.rh = (e.rows - 1) * e.gapY + 18f;
        } else if (e.rw == 0f && e.rh == 0f) {
            // Sin tamaño: el normal de un item o de una ranura
            if (e.type.equals("item") || e.type.equals("head")) e.rw = e.rh = 16f;
            else if (e.type.equals("custom_slot")) e.rw = e.rh = 18f;
        }
        e.rx = e.px - pivotX(e.pivot, e.rw);
        e.ry = e.py - pivotY(e.pivot, e.rh);
    }

    private static float pivotX(String pivot, float w) { return anchorX(pivot, w); }

    private static float pivotY(String pivot, float h) { return anchorY(pivot, h); }

    /** El cambio de tamaño propio de un objeto que no sigue la escala de su gui. */
    private float ownFactor(GuiElement e) {
        if (e.scaleMode == null) return 1f;
        return factor(ScaleMode.of(e.scaleMode, scaleMode), MinecraftClient.getInstance().getWindow()) / factor;
    }

    private void still(GuiElement e, Matrix3x2f m) {
        float s = Math.max(0f, e.scale.value) * ownFactor(e);
        if (s == 1f && e.rotation.value == 0f) return;
        m.translate(e.px, e.py);
        if (e.rotation.value != 0f) m.rotate((float) Math.toRadians(e.rotation.value));
        if (s != 1f) m.scale(s, s);
        m.translate(-e.px, -e.py);
    }

    private void still(GuiGroup g, Matrix3x2f m) {
        float cx = g.centerX(), cy = g.centerY();
        m.translate(cx + g.offsetX(), cy + g.offsetY());
        if (g.rotation.value != 0f) m.rotate((float) Math.toRadians(g.rotation.value));
        if (g.scale.value != 1f) m.scale(Math.max(0f, g.scale.value), Math.max(0f, g.scale.value));
        m.translate(-cx, -cy);
    }

    /** La matriz de un objeto quieto, sin sus animaciones, de sus medidas a las de la zona. */
    public Matrix3x2f stillMatrix(GuiElement e) {
        Matrix3x2f m = new Matrix3x2f();
        scrolled(zone(e), m);
        GuiGroup g = group(e);
        if (g != null) still(g, m);
        still(e, m);
        return m;
    }

    // ---- Zonas que se desplazan ----

    /** La zona en la que va metido un objeto, él solo o con su grupo. */
    public GuiElement zone(GuiElement e) {
        if (zones.isEmpty() || e.scroll != null) return null;
        GuiGroup g = e.scrollIn == null ? group(e) : null;
        String in = g == null ? e.scrollIn : g.scrollIn;
        return in == null ? null : zones.get(in);
    }

    // En el editor lo de dentro se queda en su sitio, para poder colocarlo todo a la vista
    private void scrolled(GuiElement zone, Matrix3x2f m) {
        if (zone == null || editing) return;
        float by = -zone.scroll.offset();
        m.translate(zone.scroll.across ? by : 0f, zone.scroll.across ? 0f : by);
    }

    private void measureZones(long now) {
        for (GuiElement z : zones.values()) z.scroll.area = corners(z);
        for (GuiElement z : zones.values()) {
            float far = -Float.MAX_VALUE, moved = editing ? 0f : z.scroll.offset();
            for (GuiElement e : elements) {
                if (zone(e) != z || !e.shown || !e.visible || group(e) != null && !group(e).shown) continue;
                far = Math.max(far, corners(e)[z.scroll.across ? 2 : 3] + moved);
            }
            z.scroll.update(far, now);
        }
    }

    /** Si un recuadro cabe entero en lo que se ve de la zona de e. Los slots a medias no se enseñan. */
    public boolean fits(GuiElement e, float x, float y, float w, float h) {
        GuiElement z = zone(e);
        return z == null || editing || z.shown && x >= z.scroll.area[0] - 1f && y >= z.scroll.area[1] - 1f && x + w <= z.scroll.area[2] + 1f && y + h <= z.scroll.area[3] + 1f;
    }

    private GuiElement zoneAt(float vx, float vy) {
        for (int i = elements.size() - 1; i >= 0; i--) {
            GuiElement z = elements.get(i);
            if (z.scroll != null && z.shown && (z.scroll.holds(vx, vy) || z.scroll.onBar(vx, vy))) return z;
        }
        return null;
    }

    /** La rueda. En una pantalla con una sola zona vale en cualquier sitio, como en una página. */
    public boolean wheel(double screenX, double screenY, double sideways, double upDown) {
        if (zones.isEmpty() || !usable()) return false;
        GuiElement z = zoneAt(toViewX(screenX), toViewY(screenY));
        if (z == null) z = onlyZone();
        return z != null && z.scroll.wheel(sideways, upDown);
    }

    private GuiElement onlyZone() {
        GuiElement z = zones.size() == 1 && target.equals("screen") ? zones.values().iterator().next() : null;
        return z != null && z.shown ? z : null;
    }

    /** Flechas, Re Pág, Av Pág, Inicio y Fin. */
    public boolean scrollKey(int key) {
        GuiElement z = usable() ? onlyZone() : null;
        if (z == null || !z.scroll.needed()) return false;
        switch (key) {
            case GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_LEFT -> z.scroll.wheel(1, 1);
            case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_RIGHT -> z.scroll.wheel(-1, -1);
            case GLFW.GLFW_KEY_PAGE_UP -> z.scroll.move(-z.scroll.page() * 0.9f);
            case GLFW.GLFW_KEY_PAGE_DOWN -> z.scroll.move(z.scroll.page() * 0.9f);
            case GLFW.GLFW_KEY_HOME -> z.scroll.move(-Float.MAX_VALUE);
            case GLFW.GLFW_KEY_END -> z.scroll.move(Float.MAX_VALUE);
            default -> { return false; }
        }
        return true;
    }

    public GuiGroup group(GuiElement e) {
        return e.group == null ? null : groups.get(e.group);
    }

    public float toViewX(double screenX) { return (float) ((screenX - originX) / factor); }

    public float toViewY(double screenY) { return (float) ((screenY - originY) / factor); }

    /** vx, vy: punto en las medidas de la zona. */
    public boolean contains(GuiElement e, float vx, float vy) {
        GuiElement z = editing ? null : zone(e);
        if (z != null && (!z.shown || !z.scroll.holds(vx, vy))) return false;
        Vector2f p = new Vector2f(vx, vy);
        Matrix3x2f m = stillMatrix(e);
        if (Math.abs(m.determinant()) < 1e-6f) return false;
        m.invert().transformPosition(p);
        return p.x >= e.rx && p.x <= e.rx + e.rw && p.y >= e.ry && p.y <= e.ry + e.rh;
    }

    // ---- Dibujar ----

    public void refresh(TextRenderer tr, long now, boolean force) {
        if (!force && refreshedAt != 0 && now - refreshedAt < REFRESH_MS) return;
        refreshedAt = now;
        boolean show = showIf == null || showIf.test(n -> GuiVars.get(n, vars));
        if (show != shown) {
            shown = show;
            if (show) openedAt = now;
            else hiddenAt = now;
        }
        for (GuiGroup g : groups.values()) g.refresh(vars, now);
        for (GuiElement e : elements) e.refresh(tr, vars, now);
        ghosts.removeIf(e -> { e.refresh(tr, vars, now); return !e.alive(now); });
    }

    public void layout(long now) {
        if (editing) {
            for (GuiElement e : elements) e.shownX = Float.NaN;
            for (GuiGroup g : groups.values()) g.settle();
        }
        for (GuiGroup g : groups.values()) {
            g.updatePosition(frameW, frameH, now);
            g.startBounds();
        }
        for (GuiElement e : elements) layout(e, now);
        for (GuiElement e : ghosts) layout(e, now);
        for (GuiGroup g : groups.values()) if (g.x1 > g.x2) { g.x1 = g.y1 = g.x2 = g.y2 = 0f; }
        if (!zones.isEmpty()) measureZones(now);
    }

    private void layout(GuiElement e, long now) {
        place(e, frameW, frameH, now);
        GuiGroup g = group(e);
        if (g == null) return;
        if (e.scale.value == 1f && e.rotation.value == 0f && e.scaleMode == null) {
            g.include(e.rx, e.ry, e.rx + e.rw, e.ry + e.rh);
            return;
        }
        Matrix3x2f m = new Matrix3x2f();
        still(e, m);
        Vector2f v = new Vector2f();
        for (int i = 0; i < 4; i++) {
            m.transformPosition(e.rx + (i & 1) * e.rw, e.ry + (i >> 1) * e.rh, v);
            g.include(v.x, v.y, v.x, v.y);
        }
    }

    /** Lo que tarda en irse del todo, contando a sus objetos. */
    public long exitTime() {
        long t = exit == null ? 0 : exit.total();
        for (GuiElement e : elements) if (e.exit != null && e.shown) t = Math.max(t, e.exit.total());
        for (GuiGroup g : groups.values()) if (g.exit != null && g.shown) t = Math.max(t, g.exit.total());
        return t;
    }

    public void close() {
        if (closingAt != 0) return;
        closingAt = Util.getMeasuringTimeMs();
        sound(closeSound, closePitch, closeVolume);
    }

    public void playOpenSound() { sound(openSound, openPitch, openVolume); }

    public boolean finished() {
        return closingAt != 0 && Util.getMeasuringTimeMs() - closingAt >= exitTime();
    }

    /** Ya terminó de abrirse y no se está cerrando: se puede usar. */
    public boolean usable() {
        return closingAt == 0 && shown && Util.getMeasuringTimeMs() - openedAt >= (enter == null ? 0 : enter.total());
    }

    /** Cuánto del oscurecido de fondo toca ahora, de 0 a 1. */
    public float dimAmount() {
        long now = Util.getMeasuringTimeMs();
        if (closingAt != 0) return 1f - Math.clamp((now - closingAt) / (float) Math.max(1, exitTime()), 0f, 1f);
        return Math.clamp((now - openedAt) / 150f, 0f, 1f);
    }

    public void render(DrawContext c, TextRenderer tr, int mouseX, int mouseY, boolean mouse) {
        if (!begin(c, tr, mouseX, mouseY, mouse)) return;
        layer(c, tr, false);
        layer(c, tr, true);
        end(c);
    }

    private float drawAlpha, drawLight;
    private long drawNow;

    /** Prepara el fotograma y deja puesta la matriz de la gui. Si devuelve true hay que llamar a end. */
    public boolean begin(DrawContext c, TextRenderer tr, int mouseX, int mouseY, boolean mouse) {
        long now = Util.getMeasuringTimeMs();
        refresh(tr, now, false);
        hovered = null;
        if (!shown && !editing && (exit == null || hiddenAt == 0 || now - hiddenAt >= exit.total())) return false;
        layout(now);

        pose.reset();
        if (enter != null && enter.edge || exit != null && exit.edge) edges(pose, bounds(), 1f);
        long since = now - openedAt;
        if (editing) pose.reset();
        else if (closingAt != 0) { if (exit != null) exit.exit(pose, now - closingAt); }
        else if (!shown) exit.exit(pose, now - hiddenAt);
        else if (enter != null) enter.enter(pose, since);

        boolean usable = mouse && usable();
        if (usable) hover(toViewX(mouseX), toViewY(mouseY), now);
        else for (GuiElement e : elements) e.wasHovered = false;

        var m = c.getMatrices();
        m.pushMatrix();
        m.translate(originX, originY + (stack == null || editing ? 0f : stacked(now)));
        m.scale(factor, factor);
        if (pose.moves()) {
            // Las pantallas se animan desde el centro; un HUD, desde el centro de lo que ocupa
            float[] center = center();
            pose.apply(m, center[0], center[1]);
        }
        drawAlpha = pose.alpha * opacity;
        drawLight = pose.light;
        drawNow = now;
        for (GuiGroup g : groups.values()) groupPose(g, now);
        brush.now = now;
        brush.editing = editing;
        brush.calm = calm;
        brush.shade = target.equals("inventory") || target.equals("over");
        brush.form = form;
        brush.mouseX = mouse ? mouseX : -1;
        brush.mouseY = mouseY;
        return true;
    }

    /** Cuánto falta de b hasta quedar fuera de cada borde de la pantalla. k: la escala de quien se va a mover. */
    private void edges(Pose p, float[] b, float k) {
        if (b == null || k <= 0f) return;
        float x1 = -originX / factor, y1 = -originY / factor, x2 = (screenW - originX) / factor, y2 = (screenH - originY) / factor;
        p.left = (b[2] - x1) / k + EDGE_MARGIN;
        p.right = (x2 - b[0]) / k + EDGE_MARGIN;
        p.up = (b[3] - y1) / k + EDGE_MARGIN;
        p.down = (y2 - b[1]) / k + EDGE_MARGIN;
    }

    /** Lo que se corre por las que tiene antes en su pila: hacia abajo en la mitad de arriba de la pantalla y al revés en la otra. */
    private float stacked(long now) {
        float[] b = bounds();
        if (b == null) return 0f;
        stackHeight = (b[3] - b[1] + STACK_GAP) * factor;
        float dt = stackAt == 0 ? 0f : (now - stackAt) / 1000f;
        stackAt = now;
        stackNow = Float.isNaN(stackNow) ? stackTarget : stackNow + (stackTarget - stackNow) * Math.min(1f, dt * 10f);
        return originY + (b[1] + b[3]) / 2f * factor < screenH / 2f ? stackNow : -stackNow;
    }

    /** La transparencia de toda la gui en este fotograma. */
    public float alpha() { return drawAlpha; }

    public void end(DrawContext c) { c.getMatrices().popMatrix(); }

    /** front: los objetos marcados para ir delante de los items de las ranuras. */
    public void layer(DrawContext c, TextRenderer tr, boolean front) {
        float alpha = drawAlpha;
        long now = drawNow;
        if (!front && background != null) {
            float bx = (float) Math.floor(frameW / 2f) - background.width() / 2, by = (float) Math.floor(frameH / 2f) - background.height() / 2;
            GuiTextures.draw(c, background.texture(), bx, by, background.width(), background.height(), 0f, 0f,
                    background.width() / (float) Math.max(1, background.texWidth()), background.height() / (float) Math.max(1, background.texHeight()), Colors.fade(-1, alpha), -1L, true);
        }
        for (GuiElement e : ghosts) if (e.front == front) draw(c, tr, e, 0, alpha, drawLight, now);
        for (int i = 0; i < elements.size(); i++) if (elements.get(i).front == front) draw(c, tr, elements.get(i), i, alpha, drawLight, now);
        for (GuiElement z : zones.values()) {
            if (z.front != front || !z.shown && !editing || !z.visible) continue;
            if (editing && !cut) GuiElementRenderer.frame(c, z.scroll.area[0], z.scroll.area[1], z.scroll.area[2] - z.scroll.area[0], z.scroll.area[3] - z.scroll.area[1], 0x5539E0FF);
            z.scroll.draw(c, alpha * Math.clamp(z.opacity.value, 0f, 1f), editing && !cut);
        }
    }

    /** El recuadro de todo lo que se ve, en las medidas de la zona. */
    public float[] bounds() {
        float x1 = Float.MAX_VALUE, y1 = Float.MAX_VALUE, x2 = -Float.MAX_VALUE, y2 = -Float.MAX_VALUE;
        if (background != null) {
            x1 = (float) Math.floor(frameW / 2f) - background.width() / 2;
            y1 = (float) Math.floor(frameH / 2f) - background.height() / 2;
            x2 = x1 + background.width();
            y2 = y1 + background.height();
        }
        for (GuiElement e : elements) {
            if (!e.shown && !editing || !e.visible || (cut || !editing) && zone(e) != null) continue;
            float[] b = corners(e);
            x1 = Math.min(x1, b[0]);
            y1 = Math.min(y1, b[1]);
            x2 = Math.max(x2, b[2]);
            y2 = Math.max(y2, b[3]);
        }
        return x1 > x2 ? null : new float[]{x1, y1, x2, y2};
    }

    /** El recuadro que ocupa un objeto quieto, con su escala, su giro y los de su grupo. */
    private float[] corners(GuiElement e) {
        Matrix3x2f m = stillMatrix(e);
        Vector2f v = new Vector2f();
        float[] b = {Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        for (int i = 0; i < 4; i++) {
            m.transformPosition(e.rx + (i & 1) * e.rw, e.ry + (i >> 1) * e.rh, v);
            b[0] = Math.min(b[0], v.x);
            b[1] = Math.min(b[1], v.y);
            b[2] = Math.max(b[2], v.x);
            b[3] = Math.max(b[3], v.y);
        }
        return b;
    }

    private float[] center() {
        float[] b = target.equals("screen") || target.equals("container") ? null : bounds();
        return b == null ? new float[]{frameW / 2f, frameH / 2f} : new float[]{(b[0] + b[2]) / 2f, (b[1] + b[3]) / 2f};
    }

    private void groupPose(GuiGroup g, long now) {
        Pose p = g.pose.reset();
        if (g.enter != null && g.enter.edge || g.exit != null && g.exit.edge) edges(p, new float[]{g.x1 + g.offsetX(), g.y1 + g.offsetY(), g.x2 + g.offsetX(), g.y2 + g.offsetY()}, g.scale.value);
        if (editing) p.reset();
        else if (closingAt != 0) { if (g.exit != null) g.exit.exit(p, now - closingAt); }
        else if (!g.shown) { if (g.exit != null) g.exit.exit(p, now - g.hiddenAt); }
        else if (g.enter != null) g.enter.enter(p, now - Math.max(g.bornAt, openedAt));
        if (g.idle != null && !calm) g.idle.idle(p, now, 0);
        g.hoverAmount = approach(g.hoverAmount, g.hovered, g.hover == null ? 130 : g.hover.duration, g.lastFrame, now);
        g.lastFrame = now;
        if (g.hover != null) g.hover.hover(p, Easing.SMOOTH.at(g.hoverAmount), now);
    }

    private static float approach(float k, boolean on, int duration, long last, long now) {
        float step = last == 0 ? 0f : (now - last) / (float) Math.max(1, duration);
        return Math.clamp(k + (on ? step : -step), 0f, 1f);
    }

    private void hover(float vx, float vy, long now) {
        for (GuiGroup g : groups.values()) g.hovered = false;
        for (GuiElement e : elements) {
            GuiGroup g = group(e);
            boolean on = e.shown && (g == null || g.shown) && !e.disabled && contains(e, vx, vy);
            if (e.scroll != null) e.scroll.over = e.shown && e.scroll.onBar(vx, vy);
            if (on && g != null) g.hovered = true;
            boolean noisy = on && !e.type.equals("invisible_button");
            if (noisy && !e.wasHovered && e.hoverSound != null && now - lastHoverSound > 60) {
                sound(e.hoverSound, e.hoverPitch, e.hoverVolume);
                lastHoverSound = now;
            }
            e.wasHovered = on;
            if (on && (e.isButton || Json.array(e.json, "tooltip") != null || e.itemTooltip != GuiItems.Tooltip.NONE)) hovered = e;
        }
    }

    private final Pose elementPose = new Pose();

    private void draw(DrawContext c, TextRenderer tr, GuiElement e, int index, float alpha, float light, long now) {
        GuiElement z = zone(e);
        if (z == null) {
            place(c, tr, e, index, alpha, light, now);
            return;
        }
        float[] a = z.scroll.area, b = corners(e);
        // En el editor se ve también lo que queda fuera de la zona, pero apagado
        if (editing && !cut) {
            if (b[0] < a[0] - 1f || b[1] < a[1] - 1f || b[2] > a[2] + 1f || b[3] > a[3] + 1f) place(c, tr, e, index, alpha * HIDDEN_ALPHA, light, now);
        } else if (!z.alive(now)) return;
        if (b[2] < a[0] || b[3] < a[1] || b[0] > a[2] || b[1] > a[3]) {
            e.lastFrame = now;
            return;
        }
        c.enableScissor((int) Math.floor(a[0]), (int) Math.floor(a[1]), (int) Math.ceil(a[2]), (int) Math.ceil(a[3]));
        place(c, tr, e, index, alpha, light, now);
        c.disableScissor();
    }

    private void place(DrawContext c, TextRenderer tr, GuiElement e, int index, float alpha, float light, long now) {
        GuiGroup g = group(e);
        if (editing) {
            if (!e.visible || g != null && !g.visible) return;
            if (!e.shown || g != null && !g.shown) alpha *= HIDDEN_ALPHA;
        } else if (!e.alive(now) || g != null && !g.alive(now)) {
            e.lastFrame = now;
            return;
        }
        var m = c.getMatrices();
        m.pushMatrix();
        scrolled(zone(e), m);
        if (g != null) {
            still(g, m);
            g.pose.apply(m, g.centerX(), g.centerY());
            alpha *= g.pose.alpha * Math.clamp(g.opacity.value, 0f, 1f);
            light = Math.max(light, g.pose.light);
        }
        still(e, m);
        Pose p = elementPose.reset();
        if (e.enter != null && e.enter.edge || e.exit != null && e.exit.edge) edges(p, corners(e), Math.max(0f, e.scale.value) * ownFactor(e) * (g == null ? 1f : g.scale.value));
        if (e.ranking != null && e.ranking.edge) edges(e.ranking.edges, corners(e), Math.max(0f, e.scale.value) * ownFactor(e) * (g == null ? 1f : g.scale.value));
        animate(e, p, index, now);
        brush.alpha = alpha;
        brush.light = light;
        brush.hovered = e.wasHovered;
        paint(c, tr, e, p, brush);
        m.popMatrix();
    }

    private void animate(GuiElement e, Pose p, int index, long now) {
        if (editing) p.reset();
        else if (closingAt != 0) { if (e.exit != null) e.exit.exit(p, now - closingAt); }
        else if (!e.shown) { if (e.exit != null) e.exit.exit(p, now - e.hiddenAt); }
        else if (e.enter != null) e.enter.enter(p, now - Math.max(e.bornAt, openedAt) - (long) index * stagger);
        if (e.idle != null && !calm) e.idle.idle(p, now, index);
        e.hoverAmount = approach(e.hoverAmount, e.wasHovered, e.hover == null ? 130 : e.hover.duration, e.lastFrame, now);
        if (e.bar != null && e.bar.reacts()) e.bar.animate(p, now);
        if (e.hover != null) e.hover.hover(p, Easing.SMOOTH.at(e.hoverAmount), now);
        if (e.press != null && e.pressedAt > 0 && now - e.pressedAt < e.press.duration)
            e.press.hover(p, (float) Math.sin((now - e.pressedAt) / (double) e.press.duration * Math.PI), now);
        e.lastFrame = now;
    }

    /** Un objeto que ya tiene su recuadro, con sus propias animaciones. Lo usan las filas de un ranking. */
    static void paintPlaced(DrawContext c, TextRenderer tr, GuiElement e, GuiElementRenderer.Brush b) {
        Pose p = new Pose();
        if (e.enter != null) e.enter.enter(p, b.now - e.bornAt);
        if (e.idle != null && !b.calm) e.idle.idle(p, b.now, 0);
        if (e.bar != null && e.bar.reacts()) e.bar.animate(p, b.now);
        e.lastFrame = b.now;
        var m = c.getMatrices();
        m.pushMatrix();
        float s = Math.max(0f, e.scale.value);
        if (s != 1f || e.rotation.value != 0f) {
            m.translate(e.px, e.py);
            m.rotate((float) Math.toRadians(e.rotation.value));
            m.scale(s, s);
            m.translate(-e.px, -e.py);
        }
        float light = b.light;
        paint(c, tr, e, p, b);
        b.light = light;
        m.popMatrix();
    }

    private static void paint(DrawContext c, TextRenderer tr, GuiElement e, Pose p, GuiElementRenderer.Brush b) {
        p.apply(c.getMatrices(), e.rx + e.rw / 2f, e.ry + e.rh / 2f);
        b.alpha *= p.alpha * Math.clamp(e.opacity.value, 0f, 1f);
        b.light = Math.max(b.light, p.light);
        GuiElementRenderer.paint(c, tr, e, b);
        if (e.disabled) GuiElementRenderer.fill(c, e.rx, e.ry, e.rw, e.rh, Colors.fade(0x88101010, b.alpha));
        else if (b.hovered && b.shade && !e.ownHoverColor && e.isButton && e.hover == null && e.hoverTexture == null && e.type.equals("custom_button"))
            GuiElementRenderer.fill(c, e.rx, e.ry, e.rw, e.rh, Colors.fade(0x40000000, b.alpha));
        else if (b.hovered && e.ownHoverColor) GuiElementRenderer.fill(c, e.rx, e.ry, e.rw, e.rh, Colors.fade(e.hoverColor, b.alpha));
    }

    public GuiElementRenderer.Brush brush() { return brush; }

    /** El texto del objeto que está bajo el cursor. Se llama fuera de toda escala. */
    public void tooltip(DrawContext c, TextRenderer tr, int mouseX, int mouseY) {
        GuiElement e = hovered;
        if (e == null) return;
        List<Text> lines = e.tooltip(vars);
        if (lines.isEmpty()) return;
        if (e.itemTooltip == GuiItems.Tooltip.FULL && !e.item.isEmpty()) {
            Identifier style = e.tooltipStyle != null ? e.tooltipStyle : e.item.get(DataComponentTypes.TOOLTIP_STYLE);
            c.drawTooltip(tr, lines, e.item.getTooltipData(), mouseX, mouseY, style);
            return;
        }
        List<OrderedText> wrapped = new ArrayList<>();
        for (Text line : lines) {
            if (line.getString().isEmpty()) wrapped.add(OrderedText.EMPTY);
            else wrapped.addAll(tr.wrapLines(line, 1000));
        }
        c.drawOrderedTooltip(tr, wrapped, mouseX, mouseY, e.tooltipStyle);
    }

    /** El botón que hay en ese punto de la pantalla, o null. */
    public GuiElement buttonAt(double screenX, double screenY) {
        float vx = toViewX(screenX), vy = toViewY(screenY);
        for (GuiElement z : zones.values()) if (z.shown && z.scroll.onBar(vx, vy)) return z;
        for (int i = elements.size() - 1; i >= 0; i--) {
            GuiElement e = elements.get(i);
            GuiGroup g = group(e);
            if (e.isButton && e.shown && (g == null || g.shown) && contains(e, vx, vy)) return e;
        }
        return null;
    }

    public static void sound(String soundId, float pitch, float volume) {
        Identifier id = soundId == null || soundId.isBlank() ? null : Identifier.tryParse(soundId);
        if (id == null) return;
        MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.ui(SoundEvent.of(id), pitch, volume * ViciontGuisClient.MENU_VOLUME));
    }
}
