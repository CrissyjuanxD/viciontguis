package com.crissyjuanxd.viciontguis.client.gui;

import com.crissyjuanxd.viciontguis.client.gui.engine.Colors;
import com.crissyjuanxd.viciontguis.client.gui.engine.ItemAlpha;
import com.crissyjuanxd.viciontguis.client.mixin.SlotAccessor;
import com.crissyjuanxd.viciontguis.client.network.GuiNetworkHandler;
import com.google.gson.JsonObject;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import org.joml.Vector2f;

import java.util.List;

/**
 * Un inventario de verdad con diseño propio: las ranuras son las del server, así que mover, repartir o hacer
 * shift clic funciona como siempre; lo único que cambia es dónde está cada una y cómo se ve todo.
 */
public class ContainerGuiScreen extends HandledScreen<ScreenHandler> {
    /** Las ranuras que el diseño no usa se mandan aquí, fuera de la pantalla. */
    private static final int AWAY = -20000;

    private GuiView view;
    private final List<String> keys;
    private boolean started;
    /** El último clic fue en un botón: al soltarlo no hay que tirar el item del cursor. */
    private boolean taken;
    /** Dónde estaba cada ranura: el inventario del jugador es siempre el mismo, así que al salir se deja como estaba. */
    private final int[][] before;

    public ContainerGuiScreen(ScreenHandler handler, PlayerInventory inventory, Text title, String id, JsonObject gui, List<String> keys) {
        super(handler, inventory, title);
        view = new GuiView(id, gui);
        this.keys = keys;
        before = handler.slots.stream().map(s -> new int[]{s.x, s.y}).toArray(int[][]::new);
    }

    public List<String> keys() { return keys; }

    public String id() { return view.id; }

    /** x, y, ancho y alto de lo que ocupa el diseño en la pantalla, para las guis que van encima; null si no se ve nada. */
    float[] area() {
        float[] b = view.bounds();
        return b == null ? null : new float[]{view.originX + b[0] * view.factor, view.originY + b[1] * view.factor, (b[2] - b[0]) * view.factor, (b[3] - b[1]) * view.factor};
    }

    public void update(JsonObject gui) {
        GuiView next = new GuiView(view.id, gui);
        next.inherit(view);
        view = next;
    }

    @Override
    protected void init() {
        super.init();
        if (!started) {
            started = true;
            view.openedAt = Util.getMeasuringTimeMs();
            view.playOpenSound();
        }
    }

    /** Pone cada ranura del server donde la quiere el diseño. */
    private void arrange() {
        view.frame(width, height, null);
        view.refresh(textRenderer, Util.getMeasuringTimeMs(), false);
        view.layout(Util.getMeasuringTimeMs());
        x = y = 0;
        backgroundWidth = Math.round(view.frameW);
        backgroundHeight = Math.round(view.frameH);
        for (Slot s : handler.slots) move(s, AWAY, AWAY);
        Vector2f v = new Vector2f();
        for (GuiElement e : view.elements) {
            if (!e.type.equals("slots") || !e.shown) continue;
            var m = view.stillMatrix(e);
            for (int r = 0; r < e.rows; r++)
                for (int k = 0; k < e.columns; k++) {
                    int index = index(handler, e.inventory, e.firstSlot + r * e.columns + k);
                    if (index < 0 || index >= handler.slots.size()) continue;
                    m.transformPosition(e.rx + k * e.gapX + 1, e.ry + r * e.gapY + 1, v);
                    if (!view.fits(e, v.x, v.y, 16, 16)) continue;
                    move(handler.slots.get(index), Math.round(v.x), Math.round(v.y));
                }
        }
    }

    private static void move(Slot s, int x, int y) {
        ((SlotAccessor) s).viciontguis$x(x);
        ((SlotAccessor) s).viciontguis$y(y);
    }

