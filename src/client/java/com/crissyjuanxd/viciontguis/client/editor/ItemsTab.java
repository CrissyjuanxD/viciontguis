package com.crissyjuanxd.viciontguis.client.editor;

import com.crissyjuanxd.viciontguis.client.gui.engine.GuiItems;
import com.crissyjuanxd.viciontguis.client.gui.engine.Json;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;

/** Items propios: se arman aquí y sirven en las guis, y también se pueden dar de verdad con el comando. */
final class ItemsTab extends Tab {
    private List<JsonObject> items = new ArrayList<>();
    /** Cada item ya armado, por su JSON: hacerlo en cada fotograma sería caro. */
    private final Map<String, ItemStack> built = new HashMap<>();
    private int chosen = -1;

    ItemsTab(HomeScreen home) { super(home, "Items"); }

    @Override
    void load() {
        items = copies("my_items");
        chosen = Math.min(chosen, items.size() - 1);
    }

    @Override
    void save() { send("items_save", "items", items); }

    private ItemStack stack(JsonObject item) {
        JsonObject s = Json.object(item, "stack");
        if (s == null) return ItemStack.EMPTY;
        if (built.size() > 500) built.clear();
        return built.computeIfAbsent(s.toString(), k -> GuiItems.decode(s));
    }

    /** Vuelve a armar el item con lo que dice el formulario, encima del item del que se partió. */
    private void rebuild(JsonObject item) {
        JsonObject look = Json.object(item, "look") == null ? new JsonObject() : Json.object(item, "look").deepCopy();
        look.add("item", item.get("from") == null ? item.get("stack") : item.get("from"));
        ItemStack s = GuiItems.parse(look, UnaryOperator.identity());
        JsonElement json = GuiItems.encode(s);
        if (json != null) item.add("stack", json);
        dirty = true;
    }

    @Override
    void draw(Ui ui, int x, int y, int w, int h) {
        int left = 230, columns = (left - 14) / 24, top = ui.beginScroll("items", x, y + 4, left, h - 27);
        for (int i = 0; i <= items.size(); i++) {
            int cx = x + 7 + i % columns * 24, cy = top + 2 + i / columns * 24;
            if (i == items.size()) {
                if (ui.icon(Icon.PLUS, cx, cy, 22, false, "Crear un item")) home.open(new ItemPopup(this::create));
                break;
            }
            JsonObject item = items.get(i);
            boolean over = ui.hover(cx, cy, 22, 22);
            ui.box(cx, cy, 22, 22, i == chosen ? 0xFF3C1F63 : over ? Ui.LIGHT : 0xFF180F24, i == chosen || over ? Ui.ACCENT : 0xFF33224B);
            ui.c.drawItem(stack(item), cx + 3, cy + 3);
            if (over) ui.hint(Json.string(item, "id", ""));
            if (ui.press(cx, cy, 22, 22)) {
                Ui.click();
                chosen = i;
            }
        }
        ui.endScroll("items", top, top + (items.size() / columns + 1) * 24 + 4);
        ui.fill(x + left, y, 1, h, Ui.EDGE);
        if (chosen >= 0 && chosen < items.size()) form(ui, items.get(chosen), x + left + 10, y + 6, w - left - 20, h - 30);
        else ui.wrapped("Crea items con su nombre, lore y modelo. Luego los pones en una gui, o te los das con\n/viciontguis item <id> <cantidad>", x + left + 14, y + 10, w - left - 30, Ui.FAINT);
        footer(ui, x + 8, y + h - 19, "");
    }

    private void create(String id, ItemStack stack, JsonObject json) {
        JsonElement from = json != null ? json : GuiItems.encode(stack);
        if (from == null) return;
        JsonObject item = new JsonObject();
        String base = id.substring(id.indexOf(':') + 1).toLowerCase().replaceAll("[^a-z0-9_]", "_"), name = base;
        for (int n = 2; ; n++) {
            String wanted = name;
            if (items.stream().noneMatch(x -> Json.string(x, "id", "").equals(wanted))) break;
            name = base + "_" + n;
        }
        item.addProperty("id", name.isBlank() ? "item_" + UUID.randomUUID().toString().substring(0, 4) : name);
        item.add("from", from.deepCopy());
        item.add("stack", from.deepCopy());
        item.add("look", new JsonObject());
        items.add(item);
        chosen = items.size() - 1;
        dirty = true;
    }

