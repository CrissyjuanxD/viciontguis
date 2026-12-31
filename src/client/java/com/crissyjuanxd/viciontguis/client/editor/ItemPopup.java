package com.crissyjuanxd.viciontguis.client.editor;

import com.crissyjuanxd.viciontguis.client.gui.engine.GuiItems;
import com.google.gson.JsonObject;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Los items del juego, los de cada plugin, los hechos en el editor y los que se llevan encima. */
final class ItemPopup extends Popup {
    interface Done {
        /** json: el item tal cual, o null si es uno normal del juego. */
        void pick(String id, ItemStack stack, JsonObject json);
    }

    private static final int CELL = 20;
    private static final String VANILLA = "Del juego", MINE = "Mis items", BAG = "Mi inventario";
    private static String group = VANILLA, search = "";

    private final Done done;
    private final List<String> groups = new ArrayList<>();
    private List<EditorData.Item> shown = List.of();
    private String key;

    ItemPopup(Done done) {
        super("Elegir item", 460, 300);
        this.done = done;
        groups.add(VANILLA);
        groups.add(MINE);
        groups.add(BAG);
        if (EditorData.catalog != null) for (var g : EditorData.catalog.getAsJsonArray("items")) groups.add(g.getAsString());
        if (!groups.contains(group)) group = VANILLA;
    }

    private List<EditorData.Item> source() {
        return switch (group) {
            case VANILLA -> Registries.ITEM.stream().map(i -> new EditorData.Item(Registries.ITEM.getId(i).toString(), new ItemStack(i), null)).filter(i -> !i.stack().isEmpty()).toList();
            case MINE -> EditorData.myItems();
            case BAG -> {
                List<EditorData.Item> list = new ArrayList<>();
                var inventory = EditorScreen.mc().player.getInventory();
                for (int i = 0; i < inventory.size(); i++) {
                    ItemStack s = inventory.getStack(i);
                    if (!s.isEmpty() && GuiItems.encode(s) instanceof JsonObject j) list.add(new EditorData.Item(Registries.ITEM.getId(s.getItem()).toString(), s.copy(), j));
                }
                yield list;
            }
            default -> EditorData.items(group);
        };
    }

    @Override
    void draw(Ui ui) {
        int top = y + 20, left = x + 6, listW = 110;
        int at = ui.beginScroll("item/grupos", left, top, listW, y + h - 6 - top), line = at;
        for (String g : groups) {
            if (ui.button(g.equals(VANILLA) ? Icon.ITEM : g.equals(MINE) ? Icon.EDIT : g.equals(BAG) ? Icon.CHEST : Icon.PLUGIN, g, left, line, listW - 6, 15, g.equals(group), null)) {
                group = g;
                ui.scrollTo("item/rejilla", 0);
            }
            line += 17;
        }
        ui.endScroll("item/grupos", at, line);

        int gx = left + listW + 4, gw = x + w - 6 - gx;
        search = ui.field("item/buscar", search, gx, top, gw, 13, "Buscar por nombre o id...");
        String find = search.trim().toLowerCase(Locale.ROOT);
        List<EditorData.Item> all = null;
        if (!(group + "/" + find).equals(key)) {
            all = source();
            if (all != null) {
                key = group + "/" + find;
                shown = find.isEmpty() ? all : all.stream().filter(i -> (i.id() + " " + i.stack().getName().getString()).toLowerCase(Locale.ROOT).contains(find)).toList();
            } else shown = List.of();
        }
        int gy = top + 18, columns = Math.max(1, (gw - 6) / CELL);
        at = ui.beginScroll("item/rejilla", gx, gy, gw, y + h - 6 - gy);
        for (int i = 0; i < shown.size(); i++) {
            int cx = gx + i % columns * CELL, cy = at + i / columns * CELL;
            if (!ui.visible(cy, CELL)) continue;
            EditorData.Item it = shown.get(i);
            boolean over = ui.hover(cx, cy, CELL - 1, CELL - 1);
            ui.box(cx, cy, CELL - 1, CELL - 1, over ? 0xFF3C2A55 : 0xFF1A1224, over ? Ui.ACCENT : 0xFF33224B);
            ui.c.drawItem(it.stack(), cx + 1, cy + 1);
            if (over) ui.hint(it.stack().getName().getString() + "\n" + it.id());
            if (ui.press(cx, cy, CELL - 1, CELL - 1)) {
                Ui.click();
                close();
                done.pick(it.id(), it.stack(), it.json());
            }
        }
        if (shown.isEmpty()) ui.text(key == null ? "Pidiendo los items al plugin..." : group.equals(MINE) && find.isEmpty() ? "Todavía no hay. Se crean en la pestaña Items." : "No hay ninguno", gx + 6, at + 8, Ui.FAINT);
        ui.endScroll("item/rejilla", at, at + (shown.size() + columns - 1) / columns * CELL);
    }
}
