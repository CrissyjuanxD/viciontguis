package com.crissyjuanxd.viciontguis.client.gui.engine;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

/** Lo que hay en las ranuras custom del jugador. Manda el plugin: aquí solo se guarda para dibujarlo. */
public final class SlotStore {
    private static final Map<String, ItemStack> ITEMS = new HashMap<>();

    private SlotStore() {}

    public static ItemStack get(String id) {
        return id == null ? ItemStack.EMPTY : ITEMS.getOrDefault(id, ItemStack.EMPTY);
    }

    public static void read(JsonObject slots) {
        for (Map.Entry<String, JsonElement> e : slots.entrySet()) {
            ItemStack stack = e.getValue().isJsonObject() ? GuiItems.decode(e.getValue().getAsJsonObject()) : ItemStack.EMPTY;
            if (stack.isEmpty()) ITEMS.remove(e.getKey());
            else ITEMS.put(e.getKey(), stack);
        }
    }

    public static void clear() { ITEMS.clear(); }
}
