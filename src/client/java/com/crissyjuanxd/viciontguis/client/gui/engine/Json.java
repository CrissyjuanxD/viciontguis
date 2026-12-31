package com.crissyjuanxd.viciontguis.client.gui.engine;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

/** Lectura del JSON sin que un valor mal puesto tumbe la gui entera. */
public final class Json {
    private Json() {}

    public static boolean has(JsonObject o, String key) {
        return o != null && o.has(key) && !o.get(key).isJsonNull();
    }

    public static String string(JsonObject o, String key, String fallback) {
        if (!has(o, key)) return fallback;
        JsonElement e = o.get(key);
        return e.isJsonPrimitive() ? e.getAsString() : fallback;
    }

    public static float number(JsonObject o, String key, float fallback) {
        if (!has(o, key)) return fallback;
        try {
            float f = o.get(key).getAsFloat();
            return Float.isFinite(f) ? f : fallback;
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    public static int integer(JsonObject o, String key, int fallback) {
        return Math.round(number(o, key, fallback));
    }

    public static boolean flag(JsonObject o, String key, boolean fallback) {
        if (!has(o, key)) return fallback;
        try {
            return o.get(key).getAsBoolean();
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    public static JsonObject object(JsonObject o, String key) {
        return has(o, key) && o.get(key).isJsonObject() ? o.getAsJsonObject(key) : null;
    }

    public static JsonArray array(JsonObject o, String key) {
        return has(o, key) && o.get(key).isJsonArray() ? o.getAsJsonArray(key) : null;
    }

    /** Una lista de textos, o un solo texto. */
    public static List<String> strings(JsonObject o, String key) {
        List<String> list = new ArrayList<>();
        if (!has(o, key)) return list;
        JsonElement e = o.get(key);
        if (e.isJsonArray()) {
            for (JsonElement x : e.getAsJsonArray()) if (x.isJsonPrimitive()) list.add(x.getAsString());
        } else if (e.isJsonPrimitive()) list.add(e.getAsString());
        return list;
    }
}
