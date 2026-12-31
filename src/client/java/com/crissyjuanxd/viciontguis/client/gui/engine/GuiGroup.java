package com.crissyjuanxd.viciontguis.client.gui.engine;

import com.google.gson.JsonObject;

import java.util.Map;
import java.util.function.Function;

/** Varios objetos unidos: se mueven, crecen, giran y se animan como si fueran uno solo. */
public final class GuiGroup {
    public final JsonObject json;
    public final String id;
    public final Measure x, y, scale, rotation, opacity;
    public final boolean visible;
    public final Anim enter, exit, idle, hover, move;
    private final Expr showIf;
    /** La zona que se desplaza donde va metido entero, o null. */
    public final String scrollIn;

    public boolean shown, hovered;
    public long bornAt, hiddenAt, lastFrame, movedAt;
    public float hoverAmount;
    private float shownX = Float.NaN, shownY, fromX, fromY, toX, toY;
    /** El recuadro que ocupan sus objetos en este fotograma. */
    public float x1, y1, x2, y2;
    public final Pose pose = new Pose();

    public GuiGroup(JsonObject o) {
        json = o;
        id = Json.string(o, "id", "grupo");
        x = Measure.read(o, "x", 0f);
        y = Measure.read(o, "y", 0f);
        scale = Measure.read(o, "scale", 1f);
        rotation = Measure.read(o, "rotation", 0f);
        opacity = Measure.read(o, "opacity", 1f);
        visible = Json.flag(o, "visible", true);
        scrollIn = Json.string(json, "scroll_in", null);
        showIf = Expr.parse(Json.string(o, "show_if", null));
        enter = Anim.parse(o.get("enter"), Anim.DEFAULT_ENTER_MS);
        exit = Anim.parse(o.get("exit"), Anim.DEFAULT_ENTER_MS);
        idle = Anim.parse(o.get("idle"), 1000);
        hover = Anim.parse(o.get("hover"), 130);
        move = Anim.parse(o.get("move"), 400);
    }

    public void refresh(Map<String, String> own, long now) {
        Function<String, String> vars = n -> GuiVars.get(n, own);
        boolean show = visible && (showIf == null || showIf.test(vars));
        if (show != shown) {
            shown = show;
            if (show) bornAt = now;
            else hiddenAt = now;
        }
        x.update(vars);
        y.update(vars);
        scale.update(vars);
        rotation.update(vars);
        opacity.update(vars);
    }

    public void inherit(GuiGroup old) {
        shown = old.shown;
        bornAt = old.bornAt;
        hiddenAt = old.hiddenAt;
        lastFrame = old.lastFrame;
        movedAt = old.movedAt;
        hoverAmount = old.hoverAmount;
        shownX = old.shownX;
        shownY = old.shownY;
        fromX = old.fromX;
        fromY = old.fromY;
        toX = old.toX;
        toY = old.toY;
    }

    public boolean alive(long now) {
        return shown || exit != null && hiddenAt > 0 && now - hiddenAt < exit.total();
    }

    public void startBounds() {
        x1 = y1 = Float.MAX_VALUE;
        x2 = y2 = -Float.MAX_VALUE;
    }

    public void include(float ax, float ay, float bx, float by) {
        x1 = Math.min(x1, ax);
        y1 = Math.min(y1, ay);
        x2 = Math.max(x2, bx);
        y2 = Math.max(y2, by);
    }

    public float centerX() { return (x1 + x2) / 2f; }

    public float centerY() { return (y1 + y2) / 2f; }

    /** Lo que se corre el grupo entero, con su animación al cambiar de sitio. */
    public void updatePosition(float fw, float fh, long now) {
        float tx = x.in(fw), ty = y.in(fh);
        if (Float.isNaN(shownX) || move == null) {
            shownX = toX = tx;
            shownY = toY = ty;
            return;
        }
        if (tx != toX || ty != toY) {
            fromX = shownX;
            fromY = shownY;
            toX = tx;
            toY = ty;
            movedAt = now;
        }
        float t = movedAt == 0 ? 1f : Math.clamp((now - movedAt - move.delay) / (float) move.duration, 0f, 1f);
        float k = (move.easing == null ? Easing.SMOOTH : move.easing).at(t);
        shownX = t >= 1f ? toX : fromX + (toX - fromX) * k;
        shownY = t >= 1f ? toY : fromY + (toY - fromY) * k;
    }

    /** Lo deja ya en su sitio, sin animación. */
    public void settle() { shownX = Float.NaN; }

    public float offsetX() { return Float.isNaN(shownX) ? 0f : shownX; }

    public float offsetY() { return Float.isNaN(shownY) ? 0f : shownY; }
}
