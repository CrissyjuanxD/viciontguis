package com.crissyjuanxd.viciontguis.client.network;

import com.crissyjuanxd.viciontguis.client.editor.EditorData;
import com.crissyjuanxd.viciontguis.client.gui.ContainerGuiScreen;
import com.crissyjuanxd.viciontguis.client.gui.OverlayManager;
import com.crissyjuanxd.viciontguis.client.gui.engine.GuiVars;
import com.crissyjuanxd.viciontguis.client.gui.engine.Json;
import com.crissyjuanxd.viciontguis.client.gui.engine.SlotStore;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.MinecraftClient;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Lo nuevo de la versión 2: variables, ranuras, teclas, inventarios custom y el editor. */
public final class SyncNetwork {
    public static final int PROTOCOL = 2;
    private static final int PART = 7000, MAX_PARTS = 400;

    private static final Map<String, StringBuilder> INCOMING = new HashMap<>();
    /** Mensajes que solo entiende el editor. */
    private static final Map<String, Consumer<JsonObject>> HANDLERS = new HashMap<>();

    /** Lo que dijo el plugin de este jugador: si puede abrir el editor y qué teclas hay. */
    public static JsonObject state = new JsonObject();

    private SyncNetwork() {}

    public static void register() {
        PayloadTypeRegistry.playS2C().register(SyncPayload.ID, SyncPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(SyncPayload.ID, SyncPayload.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(SyncPayload.ID, (payload, context) -> {
            MinecraftClient client = context.client();
            client.execute(() -> receive(payload));
        });
        on("state", o -> state = o);
        on("vars", o -> {
            if (Json.flag(o, "reset", false)) GuiVars.server().clear();
            JsonObject vars = Json.object(o, "vars");
            if (vars != null) for (Map.Entry<String, JsonElement> e : vars.entrySet())
                GuiVars.set(e.getKey(), e.getValue().isJsonNull() ? null : e.getValue().isJsonPrimitive() ? e.getValue().getAsString() : e.getValue().toString());
        });
        on("slots", SlotStore::read);
        on("inventory", o -> {
            String id = Json.string(o, "id", "");
            JsonObject gui = Json.object(o, "gui");
            OverlayManager.layout(id, gui);
            if (gui != null && MinecraftClient.getInstance().currentScreen instanceof ContainerGuiScreen open && open.id().equals(id)) open.update(gui);
        });
        EditorData.register();
    }

    public static void on(String type, Consumer<JsonObject> handler) {
        HANDLERS.put(type, handler);
    }

    private static void receive(SyncPayload p) {
        if (p.parts() < 1 || p.parts() > MAX_PARTS || p.part() < 0 || p.part() >= p.parts()) return;
        String body = p.body();
        if (p.parts() > 1) {
            StringBuilder all = p.part() == 0 ? new StringBuilder() : INCOMING.get(p.type());
            if (all == null) return;
            all.append(body);
            INCOMING.put(p.type(), all);
            if (p.part() + 1 < p.parts()) return;
            INCOMING.remove(p.type());
            body = all.toString();
        }
        Consumer<JsonObject> handler = HANDLERS.get(p.type());
        if (handler == null) return;
        try {
            handler.accept(JsonParser.parseString(body).getAsJsonObject());
        } catch (RuntimeException e) {
            System.err.println("ViciontGuis: no se pudo leer '" + p.type() + "' del plugin: " + e);
        }
    }

    public static boolean available() {
        return ClientPlayNetworking.canSend(SyncPayload.ID);
    }

    public static boolean canEdit() {
        return available() && Json.flag(state, "editor", false);
    }

    public static void send(String type, JsonObject body) {
        if (!available()) return;
        List<String> parts = split(body.toString());
        for (int i = 0; i < parts.size(); i++) ClientPlayNetworking.send(new SyncPayload(type, i, parts.size(), parts.get(i)));
    }

    // Sin partir por la mitad un emoji ni otro carácter de dos piezas
    private static List<String> split(String s) {
        List<String> parts = new ArrayList<>();
        int at = 0;
        do {
            int end = Math.min(s.length(), at + PART);
            if (end < s.length() && Character.isHighSurrogate(s.charAt(end - 1))) end--;
            parts.add(s.substring(at, end));
            at = end;
        } while (at < s.length());
        return parts;
    }

    public static void clear() {
        INCOMING.clear();
        state = new JsonObject();
    }
}
