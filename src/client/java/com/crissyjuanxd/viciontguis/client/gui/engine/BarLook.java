package com.crissyjuanxd.viciontguis.client.gui.engine;

import com.google.gson.JsonObject;

import java.util.List;

/** Todo lo que hace viva a una barra: su rastro, sus colores según lo llena que esté y cómo reacciona. */
public final class BarLook {
    private static final int REACT_MS = 350;

    /** ring: un aro que se llena como un reloj. */
    public final boolean ring;
    public final float ringWidth;
    /** Color de la parte vacía; 0 si no lleva. */
    public final int empty;
    /** El trozo que se acaba de perder se queda un momento con este color. */
    public final int ghost;
    public final int ghostDelay;
    /** De vacía a llena. */
    public final int[] colors;
    public final boolean colorSteps;
    public final int segments;
    public final float gap;
    public final boolean snap;
    /** none, shine o stripes. */
    public final String effect;
    public final float effectSpeed;
    public final Anim down, up, low;
    public final float lowAt;
    /** Barra que se arrastra: la variable propia de la gui que cambia. */
    public final String dragVar;
    public final float dragMin, dragMax, dragStep;

    private float target = -1f, trail = -1f;
    private long changedAt, last;
    private boolean rising;

    public BarLook(JsonObject o) {
        ring = Json.string(o, "shape", "bar").equals("ring");
        ringWidth = Math.max(1f, Json.number(o, "ring_width", 5f));
        empty = Colors.parse(Json.string(o, "empty_color", null), 0);
        ghost = Colors.parse(Json.string(o, "ghost_color", null), 0);
        ghostDelay = Math.max(0, Json.integer(o, "ghost_delay", 450));
        List<String> list = Json.strings(o, "value_colors");
        colors = list.stream().mapToInt(s -> Colors.parse(s, -1)).toArray();
        colorSteps = Json.flag(o, "value_steps", false);
        segments = Math.clamp(Json.integer(o, "segments", 0), 0, 200);
        gap = Math.max(0f, Json.number(o, "segment_gap", 1f));
        snap = Json.flag(o, "segment_snap", false);
        effect = Json.string(o, "bar_effect", "none");
        effectSpeed = Math.clamp(Json.number(o, "bar_effect_speed", 1f), 0.05f, 10f);
        down = Anim.parse(o.get("on_down"), REACT_MS);
        up = Anim.parse(o.get("on_up"), REACT_MS);
        low = Anim.parse(o.get("low_anim"), 1000);
        lowAt = Json.number(o, "low_at", 0.25f);
        dragVar = Json.string(o, "drag_var", null);
        dragMin = Json.number(o, "drag_min", 0f);
        dragMax = Json.number(o, "drag_max", 1f);
        dragStep = Json.number(o, "drag_step", 0f);
    }

    public void inherit(BarLook old) {
        target = old.target;
        trail = old.trail;
        changedAt = old.changedAt;
        last = old.last;
        rising = old.rising;
    }

    /** value: el valor nuevo; shown: hasta dónde está dibujada. */
    public void update(float value, float shown, long now) {
        if (target < 0f) trail = value;
        else if (Math.abs(value - target) > 0.0005f) {
            rising = value > target;
            changedAt = now;
        }
        target = value;
        float dt = last == 0 ? 0f : Math.min(0.1f, (now - last) / 1000f);
        last = now;
        if (trail < shown) trail = shown;
        else if (now - changedAt > ghostDelay) trail = Math.max(shown, trail - dt * Math.max(0.25f, (trail - shown) * 3f));
    }

    /** Hasta dónde llega el rastro. */
    public float trail() { return trail; }

    public void animate(Pose p, long now) {
        Anim a = rising ? up : down;
        if (a != null && changedAt > 0 && now - changedAt < a.duration) a.hover(p, (float) Math.sin((now - changedAt) / (double) a.duration * Math.PI), now);
        if (low != null && target >= 0f && target <= lowAt) low.idle(p, now, 0);
    }

    public boolean reacts() { return down != null || up != null || low != null; }

    /** El color que le toca con lo llena que está; fallback si no cambia. */
    public int color(float progress, int fallback) {
        if (colors.length == 0) return fallback;
        if (colorSteps) return colors[Math.min(colors.length - 1, (int) (progress * colors.length))];
        return Colors.gradient(colors, progress);
    }

    public float snapped(float progress) {
        return snap && segments > 1 ? (float) Math.ceil(progress * segments - 0.001f) / segments : progress;
    }

    /** El valor que corresponde a haber soltado en ese punto, de 0 a 1. */
    public String dragged(float t) {
        double v = dragMin + (dragMax - dragMin) * Math.clamp(t, 0f, 1f);
        if (dragStep > 0f) v = dragMin + Math.round((v - dragMin) / dragStep) * (double) dragStep;
        return GuiVars.num(Math.clamp(v, Math.min(dragMin, dragMax), Math.max(dragMin, dragMax)));
    }
}