    /** De la ranura del diseño a la del server. */
    static int index(ScreenHandler handler, String inventory, int n) {
        if (n < 0) return -1;
        if (handler instanceof PlayerScreenHandler) return switch (inventory) {
            case "craft_result" -> n == 0 ? 0 : -1;
            case "craft" -> n < 4 ? 1 + n : -1;
            case "armor" -> n < 4 ? 5 + n : -1;
            case "player" -> n < 27 ? 9 + n : -1;
            case "hotbar" -> n < 9 ? 36 + n : -1;
            case "offhand" -> n == 0 ? 45 : -1;
            default -> -1;
        };
        int own = handler.slots.size() - 36;
        return switch (inventory) {
            case "player" -> n < 27 ? own + n : -1;
            case "hotbar" -> n < 9 ? own + 27 + n : -1;
            case "container" -> n < own ? n : -1;
            default -> -1;
        };
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // Sin el velo que el juego pone siempre en los inventarios: aquí manda el diseño
        if (view.blur) applyBlur(context);
        drawBackground(context, delta, mouseX, mouseY);
        client.inGameHud.renderDeferredSubtitles();
    }

    @Override
    protected void drawBackground(DrawContext context, float delta, int mouseX, int mouseY) {
        int dim = Colors.fade(view.dim, view.dimAmount());
        if (dim >>> 24 > 0) context.fill(0, 0, width, height, dim);
    }

    @Override
    protected void drawForeground(DrawContext context, int mouseX, int mouseY) {
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        arrange();
        if (!view.begin(c, textRenderer, mouseX, mouseY, true)) return;
        int vx = Math.round(view.toViewX(mouseX) - 0.5f), vy = Math.round(view.toViewY(mouseY) - 0.5f);
        view.brush().realSlots = (inventory, n) -> {
            int index = index(handler, inventory, n);
            return index >= 0 && index < handler.slots.size();
        };
        view.layer(c, textRenderer, false);
        ItemAlpha.current = view.alpha();
        renderMain(c, vx, vy, delta);
        ItemAlpha.current = 1f;
        view.layer(c, textRenderer, true);
        view.end(c);
        // Lo que va encima de esta pantalla queda debajo del item que lleva el cursor
        OverlayManager.renderFront(this, c, mouseX, mouseY);
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(view.originX, view.originY).scale(view.factor, view.factor);
        renderCursorStack(c, vx, vy);
        renderLetGoTouchStack(c);
        c.getMatrices().popMatrix();
        drawMouseoverTooltip(c, mouseX, mouseY);
        if (handler.getCursorStack().isEmpty()) view.tooltip(c, textRenderer, mouseX, mouseY);
    }

    private Click inside(Click click) {
        return new Click(view.toViewX(click.x()), view.toViewY(click.y()), click.buttonInfo());
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        GuiElement e = view.usable() ? view.buttonAt(click.x(), click.y()) : null;
        taken = e != null && GuiActions.click(view, e, click.button(), click.hasShift());
        if (taken) {
            GuiActions.drag(view, click.x(), click.y());
            return true;
        }
        return super.mouseClicked(inside(click), doubled);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double sideways, double upDown) {
        return view.wheel(mouseX, mouseY, sideways, upDown) || super.mouseScrolled(mouseX, mouseY, sideways, upDown);
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (taken) {
            taken = false;
            GuiActions.drop(view);
            return true;
        }
        return super.mouseReleased(inside(click));
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (taken) return GuiActions.drag(view, click.x(), click.y());
        return super.mouseDragged(inside(click), dx / view.factor, dy / view.factor);
    }

    @Override
    protected boolean isClickOutsideBounds(double mouseX, double mouseY, int left, int top) {
        float[] b = view.bounds();
        return b == null || mouseX < b[0] || mouseY < b[1] || mouseX > b[2] || mouseY > b[3];
    }

    @Override
    public boolean charTyped(CharInput input) {
        return input.isValidChar() && view.form.type(input.asString()) || super.charTyped(input);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (view.form.key(input, a -> GuiNetworkHandler.sendAction(view.id, a))) return true;
        if (GuiKeys.closes(view.id, input)) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public void removed() {
        super.removed();
        for (int i = 0; i < before.length && i < handler.slots.size(); i++) move(handler.slots.get(i), before[i][0], before[i][1]);
        GuiView.sound(view.closeSound, 1f, 1f);
        GuiNetworkHandler.closed(view.id);
    }
}
