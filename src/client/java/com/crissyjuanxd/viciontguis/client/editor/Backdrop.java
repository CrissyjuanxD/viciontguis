package com.crissyjuanxd.viciontguis.client.editor;

import com.crissyjuanxd.viciontguis.client.gui.engine.Colors;
import com.crissyjuanxd.viciontguis.client.gui.engine.Json;
import com.google.gson.JsonObject;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

import java.util.List;
import java.util.Map;

/** Lo del juego que hay detrás de una gui mientras se edita: el HUD, un cofre, el inventario... */
final class Backdrop {
    private record Mock(String texture, int width, int height, int sheetWidth) {}

    private static final Map<String, Mock> MOCKS = Map.ofEntries(
            mock("inventory", "inventory", 176, 166), mock("creative", "creative_inventory/tab_items", 195, 136),
            mock("chest", "generic_54", 176, 168), mock("chest_small", "generic_54", 176, 168), mock("chest_big", "generic_54", 176, 222), mock("containers", "generic_54", 176, 168), mock("shulker", "shulker_box", 176, 167),
            mock("hopper", "hopper", 176, 133), mock("dispenser", "dispenser", 176, 166), mock("crafter", "crafter", 176, 166),
            mock("crafting", "crafting_table", 176, 166), mock("furnace", "furnace", 176, 166), mock("blast_furnace", "blast_furnace", 176, 166),
            mock("smoker", "smoker", 176, 166), mock("anvil", "anvil", 176, 166), mock("enchanting", "enchanting_table", 176, 166),
            mock("smithing", "smithing", 176, 166), mock("grindstone", "grindstone", 176, 166), mock("stonecutter", "stonecutter", 176, 166),
            mock("loom", "loom", 176, 166), mock("cartography", "cartography_table", 176, 166), mock("brewing", "brewing_stand", 176, 166),
            mock("beacon", "beacon", 230, 219), Map.entry("merchant", new Mock("villager", 276, 166, 512)), mock("horse", "horse", 176, 166));

    private Backdrop() {}

    private static Map.Entry<String, Mock> mock(String key, String texture, int w, int h) { return Map.entry(key, new Mock(texture, w, h, 256)); }

    private static Mock of(JsonObject gui) {
        String target = Json.string(gui, "target", "screen");
        if (target.equals("inventory")) return MOCKS.get("inventory");
        if (!target.equals("over")) return null;
        List<String> screens = Json.strings(gui, "screens");
        return screens.isEmpty() ? null : MOCKS.get(screens.getFirst());
    }

    /** x, y, ancho y alto de la pantalla del juego que va debajo, o null. */
    static float[] container(JsonObject gui, float sw, float sh) {
        Mock m = of(gui);
        return m == null ? null : new float[]{((int) sw - m.width) / 2, ((int) sh - m.height) / 2, m.width, m.height};
    }

    /** hidden: las partes del HUD que la gui oculta. */
    static void draw(DrawContext c, JsonObject gui, int sw, int sh, List<String> hidden) {
        String target = Json.string(gui, "target", "screen");
        if (target.equals("hud")) {
            hud(c, sw, sh, hidden);
            return;
        }
        if (target.equals("over") || target.equals("inventory")) c.fillGradient(0, 0, sw, sh, 0xC0101010, 0xD0101010);
        else {
            int dim = Colors.parse(Json.string(gui, "dim", null), 0x99000000);
            if (dim >>> 24 > 0) c.fill(0, 0, sw, sh, dim);
        }
        Mock m = of(gui);
        if (m == null) return;
        Identifier id = Identifier.of("textures/gui/container/" + m.texture + ".png");
        int x = (sw - m.width) / 2, y = (sh - m.height) / 2;
        if (m.texture.equals("generic_54")) {
            c.drawTexture(RenderPipelines.GUI_TEXTURED, id, x, y, 0, 0, 176, m.height - 97, 256, 256);
            c.drawTexture(RenderPipelines.GUI_TEXTURED, id, x, y + m.height - 97, 0, 126, 176, 96, 256, 256);
        } else c.drawTexture(RenderPipelines.GUI_TEXTURED, id, x, y, 0, 0, m.width, m.height, m.sheetWidth, 256);
    }

    private static void sprite(DrawContext c, String name, int x, int y, int w, int h) {
        c.drawGuiTexture(RenderPipelines.GUI_TEXTURED, Identifier.of("hud/" + name), x, y, w, h);
    }

    private static void hud(DrawContext c, int sw, int sh, List<String> hidden) {
        int left = sw / 2 - 91, right = sw / 2 + 91;
        if (!hidden.contains("hotbar")) {
            sprite(c, "hotbar", left, sh - 22, 182, 22);
            sprite(c, "hotbar_selection", left - 1, sh - 23, 24, 23);
        }
        if (!hidden.contains("xp")) {
            sprite(c, "experience_bar_background", left, sh - 29, 182, 5);
            c.enableScissor(left, sh - 29, left + 110, sh - 24);
            sprite(c, "experience_bar_progress", left, sh - 29, 182, 5);
            c.disableScissor();
        }
        for (int i = 0; i < 10; i++) {
            if (!hidden.contains("health")) {
                sprite(c, "heart/container", left + i * 8, sh - 39, 9, 9);
                sprite(c, "heart/full", left + i * 8, sh - 39, 9, 9);
            }
            if (!hidden.contains("food")) {
                sprite(c, "food_empty", right - i * 8 - 9, sh - 39, 9, 9);
                sprite(c, "food_full", right - i * 8 - 9, sh - 39, 9, 9);
            }
        }
        if (!hidden.contains("crosshair")) sprite(c, "crosshair", (sw - 15) / 2, (sh - 15) / 2, 15, 15);
    }
}