    private void form(Ui ui, JsonObject item, int x, int y, int w, int h) {
        JsonObject look = Json.object(item, "look");
        if (look == null) item.add("look", look = new JsonObject());
        JsonObject o = look;
        ItemStack s = stack(item);
        ui.box(x, y, 40, 40, 0xFF180F24, Ui.EDGE);
        var m = ui.c.getMatrices();
        m.pushMatrix();
        m.translate(x + 4, y + 4);
        m.scale(2f, 2f);
        ui.c.drawItem(s, 0, 0);
        m.popMatrix();
        ui.text("Id", x + 48, y + 4, Ui.SOFT);
        String id = Json.string(item, "id", ""), typed = ui.field("item/id", id, x + 66, y, 130, 14, "mi_item");
        if (!typed.equals(id)) {
            item.addProperty("id", typed.toLowerCase().replaceAll("[^a-z0-9_]", "_"));
            dirty = true;
        }
        if (ui.button(null, Registries.ITEM.getId(s.getItem()).getPath(), x + 48, y + 20, 148, 14, false, "Cambiar el item de base"))
            home.open(new ItemPopup((n, stack, json) -> {
                item.add("from", json != null ? json : GuiItems.encode(stack));
                rebuild(item);
            }));
        if (ui.button(Icon.TRASH, "Quitar", x + w - 64, y, 62, 14, false, null)) {
            items.remove(item);
            chosen = -1;
            dirty = true;
            return;
        }
        int row = y + 50;
        row = text(ui, item, o, "Nombre", "item_name", "el normal. &d color, &l negrita", x, row, w);
        ui.text("Lore", x, row + 4, Ui.SOFT);
        String lore = String.join("\n", Json.strings(o, "item_lore")), next = ui.rich("item/lore", lore, x + 60, row, w - 62, 57, "Una línea por renglón", true);
        if (!next.equals(lore)) {
            Doc.put(o, "item_lore", next.isEmpty() ? null : Fields.strings(List.of(next.split("\n", -1))));
            rebuild(item);
        }
        row += 62;
        row = text(ui, item, o, "Modelo", "item_model", "de tu texture pack: viciont:mi_modelo", x, row, w);
        row = text(ui, item, o, "Model data", "custom_model_data", "un número, si tu pack lo usa", x, row, w);
        boolean glint = Json.flag(o, "item_glint", false), on = ui.flag("Brillo de encantado", glint, x, row, 160, null);
        if (on != glint) {
            if (on) o.addProperty("item_glint", true);
            else o.remove("item_glint");
            rebuild(item);
        }
        boolean strong = Json.flag(o, "item_unbreakable", false);
        if (ui.flag("Irrompible", strong, x + 180, row, 110, null) != strong) {
            if (strong) o.remove("item_unbreakable");
            else o.addProperty("item_unbreakable", true);
            rebuild(item);
        }
        row += 20;
        ui.text("Qué hace", x, row + 4, 58, Ui.SOFT);
        List<String> modes = List.of("", "hidden", "none");
        int props = Math.max(0, modes.indexOf(Json.string(o, "item_props", ""))), picked = ui.tabs(new String[]{"Lo del item", "Igual, sin verse", "Nada, de adorno"}, props, x + 60, row, 106, 14);
        if (picked != props) {
            if (picked == 0) o.remove("item_props");
            else o.addProperty("item_props", modes.get(picked));
            rebuild(item);
        }
        ui.wrapped(picked == 0 ? "Se ven y funcionan: daño, encantamientos, comida..." : picked == 1 ? "Funcionan igual, pero al pasar el cursor solo se lee el nombre y el lore." : "No pega, no se come ni se equipa: es un item de adorno.", x + 60, row + 18, w - 62, Ui.FAINT);
        ui.wrapped("Para darlo: /viciontguis item " + Json.string(item, "id", "") + " 1", x, row + 42, w, Ui.FAINT);
    }

    private int text(Ui ui, JsonObject item, JsonObject o, String label, String key, String placeholder, int x, int row, int w) {
        ui.text(label, x, row + 4, 56, Ui.SOFT);
        String now = Json.string(o, key, ""), typed = key.equals("item_name") ? ui.rich("item/" + key, now, x + 60, row, w - 62, 14, placeholder, false) : ui.field("item/" + key, now, x + 60, row, w - 62, 14, placeholder);
        if (!typed.equals(now)) {
            if (typed.isEmpty()) o.remove(key);
            else o.addProperty(key, typed);
            rebuild(item);
        }
        return row + 18;
    }
}
