package com.crissyjuanxd.viciontguis.client.gui;

import com.crissyjuanxd.viciontguis.client.gui.engine.Json;
import com.google.gson.JsonObject;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.advancement.AdvancementsScreen;
import net.minecraft.client.gui.screen.ingame.AnvilScreen;
import net.minecraft.client.gui.screen.ingame.BeaconScreen;
import net.minecraft.client.gui.screen.ingame.BlastFurnaceScreen;
import net.minecraft.client.gui.screen.ingame.BrewingStandScreen;
import net.minecraft.client.gui.screen.ingame.CartographyTableScreen;
import net.minecraft.client.gui.screen.ingame.CrafterScreen;
import net.minecraft.client.gui.screen.ingame.CraftingScreen;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.EnchantmentScreen;
import net.minecraft.client.gui.screen.ingame.FurnaceScreen;
import net.minecraft.client.gui.screen.ingame.Generic3x3ContainerScreen;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.gui.screen.ingame.GrindstoneScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.HopperScreen;
import net.minecraft.client.gui.screen.ingame.HorseScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.screen.ingame.LoomScreen;
import net.minecraft.client.gui.screen.ingame.MerchantScreen;
import net.minecraft.client.gui.screen.ingame.ShulkerBoxScreen;
import net.minecraft.client.gui.screen.ingame.SmithingScreen;
import net.minecraft.client.gui.screen.ingame.SmokerScreen;
import net.minecraft.client.gui.screen.ingame.StonecutterScreen;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Los nombres con los que una gui dice encima de qué pantallas del juego va. */
public final class GameScreens {
    public static final Map<String, String> LABELS = new LinkedHashMap<>();
    /** Las que solo tienen ranuras: esas se pueden rediseñar enteras. */
    public static final List<String> REPLACEABLE = List.of("inventory", "chest_small", "chest_big", "shulker", "hopper", "dispenser", "crafting");

    private static final Map<Class<?>, String> CLASSES = new LinkedHashMap<>();

    private GameScreens() {}

    private static void add(Class<?> type, String key, String label) {
        CLASSES.put(type, key);
        LABELS.put(key, label);
    }

    static {
        add(InventoryScreen.class, "inventory", "Inventario");
        add(CreativeInventoryScreen.class, "creative", "Inventario creativo");
        add(GenericContainerScreen.class, "chest", "Cualquier cofre");
        LABELS.put("chest_small", "Cofre");
        LABELS.put("chest_big", "Cofre doble");
        add(ShulkerBoxScreen.class, "shulker", "Shulker");
        add(HopperScreen.class, "hopper", "Tolva");
        add(Generic3x3ContainerScreen.class, "dispenser", "Dispensador");
        add(CrafterScreen.class, "crafter", "Crafteador");
        add(CraftingScreen.class, "crafting", "Mesa de crafteo");
        add(FurnaceScreen.class, "furnace", "Horno");
        add(BlastFurnaceScreen.class, "blast_furnace", "Alto horno");
        add(SmokerScreen.class, "smoker", "Ahumador");
        add(AnvilScreen.class, "anvil", "Yunque");
        add(EnchantmentScreen.class, "enchanting", "Mesa de encantamientos");
        add(SmithingScreen.class, "smithing", "Mesa de herrería");
        add(GrindstoneScreen.class, "grindstone", "Afiladora");
        add(StonecutterScreen.class, "stonecutter", "Cortapiedras");
        add(LoomScreen.class, "loom", "Telar");
        add(CartographyTableScreen.class, "cartography", "Mesa de cartografía");
        add(BrewingStandScreen.class, "brewing", "Soporte para pociones");
        add(BeaconScreen.class, "beacon", "Faro");
        add(MerchantScreen.class, "merchant", "Aldeano");
        add(HorseScreen.class, "horse", "Caballo");
        add(GameMenuScreen.class, "pause", "Menú de pausa");
        add(DeathScreen.class, "death", "Pantalla de muerte");
        add(ChatScreen.class, "chat", "Chat");
        add(AdvancementsScreen.class, "advancements", "Logros");
        LABELS.put("containers", "Todos los inventarios");
    }

    /** Los nombres que le tocan a una pantalla; ninguno si no se puede poner nada encima. */
    public static List<String> keys(Screen screen) {
        if (screen instanceof ContainerGuiScreen g) return g.keys();
        if (screen instanceof GenericContainerScreen chest) return List.of("chest", chest.getScreenHandler().getRows() > 3 ? "chest_big" : "chest_small", "containers");
        for (Map.Entry<Class<?>, String> e : CLASSES.entrySet())
            if (e.getKey().isInstance(screen)) return screen instanceof HandledScreen<?> ? List.of(e.getValue(), "containers") : List.of(e.getValue());
        return screen instanceof HandledScreen<?> ? List.of("containers") : List.of();
    }

    /** title_match: solo si el título de la pantalla contiene ese texto. */
    public static boolean matches(Screen screen, List<String> names, JsonObject gui) {
        boolean any = false;
        for (String k : keys(screen)) any |= names.contains(k);
        if (!any) return false;
        String title = Json.string(gui, "title_match", "");
        return title.isBlank() || screen.getTitle().getString().toLowerCase().contains(title.trim().toLowerCase());
    }
}
