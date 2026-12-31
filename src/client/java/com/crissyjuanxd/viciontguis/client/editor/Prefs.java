package com.crissyjuanxd.viciontguis.client.editor;

import com.crissyjuanxd.viciontguis.client.gui.engine.Json;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Los gustos de quien edita: la cuadrícula, los imanes, los últimos colores. Se quedan en su PC. */
final class Prefs {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("viciontguis_editor.json");
    private static final int COLORS_MAX = 16;

    static boolean grid = true, centers = true, snapGrid = false, snapObjects = true, vanilla = true, motion = true;
    static int gridSize = 10, back = 0;
    static final List<String> colors = new ArrayList<>();

    private Prefs() {}

    static {
        if (Files.exists(FILE)) {
            try {
                JsonObject o = JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
                grid = Json.flag(o, "grid", grid);
                centers = Json.flag(o, "centers", centers);
                snapGrid = Json.flag(o, "snap_grid", snapGrid);
                snapObjects = Json.flag(o, "snap_objects", snapObjects);
                motion = Json.flag(o, "motion", motion);
                vanilla = Json.flag(o, "vanilla", vanilla);
                gridSize = Math.clamp(Json.integer(o, "grid_size", gridSize), 2, 100);
                back = Json.integer(o, "back", back);
                colors.addAll(Json.strings(o, "colors"));
            } catch (IOException | RuntimeException e) {
                System.err.println("ViciontGuis: no se pudieron leer los ajustes del editor: " + e);
            }
        }
    }

    static void save() {
        JsonObject o = new JsonObject();
        o.addProperty("grid", grid);
        o.addProperty("centers", centers);
        o.addProperty("snap_grid", snapGrid);
        o.addProperty("snap_objects", snapObjects);
        o.addProperty("vanilla", vanilla);
        o.addProperty("motion", motion);
        o.addProperty("grid_size", gridSize);
        o.addProperty("back", back);
        JsonArray a = new JsonArray();
        colors.forEach(a::add);
        o.add("colors", a);
        try {
            Files.writeString(FILE, o.toString());
        } catch (IOException e) {
            System.err.println("ViciontGuis: no se pudieron guardar los ajustes del editor: " + e);
        }
    }

    static void color(String hex) {
        colors.remove(hex);
        colors.addFirst(hex);
        while (colors.size() > COLORS_MAX) colors.removeLast();
        save();
    }
}
