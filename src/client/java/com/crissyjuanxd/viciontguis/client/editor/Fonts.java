package com.crissyjuanxd.viciontguis.client.editor;

import com.crissyjuanxd.viciontguis.client.gui.engine.Json;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.util.Identifier;

import java.io.Reader;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Las fuentes que hay: las del juego y todas las del texture pack y los mods (assets/.../font). */
final class Fonts {
    /** letters: si tiene letras; las que solo traen dibujos sirven para símbolos sueltos. */
    record Entry(String id, String name, boolean letters) {}

    private static final Map<String, String> GAME = Map.of("minecraft:default", "Normal", "minecraft:uniform", "Fina (Unicode)", "minecraft:alt", "Encantamientos", "minecraft:illageralt", "Illager");

    private Fonts() {}

    static List<Entry> all() {
        List<Entry> list = new ArrayList<>();
        for (Identifier id : EditorScreen.mc().getResourceManager().findResources("font", i -> i.getPath().endsWith(".json")).keySet()) {
            String path = id.getPath().substring("font/".length(), id.getPath().length() - ".json".length());
            // Las de include son trozos de otras
            if (path.startsWith("include/")) continue;
            String key = id.getNamespace() + ":" + path;
            list.add(new Entry(key, GAME.getOrDefault(key, id.getNamespace().equals("minecraft") ? path : key), letters(key, new HashSet<>())));
        }
        list.sort((a, b) -> rank(a) != rank(b) ? rank(a) - rank(b) : a.id.compareTo(b.id));
        return list;
    }

    private static int rank(Entry e) { return e.id.equals("minecraft:default") ? 0 : !e.letters ? 3 : GAME.containsKey(e.id) ? 1 : 2; }

    private static boolean letters(String font, Set<String> seen) {
        Identifier id = Identifier.tryParse(font);
        if (id == null || !seen.add(font)) return false;
        for (var resource : EditorScreen.mc().getResourceManager().getAllResources(Identifier.of(id.getNamespace(), "font/" + id.getPath() + ".json"))) {
            try (Reader in = resource.getReader()) {
                JsonObject o = JsonParser.parseReader(in).getAsJsonObject();
                for (var p : o.getAsJsonArray("providers")) {
                    JsonObject provider = p.getAsJsonObject();
                    switch (Json.string(provider, "type", "").replace("minecraft:", "")) {
                        case "ttf", "unihex" -> { return true; }
                        case "bitmap" -> { for (String row : Json.strings(provider, "chars")) if (row.contains("a") || row.contains("A")) return true; }
                        case "reference" -> { if (letters(Json.string(provider, "id", ""), seen)) return true; }
                        default -> { }
                    }
                }
            } catch (Exception e) {
                // Una fuente mal escrita no impide ver las demás
            }
        }
        return false;
    }
}
