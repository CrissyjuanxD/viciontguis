package com.crissyjuanxd.viciontguis.client.gui;

import com.crissyjuanxd.viciontguis.client.gui.engine.GuiVars;
import com.crissyjuanxd.viciontguis.client.gui.engine.Json;
import com.crissyjuanxd.viciontguis.client.network.GuiNetworkHandler;
import com.crissyjuanxd.viciontguis.client.network.SyncNetwork;
import com.google.gson.JsonObject;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.util.Util;
import org.joml.Vector2f;

import java.util.List;

/** Lo que pasa al hacer clic en un objeto. */
public final class GuiActions {
    private GuiActions() {}

    /** Si el botón hizo algo, true. */
    public static boolean click(GuiView view, GuiElement e, int button, boolean shift) {
        if (e.scroll != null) {
            if (button == 0) dragging = key(view, e);
            return true;
        }
        if (e.disabled || view.form.disabled(e.id)) return true;
        boolean right = button == 1;
        if (e.type.equals("custom_slot")) {
            JsonObject o = new JsonObject();
            o.addProperty("slot", e.slotId);
            if (view.trial != null) return true;
            o.addProperty("button", button);
            o.addProperty("shift", shift);
            // Sin un inventario abierto no hay item en el cursor: el plugin usa el de la mano
            o.addProperty("screen", !(MinecraftClient.getInstance().currentScreen instanceof HandledScreen<?>));
            SyncNetwork.send("slot_click", o);
            return true;
        }
        if (button > 1) return false;
        if (!right && e.bar != null && e.bar.dragVar != null) {
            dragging = key(view, e);
            return true;
        }
        return act(view, e, right);
    }

    private static boolean act(GuiView view, GuiElement e, boolean right) {
        String action = right ? e.rightAction : e.action;
        List<JsonObject> steps = right ? e.rightClicks : e.clicks;
        if (right && action == null && steps.isEmpty()) return false;
        e.pressedAt = Util.getMeasuringTimeMs();
        GuiView.sound(e.clickSound, e.clickPitch, e.clickVolume);
        if (!right && view.form.click(e.id, a -> { if (view.trial == null) GuiNetworkHandler.sendAction(view.id, a); })) return true;
        if (action != null) {
            if (view.trial == null) GuiNetworkHandler.sendAction(view.id, action);
            else view.trial.accept("Aquí se avisa a su plugin: " + action);
        }
        boolean server = false;
        for (JsonObject step : steps) server |= !run(view, step);
        if (server && view.trial == null) {
            // El plugin busca en la gui guardada qué hay que hacer: de aquí solo sale qué objeto se tocó
            JsonObject o = new JsonObject();
            o.addProperty("gui", view.id);
            o.addProperty("element", e.id);
            o.addProperty("right", right);
            JsonObject vars = new JsonObject(), fields = new JsonObject();
            view.vars.forEach(vars::addProperty);
            view.form.values().forEach(fields::addProperty);
            o.add("vars", vars);
            o.add("fields", fields);
            SyncNetwork.send("click", o);
        }
        return true;
    }

    /** La barra que se está arrastrando, por su id: al llegar un cambio del plugin el objeto es otro. */
    private static String dragging;

    private static String key(GuiView view, GuiElement e) { return view.id + "/" + e.id; }

    /** Pone la variable de la barra según dónde esté el cursor. true si se está arrastrando una. */
    public static boolean drag(GuiView view, double screenX, double screenY) {
        GuiElement e = dragged(view);
        if (e == null) return false;
        if (e.scroll != null) {
            e.scroll.drag(view.toViewX(screenX), view.toViewY(screenY));
            return true;
        }
        Vector2f p = new Vector2f(view.toViewX(screenX), view.toViewY(screenY));
        view.stillMatrix(e).invert().transformPosition(p);
        float x = e.rw <= 0 ? 0 : (p.x - e.rx) / e.rw, y = e.rh <= 0 ? 0 : (p.y - e.ry) / e.rh;
        float t;
        if (e.bar.ring) t = (float) ((Math.atan2(x - 0.5f, 0.5f - y) / (Math.PI * 2) + 1) % 1);
        else t = switch (e.progressBar.direction()) {
            case LEFT_TO_RIGHT -> x;
            case RIGHT_TO_LEFT -> 1f - x;
            case TOP_TO_BOTTOM -> y;
            case BOTTOM_TO_TOP -> 1f - y;
            case CENTER_HORIZONTAL -> Math.abs(x - 0.5f) * 2f;
            case CENTER_VERTICAL -> Math.abs(y - 0.5f) * 2f;
        };
        String value = e.bar.dragged(t);
        if (!value.equals(view.vars.put(e.bar.dragVar, value))) view.refresh(MinecraftClient.getInstance().textRenderer, Util.getMeasuringTimeMs(), true);
        return true;
    }

    /** Al soltarla corre lo que tenga en su clic. */
    public static boolean drop(GuiView view) {
        GuiElement e = dragged(view);
        dragging = null;
        if (e == null) return false;
        if (e.scroll != null) e.scroll.drop();
        else if (e.action != null || !e.clicks.isEmpty()) act(view, e, false);
        return true;
    }

    private static GuiElement dragged(GuiView view) {
        if (dragging != null) for (GuiElement e : view.elements) if ((e.scroll != null || e.bar != null && e.bar.dragVar != null) && key(view, e).equals(dragging)) return e;
        return null;
    }

    /** Los pasos que resuelve el propio mod. false: le toca al plugin. */
    private static boolean run(GuiView view, JsonObject step) {
        MinecraftClient client = MinecraftClient.getInstance();
        String value = GuiVars.fill(Json.string(step, "value", ""), view.vars);
        String kind = Json.string(step, "do", "");
        if (view.trial != null && !kind.equals("var") && !kind.equals("sound")) {
            view.trial.accept("Aquí se haría: " + kind + (value.isEmpty() ? "" : " " + value));
            return true;
        }
        switch (kind) {
            case "close" -> { if (client.currentScreen != null) client.currentScreen.close(); }
            case "var" -> {
                String name = Json.string(step, "name", "");
                if (name.isEmpty()) return true;
                String now = view.vars.getOrDefault(name, "");
                view.vars.put(name, switch (Json.string(step, "op", "set")) {
                    case "toggle" -> now.equals("si") ? "no" : "si";
                    case "add" -> GuiVars.num(number(now) + number(value));
                    default -> value;
                });
                view.refresh(client.textRenderer, Util.getMeasuringTimeMs(), true);
            }
            case "command" -> {
                String command = value.startsWith("/") ? value.substring(1) : value;
                if (client.player != null && !command.isBlank()) client.player.networkHandler.sendChatCommand(command.trim());
            }
            case "copy" -> client.keyboard.setClipboard(value);
            case "sound" -> GuiView.sound(value, Json.number(step, "pitch", 1f), Json.number(step, "volume", 1f));
            default -> { return false; }
        }
        return true;
    }

    private static double number(String s) {
        try {
            return Double.parseDouble(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
