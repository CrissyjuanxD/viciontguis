package com.crissyjuanxd.viciontguis.client.gui;

import com.crissyjuanxd.viciontguis.client.ViciontGuisClient;
import com.crissyjuanxd.viciontguis.client.gui.engine.Colors;
import com.crissyjuanxd.viciontguis.client.network.GuiNetworkHandler;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.cursor.StandardCursors;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

/** Una gui que ocupa la pantalla. */
public class DynamicGuiScreen extends Screen {
    private GuiView view;
    /** La pantalla a la que se vuelve al cerrar, si se abrió desde el editor. */
    private final Screen parent;
    private boolean started, closed;

    public DynamicGuiScreen(GuiView view) {
        this(view, null);
    }

    public DynamicGuiScreen(GuiView view, Screen parent) {
        super(Text.literal("Viciont Custom GUI"));
        this.view = view;
        this.parent = parent;
    }

    public GuiView view() { return view; }

    @Override
    protected void init() {
        if (started) return;
        started = true;
        view.openedAt = Util.getMeasuringTimeMs();
        view.playOpenSound();
    }

    /** Cambia el contenido sin volver a animar la apertura. */
    public void update(GuiView next) {
        next.inherit(view);
        next.closingAt = view.closingAt;
        view = next;
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (view.closingAt == 0 && input.isValidChar() && view.form.type(input.asString())) return true;
        return super.charTyped(input);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (view.closingAt == 0 && view.form.key(input, a -> GuiNetworkHandler.sendAction(view.id, a))) return true;
        if (ViciontGuisClient.GuiKey.matchesKey(input) || GuiKeys.closes(view.id, input)) {
            close();
            return true;
        }
        if (view.scrollKey(input.key())) return true;
        return super.keyPressed(input);
    }

    @Override
    public void tick() {
        if (view.finished()) finish();
    }

    @Override
    public void close() {
        if (view.closingAt != 0) return;
        view.close();
        if (view.exitTime() <= 0) finish();
    }

    /** Va a abrirse otra vez la misma gui: el plugin no debe creer que se cerró. */
    public void silence() { closed = true; }

    private void finish() {
        if (client != null && client.currentScreen == this) client.setScreen(parent);
    }

    @Override
    public void removed() {
        if (closed || parent != null) return;
        closed = true;
        GuiNetworkHandler.closed(view.id);
    }

    @Override
    protected void applyBlur(DrawContext context) {
        if (view.blur) super.applyBlur(context);
    }

    @Override
    protected void renderDarkening(DrawContext context) {
        if (view.blur) super.renderDarkening(context);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        int dim = Colors.fade(view.dim, view.dimAmount());
        if (dim >>> 24 > 0) context.fill(0, 0, width, height, dim);
        if (view.finished()) return;
        view.frame(width, height, null);
        view.render(context, textRenderer, mouseX, mouseY, true);
        view.tooltip(context, textRenderer, mouseX, mouseY);
        if (view.hovered != null && view.hovered.isButton && !view.hovered.type.equals("item_slot")) context.setCursor(StandardCursors.POINTING_HAND);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (!view.usable()) return false;
        GuiElement e = view.buttonAt(click.x(), click.y());
        if (e != null && GuiActions.click(view, e, click.button(), click.hasShift())) {
            GuiActions.drag(view, click.x(), click.y());
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        return GuiActions.drag(view, click.x(), click.y()) || super.mouseDragged(click, dx, dy);
    }

    @Override
    public boolean mouseReleased(Click click) {
        return GuiActions.drop(view) || super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double sideways, double upDown) {
        return view.wheel(mouseX, mouseY, sideways, upDown) || super.mouseScrolled(mouseX, mouseY, sideways, upDown);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
