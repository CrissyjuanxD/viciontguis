package com.crissyjuanxd.viciontguis.client.editor;

import com.crissyjuanxd.viciontguis.client.gui.engine.GuiTextures;
import com.crissyjuanxd.viciontguis.client.mixin.TextureManagerAccessor;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;

/** Todas las texturas que tiene cargadas el juego: del texture pack, de los mods y las normales. */
final class TexturePopup extends Popup {
    private static final int CELL = 44, LOADS_PER_FRAME = 4;
    private static String lastFolder = "", lastSearch = "";

    private final Consumer<Identifier> done;
    private final Map<String, List<Identifier>> folders = new TreeMap<>(Comparator.<String>comparingInt(f -> f.startsWith("minecraft:") ? 1 : 0).thenComparing(f -> f));
    private final List<Identifier> all = new ArrayList<>();
    private List<Identifier> shown = List.of();
    private List<String> folderNames = List.of();
    private final Set<Identifier> loaded = new HashSet<>();
    private final String now;
    private String filterKey;

    TexturePopup(String now, Consumer<Identifier> done) {
        super("Elegir textura", 520, 320);
        this.now = now == null ? "" : now;
        this.done = done;
        for (Identifier id : EditorScreen.mc().getResourceManager().findResources("textures", i -> i.getPath().endsWith(".png")).keySet()) {
            all.add(id);
            folders.computeIfAbsent(folder(id), k -> new ArrayList<>()).add(id);
        }
        all.sort(Comparator.comparing(Identifier::toString));
        folders.values().forEach(l -> l.sort(Comparator.comparing(Identifier::toString)));
        folderNames = new ArrayList<>(folders.keySet());
        Identifier current = Identifier.tryParse(this.now);
        if (current != null && current.getPath().startsWith("textures/") && folders.containsKey(folder(current)) && lastSearch.isEmpty()) lastFolder = folder(current);
        if (!folders.containsKey(lastFolder)) lastFolder = "";
    }

    private static String folder(Identifier id) {
        String p = id.getPath().substring("textures/".length());
        int cut = p.lastIndexOf('/');
        return id.getNamespace() + ":" + (cut < 0 ? "" : p.substring(0, cut));
    }

    static String name(Identifier id) {
        String p = id.getPath();
        return p.substring(p.lastIndexOf('/') + 1).replace(".png", "");
    }

    @Override
    void draw(Ui ui) {
        int top = y + 20, left = x + 6, listW = 150;
        lastSearch = ui.field("tex/buscar", lastSearch, left, top, listW, 13, "Buscar en todas...");
        filter();

        int at = ui.beginScroll("tex/carpetas", left, top + 17, listW, y + h - 6 - top - 17), line = at;
        for (String f : folderNames) {
            if (ui.visible(line, 12)) {
                boolean on = lastSearch.isBlank() && f.equals(lastFolder), over = ui.hover(left, line, listW - 5, 12);
                if (on || over) ui.fill(left, line, listW - 5, 12, on ? 0xFF3C1F63 : Ui.LIGHT);
                ui.text(f.replace("minecraft:", ""), left + 3, line + 2, listW - 34, on || over ? Ui.TEXT : f.startsWith("minecraft:") ? Ui.SOFT : 0xFFD9B8FF);
                String n = String.valueOf(folders.get(f).size());
                ui.text(n, left + listW - 8 - ui.width(n), line + 2, Ui.FAINT);
                if (ui.press(left, line, listW - 5, 12)) {
                    lastFolder = f;
                    lastSearch = "";
                    ui.scrollTo("tex/rejilla", 0);
                }
            }
            line += 12;
        }
        ui.endScroll("tex/carpetas", at, line);

        int gx = left + listW + 6, gw = x + w - 6 - gx, columns = Math.max(1, (gw - 4) / CELL);
        at = ui.beginScroll("tex/rejilla", gx, top, gw, y + h - 6 - top);
        int budget = LOADS_PER_FRAME;
        for (int i = 0; i < shown.size(); i++) {
            int cx = gx + i % columns * CELL, cy = at + i / columns * (CELL + 8);
            if (!ui.visible(cy, CELL + 8)) continue;
            budget = cell(ui, shown.get(i), cx, cy, budget);
        }
        if (shown.isEmpty()) ui.text("No hay ninguna con ese nombre", gx + 8, at + 8, Ui.FAINT);
        ui.endScroll("tex/rejilla", at, at + (shown.size() + columns - 1) / columns * (CELL + 8));
    }

    private void filter() {
        String find = lastSearch.trim().toLowerCase(Locale.ROOT), key = find.isEmpty() ? "/" + lastFolder : find;
        if (key.equals(filterKey)) return;
        filterKey = key;
        shown = find.isEmpty() ? lastFolder.isEmpty() ? all : folders.get(lastFolder) : all.stream().filter(i -> i.toString().contains(find)).limit(3000).toList();
    }

    private int cell(Ui ui, Identifier id, int cx, int cy, int budget) {
        boolean over = ui.hover(cx, cy, CELL - 3, CELL + 5), on = id.toString().equals(now);
        ui.box(cx, cy, CELL - 3, CELL + 5, over ? Ui.LIGHT : 0xFF1A1224, on ? Ui.ACCENT : over ? 0xFF7A52AE : 0xFF33224B);
        ColorPopup.checker(ui, cx + 3, cy + 3, CELL - 9, CELL - 9);
        var textures = ((TextureManagerAccessor) EditorScreen.mc().getTextureManager()).viciontguis$textures();
        if (!textures.containsKey(id)) {
            // Se cargan unas pocas por fotograma, para que no dé tirones
            if (budget <= 0) return 0;
            budget--;
            loaded.add(id);
        }
        GuiTextures.Info info = GuiTextures.info(id);
        float k = Math.min((CELL - 9f) / info.frameWidth, (CELL - 9f) / info.frameHeight), tw = info.frameWidth * k, th = info.frameHeight * k;
        GuiTextures.draw(ui.c, id, cx + 3 + (CELL - 9 - tw) / 2, cy + 3 + (CELL - 9 - th) / 2, tw, th, -1);
        ui.text(name(id), cx + 3, cy + CELL - 4, CELL - 8, over ? Ui.TEXT : Ui.SOFT);
        if (info.animated()) Icon.PLAY.draw(ui.c, cx + CELL - 14, cy + 4, Ui.ACCENT);
        if (over) ui.hint(id + "\n" + info.frameWidth + " x " + info.frameHeight + (info.animated() ? ", animada: " + info.frameCount() + " cuadros" : ""));
        if (ui.press(cx, cy, CELL - 3, CELL + 5)) {
            Ui.click();
            loaded.remove(id);
            close();
            done.accept(id);
        }
        return budget;
    }

    @Override
    void removed() {
        // Las que solo se miraron se sueltan, para no llenar la memoria de la tarjeta gráfica. En el próximo
        // fotograma, que este todavía las tiene que dibujar
        var manager = EditorScreen.mc().getTextureManager();
        EditorScreen.mc().send(() -> loaded.forEach(manager::destroyTexture));
    }
}
