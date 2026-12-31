package com.crissyjuanxd.viciontguis.client.gui;

import com.crissyjuanxd.viciontguis.client.gui.engine.Json;
import com.crissyjuanxd.viciontguis.client.mixin.HandledScreenMixin;
import com.google.gson.JsonObject;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.util.Util;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Las guis que van encima de algo: del juego (HUD) o de otra pantalla, como el inventario o un cofre. */
public final class OverlayManager {
    private static final Map<String, GuiView> VIEWS = new HashMap<>();
    /** Ordenadas para dibujar; las de "order" más alto quedan encima. */
    private static List<GuiView> sorted = List.of();
    /** Las que ya se quitaron pero todavía están terminando su animación de salida. */
    private static final List<GuiView> LEAVING = new ArrayList<>();
    /** Diseños de los inventarios custom, por su id. */
    private static final Map<String, JsonObject> LAYOUTS = new HashMap<>();
    private static final Set<String> HIDDEN_HUD = new HashSet<>();

    private static boolean checkedCinematic = false;
    private static Field cinematicPlayingField = null;
    private static boolean frontDrawn, taken;
    /** El editor oculta las de verdad mientras se edita. */
    public static boolean paused;

    private OverlayManager() {}

    public static void init() {
        HudRenderCallback.EVENT.register(OverlayManager::renderHud);
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (GameScreens.keys(screen).isEmpty()) return;
            ScreenEvents.beforeRender(screen).register((s, c, mx, my, d) -> frontDrawn = false);
            ScreenEvents.afterBackground(screen).register((s, c, mx, my, d) -> renderOver(s, c, mx, my, false));
            ScreenMouseEvents.allowMouseClick(screen).register((s, click) -> !(taken = click(s, click)));
            ScreenMouseEvents.allowMouseScroll(screen).register((s, x, y, dx, dy) -> !wheel(s, x, y, dx, dy));
            // Al soltar, el juego tiraría al suelo el item del cursor: si el clic fue nuestro, soltar también
            ScreenMouseEvents.allowMouseRelease(screen).register((s, click) -> {
                boolean ours = taken;
                taken = false;
                return !ours;
            });
        });
    }

    public static void add(GuiView view) {
        GuiView old = VIEWS.put(view.id, view);
        if (old != null && !view.restarts(old)) view.inherit(old);
        else {
            LEAVING.removeIf(v -> v.id.equals(view.id));
            view.playOpenSound();
        }
        sort();
    }

    /** Quita las que ya cumplieron su tiempo. */
    public static void tick() {
        long now = Util.getMeasuringTimeMs();
        for (GuiView v : sorted) if (v.over(now)) removeOverlay(v.id);
    }

    private static void sort() {
        List<GuiView> list = new ArrayList<>(VIEWS.values());
        list.sort(Comparator.<GuiView>comparingInt(v -> Json.integer(v.json, "order", 0)).thenComparing(v -> v.id));
        sorted = list;
        HIDDEN_HUD.clear();
        for (GuiView v : list) HIDDEN_HUD.addAll(Json.strings(v.json, "hide_hud"));
    }

    public static void clearAll() {
        VIEWS.clear();
        LEAVING.clear();
        LAYOUTS.clear();
        sort();
    }

    public static boolean removeOverlay(String id) {
        GuiView v = VIEWS.remove(id);
        if (v == null) return false;
        sort();
        if (v.exitTime() > 0) {
            v.close();
            LEAVING.add(v);
        }
        return true;
    }

    public static GuiView get(String id) { return VIEWS.get(id); }

    public static void layout(String id, JsonObject gui) {
        if (gui == null) LAYOUTS.remove(id);
        else LAYOUTS.put(id, gui);
    }

    public static JsonObject layout(String id) { return LAYOUTS.get(id); }

    /** El diseño que reemplaza a una pantalla del juego, o null. */
    public static Map.Entry<String, JsonObject> replacement(Screen screen) {
        for (Map.Entry<String, JsonObject> e : LAYOUTS.entrySet())
            if (!Json.strings(e.getValue(), "replace").isEmpty() && GameScreens.matches(screen, Json.strings(e.getValue(), "replace"), e.getValue())) return e;
        return null;
    }

    /** Partes del HUD del juego que alguna gui pidió ocultar. */
    public static boolean hudHidden(String part) {
        return !HIDDEN_HUD.isEmpty() && !paused && HIDDEN_HUD.contains(part);
    }

    private static boolean isCinematicPlaying() {
        if (!checkedCinematic) {
            try {
                Class<?> clazz = Class.forName("com.vctcinematics.core.CinematicManager");
                cinematicPlayingField = clazz.getField("isPlaying");
            } catch (Exception e) {
            }
            checkedCinematic = true;
        }

        if (cinematicPlayingField != null) {
            try {
                return cinematicPlayingField.getBoolean(null);
            } catch (Exception e) { }
        }
        return false;
    }

    private static void renderHud(DrawContext context, RenderTickCounter tickCounter) {
        LEAVING.removeIf(GuiView::finished);
        if (sorted.isEmpty() && LEAVING.isEmpty()) return;
        pile();
        MinecraftClient client = MinecraftClient.getInstance();
        if (paused || client.options.hudHidden || isCinematicPlaying()) return;
        int w = context.getScaledWindowWidth(), h = context.getScaledWindowHeight();
        for (GuiView v : LEAVING) if (v.target.equals("hud")) hud(context, client, v, w, h);
        for (GuiView v : sorted) if (v.target.equals("hud")) hud(context, client, v, w, h);
    }

    /** Le dice a cada una cuánto ocupan las que salieron antes que ella en su misma pila. */
    private static void pile() {
        List<GuiView> order = null;
        for (GuiView v : sorted) if (v.stack != null && v.shown) (order == null ? order = new ArrayList<>() : order).add(v);
        if (order == null) return;
        order.sort(Comparator.comparingLong(v -> v.openedAt));
        Map<String, Float> taken = new HashMap<>();
        for (GuiView v : order) {
            v.stackTarget = taken.getOrDefault(v.stack, 0f);
            taken.put(v.stack, v.stackTarget + v.stackHeight);
        }
    }

    private static void hud(DrawContext c, MinecraftClient client, GuiView v, int w, int h) {
        v.frame(w, h, null);
        v.render(c, client.textRenderer, -1, -1, false);
    }

    /** x, y, ancho y alto de lo que ocupa la pantalla del juego. */
    static float[] container(Screen screen) {
        if (!(screen instanceof HandledScreen<?> handled)) return null;
        if (screen instanceof ContainerGuiScreen own && own.area() != null) return own.area();
        HandledScreenMixin a = (HandledScreenMixin) handled;
        return new float[]{a.getX(), a.getY(), a.getBackgroundWidth(), a.getBackgroundHeight()};
    }

    private static boolean over(GuiView v, Screen screen) {
        if (v.target.equals("inventory")) return GameScreens.keys(screen).contains("inventory");
        return v.target.equals("over") && GameScreens.matches(screen, Json.strings(v.json, "screens"), v.json);
    }

    /** Justo antes del item que lleva el cursor y de los textos: así una gui de encima no los tapa. */
    public static void renderFront(Screen screen, DrawContext c, int mouseX, int mouseY) {
        if (frontDrawn || GameScreens.keys(screen).isEmpty()) return;
        frontDrawn = true;
        renderOver(screen, c, mouseX, mouseY, true);
    }

    private static void renderOver(Screen screen, DrawContext c, int mouseX, int mouseY, boolean front) {
        if (paused || sorted.isEmpty() && LEAVING.isEmpty()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        float[] container = container(screen);
        if (front) c.createNewRootLayer();
        for (GuiView v : LEAVING) if (over(v, screen) && isFront(v) == front) {
            v.frame(screen.width, screen.height, container);
            v.render(c, client.textRenderer, mouseX, mouseY, false);
        }
        GuiView tip = null;
        for (GuiView v : sorted) {
            if (!over(v, screen) || isFront(v) != front) continue;
            v.frame(screen.width, screen.height, container);
            // Fuera del editor nadie más avisa de que una barra se está arrastrando
            if (GuiActions.drag(v, mouseX, mouseY) && !client.mouse.wasLeftButtonClicked()) GuiActions.drop(v);
            v.render(c, client.textRenderer, mouseX, mouseY, true);
            if (v.hovered != null) tip = v;
        }
        if (tip != null) tip.tooltip(c, client.textRenderer, mouseX, mouseY);
    }

    private static boolean isFront(GuiView v) {
        return !"back".equals(Json.string(v.json, "layer", "front"));
    }

    private static boolean click(Screen screen, Click click) {
        if (paused) return false;
        for (int i = sorted.size() - 1; i >= 0; i--) {
            GuiView v = sorted.get(i);
            if (!over(v, screen) || !v.usable()) continue;
            GuiElement e = v.buttonAt(click.x(), click.y());
            if (e != null && GuiActions.click(v, e, click.button(), click.hasShift())) return true;
        }
        return holding(screen) && covers(screen, click);
    }

    private static boolean wheel(Screen screen, double x, double y, double sideways, double upDown) {
        if (!paused) for (int i = sorted.size() - 1; i >= 0; i--) {
            GuiView v = sorted.get(i);
            if (over(v, screen) && v.wheel(x, y, sideways, upDown)) return true;
        }
        return false;
    }

    private static boolean holding(Screen screen) {
        return screen instanceof HandledScreen<?> h && !h.getScreenHandler().getCursorStack().isEmpty();
    }

    /** Con un item en el cursor, un panel que sobresale del inventario cuenta como parte de él y no se tira el item. */
    private static boolean covers(Screen screen, Click click) {
        float[] c = container(screen);
        if (c != null && click.x() >= c[0] && click.y() >= c[1] && click.x() < c[0] + c[2] && click.y() < c[1] + c[3]) return false;
        for (GuiView v : sorted) {
            if (!over(v, screen) || !v.usable()) continue;
            for (GuiElement e : v.elements) if (e.shown && !e.isText() && v.contains(e, v.toViewX(click.x()), v.toViewY(click.y()))) return true;
        }
        return false;
    }
}
