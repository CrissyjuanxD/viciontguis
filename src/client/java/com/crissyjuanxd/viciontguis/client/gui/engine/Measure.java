package com.crissyjuanxd.viciontguis.client.gui.engine;

import com.google.gson.JsonObject;

import java.util.function.Function;

/** Un número de la gui: fijo (120), una parte de la pantalla ("50%") o una cuenta con variables ("{vida}*4"). */
public final class Measure {
    public final boolean percent;
    private final Expr expr;
    private final float fallback;
    public float value;

    private Measure(float value, boolean percent, Expr expr) {
        this.value = fallback = value;
        this.percent = percent;
        this.expr = expr;
    }

    public static Measure read(JsonObject o, String key, float fallback) {
        String s = Json.string(o, key, null);
        if (s == null) return new Measure(fallback, false, null);
        s = s.trim();
        if (GuiVars.has(s)) return new Measure(fallback, false, Expr.parse(s));
        boolean percent = s.endsWith("%");
        try {
            float v = Float.parseFloat(percent ? s.substring(0, s.length() - 1).trim() : s);
            return Float.isFinite(v) ? new Measure(v, percent, null) : new Measure(fallback, false, null);
        } catch (NumberFormatException e) {
            return new Measure(fallback, false, null);
        }
    }

    public void update(Function<String, String> vars) {
        if (expr != null) value = (float) expr.number(vars, fallback);
    }

    public float in(float whole) {
        return percent ? whole * value / 100f : value;
    }
}
