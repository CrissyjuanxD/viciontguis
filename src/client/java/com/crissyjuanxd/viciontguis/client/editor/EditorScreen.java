package com.crissyjuanxd.viciontguis.client.editor;

import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.Window;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/** Lo que comparten las pantallas del editor: su propia escala, las ventanas y los avisos. */
abstract class EditorScreen extends Screen {
    private static final int MIN_W = 640, MIN_H = 360, NOTICE_MS = 3500;

    protected final Ui ui = new Ui();
    protected final Screen parent;
    private final List<Popup> popups = new ArrayList<>();
    private float factor = 1f;
    private static String notice;
    private static boolean noticeOk;
    private static long noticeAt;

    EditorScreen(String title, Screen parent) {
        super(Text.literal(title));
        this.parent = parent;
    }

    static void notice(boolean ok, String text) {
        notice = text;
        noticeOk = ok;
        noticeAt = net.minecraft.util.Util.getMeasuringTimeMs();
    }

    abstract void draw(Ui ui);

    /** Teclas cuando no se está escribiendo. */
    boolean shortcut(KeyInput input) { return false; }

    void open(Popup p) {
        p.screen = this;
        popups.add(p);
        ui.focus = null;
        ui.held = null;
    }

    boolean hasPopup() { return !popups.isEmpty(); }

    void goBack() { client.setScreen(parent); }

    /** El editor no sigue la escala de GUI de cada uno: usa la más grande en la que cabe entero. */
    private static int scale(Window window) {
        int s = 1;
        while (window.getFramebufferWidth() / (s + 1) >= MIN_W && window.getFramebufferHeight() / (s + 1) >= MIN_H) s++;
        return s;
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        Window window = client.getWindow();
        int s = scale(window);
        factor = s / (float) window.getScaleFactor();
        double px = client.mouse.getX() * window.getFramebufferWidth() / Math.max(1, window.getWidth()) / s;
        double py = client.mouse.getY() * window.getFramebufferHeight() / Math.max(1, window.getHeight()) / s;
        c.getMatrices().pushMatrix();
        c.getMatrices().scale(factor, factor);
        ui.begin(c, textRenderer, (int) Math.ceil(window.getFramebufferWidth() / (float) s), (int) Math.ceil(window.getFramebufferHeight() / (float) s), (float) px, (float) py);
        ui.shift = client.isShiftPressed();
        ui.ctrl = client.isCtrlPressed();
        ui.live = popups.isEmpty();
        draw(ui);
        for (int i = 0; i < popups.size(); i++) {
            Popup p = popups.get(i);
            ui.live = i == popups.size() - 1;
            c.createNewRootLayer();
            p.render(ui);
        }
        ui.live = true;
        List<Popup> gone = popups.stream().filter(p -> p.closed).toList();
        popups.removeAll(gone);
        gone.forEach(Popup::removed);
        drawNotice(c);
        ui.end();
        c.getMatrices().popMatrix();
    }

    private void drawNotice(DrawContext c) {
        long age = ui.now - noticeAt;
        if (notice == null || age > NOTICE_MS) return;
        c.createNewRootLayer();
        String s = ui.fit(notice, ui.w - 60);
        int w = ui.width(s) + 26, x = (ui.w - w) / 2, y = ui.h - 26 + Math.max(0, 14 - (int) (age / 12)) * 2;
        ui.box(x, y, w, 17, 0xFA150D20, noticeOk ? 0xFF4FA36A : 0xFFB5475A);
        (noticeOk ? Icon.CHECK : Icon.WARN).draw(c, x + 6, y + 4, noticeOk ? Ui.GOOD : Ui.BAD);
        ui.text(s, x + 19, y + 5, Ui.TEXT);
    }

    @Override
    public void renderBackground(DrawContext c, int mouseX, int mouseY, float delta) {
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        ui.clicked(click.button(), doubled);
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        ui.released(click.button());
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        ui.scrolled(dy);
        return true;
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (!input.isValidChar()) return false;
        ui.type(input.asString());
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        Popup top = popups.isEmpty() ? null : popups.getLast();
        if (top != null && top.key(input)) return true;
        if (input.isEscape()) {
            if (ui.typing()) ui.focus = null;
            else if (top != null) top.close();
            else close();
            return true;
        }
        if (ui.typing()) {
            // Guardar vale también a mitad de un texto
            if (input.hasCtrl() && input.key() == GLFW.GLFW_KEY_S) return top == null && shortcut(input);
            ui.type(input);
            return true;
        }
        return top == null && shortcut(input);
    }

    @Override
    public void close() { goBack(); }

    @Override
    public boolean shouldPause() { return false; }

    static MinecraftClient mc() { return MinecraftClient.getInstance(); }
}
