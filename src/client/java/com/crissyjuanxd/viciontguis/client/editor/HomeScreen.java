package com.crissyjuanxd.viciontguis.client.editor;

import net.minecraft.client.gui.screen.Screen;

import java.util.List;

/** La portada del editor. */
final class HomeScreen extends EditorScreen {
    private static final int TOP = 22;
    private static int current;

    private final List<Tab> tabs = List.of(new GuisTab(this), new KeysTab(this), new VarsTab(this), new SlotsTab(this), new ItemsTab(this), new OptionsTab(this));
    private static final Icon[] ICONS = {Icon.SCREEN, Icon.KEY, Icon.VAR, Icon.SLOT, Icon.ITEM, Icon.PLUGIN};

    HomeScreen(Screen parent) {
        super("ViciontGuis", parent);
        EditorData.refresh();
    }

    @Override
    void draw(Ui ui) {
        ui.fill(0, 0, ui.w, ui.h, 0xFF110A19);
        ui.fill(0, 0, ui.w, TOP - 1, 0xFF170E24);
        ui.fill(0, TOP - 1, ui.w, 1, Ui.EDGE);
        if (ui.icon(Icon.CLOSE, 3, 3, 15, false, "Cerrar")) close();
        ui.text("Viciont", 25, 7, 0xFFD07BFF);
        ui.text("Guis", 25 + ui.width("Viciont"), 7, Ui.TEXT);
        int x = 100, each = Math.min(84, (ui.w - x - 24) / tabs.size());
        for (int i = 0; i < tabs.size(); i++) {
            Tab t = tabs.get(i);
            t.sync();
            if (ui.button(ICONS[i], (t.dirty ? "* " : "") + t.label, x + i * each, 3, each - 3, 15, i == current, null)) current = i;
        }
        if (ui.icon(Icon.REFRESH, ui.w - 18, 3, 15, false, "Volver a leer todo del server")) EditorData.refresh();
        if (EditorData.catalog == null) {
            ui.center("Cargando...", 0, ui.h / 2, ui.w, Ui.SOFT);
            return;
        }
        tabs.get(current).draw(ui, 0, TOP, ui.w, ui.h - TOP);
    }

    @Override
    public void close() {
        Tab t = null;
        for (Tab x : tabs) if (x.dirty) t = x;
        if (t == null) {
            goBack();
            return;
        }
        current = tabs.indexOf(t);
        Tab d = t;
        open(new ConfirmPopup("Hay cambios sin guardar", "En la pestaña " + t.label + " hay cambios que no se han guardado.", "Guardar", d::save, "Salir sin guardar", this::goBack));
    }
}
