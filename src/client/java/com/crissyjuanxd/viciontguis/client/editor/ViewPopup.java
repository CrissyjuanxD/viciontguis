package com.crissyjuanxd.viciontguis.client.editor;

import java.util.List;

/** Las ayudas del lienzo: cuadrícula, imanes, fondo y la ventana que se imita. */
final class ViewPopup extends Popup {
    private static final String[] BACKS = {"El mundo", "Liso", "Cuadros"};

    private final Canvas canvas;

    ViewPopup(int x, int y, Canvas canvas) {
        super(null, 200, 193);
        this.x = x;
        this.y = y;
        this.canvas = canvas;
        light = true;
    }

    @Override
    void draw(Ui ui) {
        int left = x + 7, row = y + 7, width = w - 14;
        boolean grid = ui.flag("Cuadrícula", Prefs.grid, left, row, width, "Líneas para centrar y alinear. Tecla G");
        ui.text("Cada", left + 8, row + 17, Ui.FAINT);
        int size = Math.round(ui.slider("ver/cuadro", Prefs.gridSize, 2, 50, left + 40, row + 15, width - 70));
        ui.text(String.valueOf(size), left + width - 22, row + 17, Ui.SOFT);
        boolean centers = ui.flag("Líneas del centro", Prefs.centers, left, row + 29, width, null);
        boolean snapGrid = ui.flag("Pegar a la cuadrícula", Prefs.snapGrid, left, row + 44, width, "Al mover, salta de línea en línea");
        boolean snapObjects = ui.flag("Pegar a otros objetos", Prefs.snapObjects, left, row + 59, width, "Al mover, se alinea solo con los demás y con los bordes. Con Ctrl no se pega");
        boolean vanilla = ui.flag("Ver lo del juego", Prefs.vanilla, left, row + 74, width, "El inventario, el cofre o el HUD que habrá debajo");
        boolean motion = ui.flag("Animaciones en marcha", Prefs.motion, left, row + 89, width, "Quítalas para que los objetos se queden quietos mientras los mueves");
        row += 15;
        ui.text("Fondo", left, row + 94, Ui.SOFT);
        int back = ui.tabs(BACKS, Math.clamp(Prefs.back, 0, 2), left + 36, row + 91, 48, 13);
        ui.text("Verla como en", left, row + 112, Ui.SOFT);
        if (ui.button(null, name(canvas.window), left + 78, row + 109, width - 78, 14, false, "Para comprobar que se vea bien en otras pantallas"))
            screen.open(ListPopup.one(left + 78, row + 124, width - 78, windows(), null, k -> {
                canvas.window = parse(k);
                canvas.fit();
            }));
        if (ui.button(null, "Ajustar a la vista", left, row + 129, width, 14, false, "Tecla F")) canvas.fit();
        ui.text("Rueda: acercar. Rueda pulsada o espacio: mover.", left, row + 149, width, Ui.FAINT);
        if (grid != Prefs.grid || size != Prefs.gridSize || centers != Prefs.centers || snapGrid != Prefs.snapGrid || snapObjects != Prefs.snapObjects || vanilla != Prefs.vanilla || motion != Prefs.motion || back != Prefs.back) {
            Prefs.grid = grid;
            Prefs.gridSize = size;
            Prefs.centers = centers;
            Prefs.snapGrid = snapGrid;
            Prefs.snapObjects = snapObjects;
            Prefs.vanilla = vanilla;
            Prefs.motion = motion;
            Prefs.back = back;
        }
    }

    @Override
    void removed() { Prefs.save(); }

    static int[] mine() {
        var w = EditorScreen.mc().getWindow();
        return new int[]{w.getFramebufferWidth(), w.getFramebufferHeight(), w.getScaleFactor()};
    }

    private static List<ListPopup.Option> windows() {
        return List.of(new ListPopup.Option("mine", "Mi ventana"), new ListPopup.Option("1920x1080x3", "1920x1080, escala 3"), new ListPopup.Option("1920x1080x2", "1920x1080, escala 2"),
                new ListPopup.Option("1920x1080x4", "1920x1080, escala 4"), new ListPopup.Option("1366x768x2", "1366x768, escala 2"), new ListPopup.Option("1366x768x3", "1366x768, escala 3"),
                new ListPopup.Option("2560x1440x4", "2560x1440, escala 4"), new ListPopup.Option("3840x2160x6", "3840x2160, escala 6"), new ListPopup.Option("2560x1080x4", "Panorámica, escala 4"), new ListPopup.Option("854x480x2", "Ventana pequeña"));
    }

    private static int[] parse(String key) {
        if (key.equals("mine")) return mine();
        String[] p = key.split("x");
        return new int[]{Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2])};
    }

    static String name(int[] w) { return w[0] + "x" + w[1] + " (" + w[2] + ")"; }
}
