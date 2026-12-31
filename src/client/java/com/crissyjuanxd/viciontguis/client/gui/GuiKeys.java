package com.crissyjuanxd.viciontguis.client.gui;

import com.crissyjuanxd.viciontguis.client.gui.engine.Json;
import com.crissyjuanxd.viciontguis.client.network.GuiNetworkHandler;
import com.crissyjuanxd.viciontguis.client.network.SyncNetwork;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;

/** Las teclas que abren guis. Cuáles son y qué abren lo decide el plugin; se cambian en el editor. */
public final class GuiKeys {
    /** La tecla que cada jugador puede cambiar en Controles (la G de siempre). */
    public static final String MAIN = "main";

    private GuiKeys() {}

    private static JsonArray keys() {
        JsonArray a = Json.array(SyncNetwork.state, "keys");
        return a == null ? new JsonArray() : a;
    }

    private static boolean matches(JsonObject k, KeyInput input) {
        String key = Json.string(k, "key", "");
        if (key.equals(MAIN) || key.isEmpty()) return false;
        return InputUtil.fromKeyCode(input).getTranslationKey().equals(key)
                && Json.flag(k, "ctrl", false) == input.hasCtrl() && Json.flag(k, "shift", false) == input.hasShift() && Json.flag(k, "alt", false) == input.hasAlt();
    }

    /** Se llama con cada tecla pulsada sin ninguna pantalla abierta. true si esa tecla ya no debe hacer nada más. */
    public static boolean press(KeyInput input) {
        for (JsonElement e : keys()) {
            JsonObject k = e.getAsJsonObject();
            if (!matches(k, input)) continue;
            send(Json.string(k, "id", ""));
            return Json.flag(k, "only", true);
        }
        return false;
    }

    public static void pressMain() {
        for (JsonElement e : keys()) {
            JsonObject k = e.getAsJsonObject();
            if (!Json.string(k, "key", "").equals(MAIN)) continue;
            send(Json.string(k, "id", ""));
            return;
        }
        GuiNetworkHandler.sendAction(null, "open_main");
    }

    private static void send(String id) {
        JsonObject o = new JsonObject();
        o.addProperty("id", id);
        SyncNetwork.send("key", o);
    }

    /** La misma tecla que abre una gui también la cierra. */
    public static boolean closes(String gui, KeyInput input) {
        for (JsonElement e : keys()) {
            JsonObject k = e.getAsJsonObject();
            if (matches(k, input) && gui.equals(Json.string(k, "gui", ""))) return true;
        }
        return false;
    }

    public static String name(JsonObject k) {
        String key = Json.string(k, "key", "");
        if (key.equals(MAIN)) return com.crissyjuanxd.viciontguis.client.ViciontGuisClient.GuiKey.getBoundKeyLocalizedText().getString().toUpperCase();
        if (key.isEmpty()) return "Sin tecla";
        String name;
        try {
            name = InputUtil.fromTranslationKey(key).getLocalizedText().getString().toUpperCase();
        } catch (RuntimeException e) {
            name = key;
        }
        return (Json.flag(k, "ctrl", false) ? "Ctrl + " : "") + (Json.flag(k, "alt", false) ? "Alt + " : "") + (Json.flag(k, "shift", false) ? "Shift + " : "") + name;
    }
}
