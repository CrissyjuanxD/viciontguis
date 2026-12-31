package com.crissyjuanxd.viciontguis.client.gui;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.util.Identifier;

import java.util.LinkedHashMap;
import java.util.Map;

/** Partes del HUD del juego que una gui puede ocultar, para poner la suya en su lugar. */
public final class HudParts {
    public static final Map<String, String> LABELS = new LinkedHashMap<>();

    private HudParts() {}

    public static void init() {
        part("health", "Corazones", VanillaHudElements.HEALTH_BAR);
        part("food", "Comida", VanillaHudElements.FOOD_BAR);
        part("armor", "Armadura", VanillaHudElements.ARMOR_BAR);
        part("air", "Burbujas de aire", VanillaHudElements.AIR_BAR);
        part("mount", "Vida de la montura", VanillaHudElements.MOUNT_HEALTH);
        part("xp", "Barra de experiencia", VanillaHudElements.INFO_BAR);
        part("level", "Nivel", VanillaHudElements.EXPERIENCE_LEVEL);
        part("hotbar", "Barra de items", VanillaHudElements.HOTBAR);
        part("item_name", "Nombre del item en la mano", VanillaHudElements.HELD_ITEM_TOOLTIP);
        part("crosshair", "Mira", VanillaHudElements.CROSSHAIR);
        part("effects", "Efectos", VanillaHudElements.STATUS_EFFECTS);
        part("bossbar", "Barra de jefe", VanillaHudElements.BOSS_BAR);
        part("scoreboard", "Scoreboard", VanillaHudElements.SCOREBOARD);
        part("actionbar", "Mensaje sobre la barra", VanillaHudElements.OVERLAY_MESSAGE);
        part("title", "Títulos", VanillaHudElements.TITLE_AND_SUBTITLE);
        part("tab", "Lista de jugadores", VanillaHudElements.PLAYER_LIST);
    }

    private static void part(String key, String label, Identifier element) {
        LABELS.put(key, label);
        HudElementRegistry.replaceElement(element, before -> (context, counter) -> {
            if (!OverlayManager.hudHidden(key)) before.render(context, counter);
        });
    }
}
