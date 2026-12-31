package com.crissyjuanxd.viciontguis.client.gui.engine;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.component.ComponentType;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.TooltipDisplayComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Unit;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

/** Items dentro de las guis: del juego, los de un plugin tal cual son, o armados en el editor. */
public final class GuiItems {
    /** Qué se lee al pasar el cursor. */
    public enum Tooltip {
        NONE("none", "Nada"), NAME("name", "Solo el nombre"), LORE("lore", "Nombre y lore"),
        FULL("full", "Con todas sus propiedades"), CUSTOM("custom", "Otro texto");

        public final String key, label;
        Tooltip(String key, String label) { this.key = key; this.label = label; }

        public static Tooltip of(String key, Tooltip fallback) {
            for (Tooltip t : values()) if (t.key.equalsIgnoreCase(key)) return t;
            return fallback;
        }
    }

    /** Lo que hace que un item sirva para algo. */
    private static final List<ComponentType<?>> WORKING = List.of(DataComponentTypes.ATTRIBUTE_MODIFIERS, DataComponentTypes.ENCHANTMENTS, DataComponentTypes.STORED_ENCHANTMENTS,
            DataComponentTypes.TOOL, DataComponentTypes.WEAPON, DataComponentTypes.CONSUMABLE, DataComponentTypes.FOOD, DataComponentTypes.EQUIPPABLE, DataComponentTypes.GLIDER,
            DataComponentTypes.DEATH_PROTECTION, DataComponentTypes.BLOCKS_ATTACKS, DataComponentTypes.MAX_DAMAGE, DataComponentTypes.DAMAGE, DataComponentTypes.POTION_CONTENTS);

    /** Lo que el juego escribe debajo del lore. */
    private static final List<ComponentType<?>> HIDEABLE = List.of(DataComponentTypes.ATTRIBUTE_MODIFIERS, DataComponentTypes.ENCHANTMENTS, DataComponentTypes.STORED_ENCHANTMENTS,
            DataComponentTypes.UNBREAKABLE, DataComponentTypes.TRIM, DataComponentTypes.DYED_COLOR, DataComponentTypes.CAN_BREAK, DataComponentTypes.CAN_PLACE_ON,
            DataComponentTypes.POTION_CONTENTS, DataComponentTypes.JUKEBOX_PLAYABLE, DataComponentTypes.FIREWORKS, DataComponentTypes.FIREWORK_EXPLOSION,
            DataComponentTypes.CONTAINER, DataComponentTypes.WRITTEN_BOOK_CONTENT, DataComponentTypes.MAP_ID, DataComponentTypes.INSTRUMENT, DataComponentTypes.BLOCK_ENTITY_DATA);

    private GuiItems() {}

    /**
     * item: lo que guarda el juego de un item ({"id":"...","components":{...}}) o solo su id.
     * item_id, item_model, custom_model_data, item_name, item_lore, item_glint e item_count lo cambian por encima.
     */
    public static ItemStack parse(JsonObject o, UnaryOperator<String> fill) {
        ItemStack stack = ItemStack.EMPTY;
        JsonElement item = o.get("item");
        if (item != null && item.isJsonObject()) stack = decode(item.getAsJsonObject());
        else if (item != null && item.isJsonPrimitive()) stack = byId(fill.apply(item.getAsString()));
        if (stack.isEmpty() && Json.has(o, "item_id")) stack = byId(fill.apply(Json.string(o, "item_id", "")));
        if (stack.isEmpty()) return stack;

        if (Json.has(o, "item_model")) {
            Identifier model = Identifier.tryParse(fill.apply(Json.string(o, "item_model", "")));
            if (model != null && !model.getPath().isEmpty()) stack.set(DataComponentTypes.ITEM_MODEL, model);
        }
        if (Json.has(o, "custom_model_data"))
            stack.set(DataComponentTypes.CUSTOM_MODEL_DATA, new CustomModelDataComponent(List.of((float) Json.integer(o, "custom_model_data", 0)), List.of(), List.of(), List.of()));
        if (Json.has(o, "item_name")) stack.set(DataComponentTypes.CUSTOM_NAME, upright(GuiTexts.parse(fill.apply(Json.string(o, "item_name", "")))));
        if (Json.has(o, "item_lore")) {
            List<Text> lore = new ArrayList<>();
            for (String l : Json.strings(o, "item_lore")) if (lore.size() < LoreComponent.MAX_LORES) lore.add(upright(GuiTexts.parse(fill.apply(l))));
            stack.set(DataComponentTypes.LORE, new LoreComponent(lore));
        }
        if (Json.has(o, "item_glint")) stack.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, Json.flag(o, "item_glint", false));
        if (Json.flag(o, "item_unbreakable", false)) stack.set(DataComponentTypes.UNBREAKABLE, Unit.INSTANCE);
        String props = Json.string(o, "item_props", "");
        if (props.equals("none")) for (ComponentType<?> t : WORKING) stack.remove(t);
        if (!props.isEmpty()) {
            TooltipDisplayComponent hidden = stack.getOrDefault(DataComponentTypes.TOOLTIP_DISPLAY, TooltipDisplayComponent.DEFAULT);
            for (ComponentType<?> t : HIDEABLE) hidden = hidden.with(t, true);
            stack.set(DataComponentTypes.TOOLTIP_DISPLAY, hidden);
        }
        int count = Json.integer(o, "item_count", 0);
        if (count > 0) stack.setCount(Math.min(count, 999));
        return stack;
    }

    // El juego pone en cursiva los nombres y lores puestos a mano
    private static Text upright(Text t) {
        return Text.empty().setStyle(Style.EMPTY.withItalic(false)).append(t);
    }

    private static ItemStack byId(String id) {
        Identifier i = Identifier.tryParse(id);
        return i == null ? ItemStack.EMPTY : new ItemStack(Registries.ITEM.get(i));
    }

    public static ItemStack decode(JsonObject json) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null) return ItemStack.EMPTY;
        return ItemStack.CODEC.parse(client.world.getRegistryManager().getOps(JsonOps.INSTANCE), json)
                .resultOrPartial(e -> System.err.println("ViciontGuis: item que no se pudo leer: " + e)).orElse(ItemStack.EMPTY);
    }

    public static JsonElement encode(ItemStack stack) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || stack.isEmpty()) return null;
        return ItemStack.CODEC.encodeStart(client.world.getRegistryManager().getOps(JsonOps.INSTANCE), stack).result().orElse(null);
    }

    public static List<Text> tooltip(ItemStack stack, Tooltip mode) {
        if (stack.isEmpty()) return List.of();
        return switch (mode) {
            case NAME -> List.of(name(stack));
            case LORE -> {
                List<Text> list = new ArrayList<>();
                list.add(name(stack));
                LoreComponent lore = stack.get(DataComponentTypes.LORE);
                if (lore != null) list.addAll(lore.styledLines());
                yield list;
            }
            case FULL -> Screen.getTooltipFromItem(MinecraftClient.getInstance(), stack);
            default -> List.of();
        };
    }

    private static Text name(ItemStack stack) {
        return stack.getFormattedName();
    }
}
