package com.crissyjuanxd.viciontguis.client.editor;

import com.crissyjuanxd.viciontguis.client.gui.engine.GuiItems;
import com.crissyjuanxd.viciontguis.client.gui.engine.GuiVars;
import com.crissyjuanxd.viciontguis.client.gui.engine.Json;
import com.crissyjuanxd.viciontguis.client.network.SyncNetwork;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/** Lo que el plugin le contó al editor. Quien guarda y reparte todo es el plugin; aquí solo hay una copia. */
public final class EditorData {
    record Item(String id, ItemStack stack, JsonObject json) {}

    static JsonObject catalog;
    /** Las guis ya pedidas, por su id. */
    static final Map<String, JsonObject> GUIS = new HashMap<>();
    static final Map<String, List<Item>> ITEMS = new LinkedHashMap<>();
    private static final Set<String> ASKED = new HashSet<>();
    private static final Map<String, Consumer<JsonObject>> WAITING = new HashMap<>();
    /** Qué hacer con el resultado de lo último que se guardó. */
    static Consumer<Boolean> onNotice;
    static int version;

    private EditorData() {}

    public static void register() {
        SyncNetwork.on("editor_open", o -> open());
        SyncNetwork.on("catalog", o -> {
            catalog = o;
            version++;
            forgetGuis();
        });
        SyncNetwork.on("gui", o -> {
            String id = Json.string(o, "id", "");
            GUIS.put(id, o);
            Consumer<JsonObject> then = WAITING.remove(id);
            if (then != null) then.accept(o);
        });
        SyncNetwork.on("items", o -> {
            List<Item> list = new ArrayList<>();
            for (JsonObject i : objects(Json.array(o, "items"))) {
                JsonObject json = Json.object(i, "item");
                ItemStack stack = json == null ? ItemStack.EMPTY : GuiItems.decode(json);
                if (!stack.isEmpty()) list.add(new Item(Json.string(i, "id", ""), stack, json));
            }
            ITEMS.put(Json.string(o, "group", ""), list);
        });
        SyncNetwork.on("notice", o -> {
            boolean ok = Json.flag(o, "ok", true);
            EditorScreen.notice(ok, Json.string(o, "text", ""));
            Consumer<Boolean> then = onNotice;
            onNotice = null;
            if (then != null) then.accept(ok);
        });
    }

    public static void open() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (SyncNetwork.canEdit() && client.player != null) client.setScreen(new HomeScreen(null));
    }

    public static void clear() {
        catalog = null;
        ITEMS.clear();
        WAITING.clear();
        onNotice = null;
        forgetGuis();
    }

    private static void forgetGuis() {
        GUIS.clear();
        ASKED.clear();
    }

    static void refresh() { ask("catalog", null); }

    private static void ask(String what, String id) {
        JsonObject o = new JsonObject();
        o.addProperty("what", what);
        if (id != null) o.addProperty("id", id);
        SyncNetwork.send("editor_request", o);
    }

    /** La gui si ya llegó; si no, la pide una sola vez y devuelve null. */
    static JsonObject gui(String id) {
        JsonObject g = GUIS.get(id);
        if (g == null && ASKED.add(id)) ask("gui", id);
        return g;
    }

    /** La pide de nuevo, para editarla como está en este momento. */
    static void fresh(String id, Consumer<JsonObject> then) {
        WAITING.put(id, then);
        ASKED.add(id);
        ask("gui", id);
    }

    static List<Item> items(String group) {
        List<Item> list = ITEMS.get(group);
        if (list == null && ASKED.add("items/" + group)) ask("items", group);
        return list;
    }

    static void send(String type, JsonObject o, Consumer<Boolean> then) {
        onNotice = then;
        SyncNetwork.send(type, o);
    }

    static List<JsonObject> objects(JsonArray a) {
        List<JsonObject> list = new ArrayList<>();
        if (a != null) for (JsonElement e : a) if (e.isJsonObject()) list.add(e.getAsJsonObject());
        return list;
    }

    static List<JsonObject> list(String key) { return objects(Json.array(catalog, key)); }

    static JsonObject entry(String id) {
        for (JsonObject g : list("guis")) if (Json.string(g, "id", "").equals(id)) return g;
        return null;
    }

    static List<Item> myItems() {
        List<Item> list = new ArrayList<>();
        for (JsonObject i : list("my_items")) {
            JsonObject json = Json.object(i, "stack");
            ItemStack stack = json == null ? ItemStack.EMPTY : GuiItems.decode(json);
            if (!stack.isEmpty()) list.add(new Item(Json.string(i, "id", ""), stack, json));
        }
        return list;
    }

    /** Las variables que se pueden usar, con lo que valen ahora. own: las que tiene la propia gui. */
    static List<ListPopup.Option> variables(Map<String, String> own) {
        List<ListPopup.Option> out = new ArrayList<>();
        own.forEach((k, v) -> out.add(new ListPopup.Option(k, k, "Aquí vale " + v, Icon.SCREEN)));
        for (JsonObject d : list("var_defs")) {
            String n = Json.string(d, "name", "");
            out.add(new ListPopup.Option(n, n, about(Json.string(d, "about", ""), Json.string(d, "value", "")), Icon.VAR));
        }
        for (JsonObject d : list("vars")) {
            String n = Json.string(d, "name", "");
            out.add(new ListPopup.Option(n, n, about(Json.string(d, "about", ""), Json.string(d, "value", "")), Icon.PLUGIN));
        }
        for (GuiVars.Local l : GuiVars.LOCALS.values()) out.add(new ListPopup.Option(l.name(), l.name(), about(l.about(), GuiVars.get(l.name(), null)), Icon.EYE));
        return out;
    }

    private static String about(String about, String value) {
        if (value == null) value = "";
        if (value.length() > 22) value = value.substring(0, 21) + "…";
        return about.isEmpty() ? value : value.isEmpty() ? about : about + " (" + value + ")";
    }

    /** Las que el plugin todavía no le mandó a este jugador, porque ninguna gui las usaba. */
    static String value(String name) {
        for (String key : new String[]{"var_defs", "vars"})
            for (JsonObject d : list(key)) if (Json.string(d, "name", "").equals(name)) return Json.string(d, "value", "");
        return null;
    }
}
