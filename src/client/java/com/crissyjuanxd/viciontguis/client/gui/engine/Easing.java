package com.crissyjuanxd.viciontguis.client.gui.engine;

/** Las curvas de las animaciones: cómo avanza el movimiento entre 0 y 1. */
public enum Easing {
    LINEAR("linear", "Lineal"),
    SMOOTH("smooth", "Suave"),
    SOFT("soft", "Muy suave"),
    IN("in", "Acelera"),
    IN_OUT("in_out", "Suave en ambos"),
    BACK("back", "Se pasa y vuelve"),
    PUSH("push", "Empujón"),
    ELASTIC("elastic", "Elástico"),
    BOUNCE("bounce", "Rebote");

    public final String key, label;

    Easing(String key, String label) {
        this.key = key;
        this.label = label;
    }

    public static Easing of(String key, Easing fallback) {
        if (key != null) for (Easing e : values()) if (e.key.equalsIgnoreCase(key)) return e;
        return fallback;
    }

    public float at(float t) {
        if (t <= 0f) return 0f;
        if (t >= 1f) return 1f;
        float r = 1f - t;
        return switch (this) {
            case LINEAR -> t;
            case SMOOTH -> 1f - r * r * r;
            case SOFT -> 1f - r * r * r * r * r;
            case IN -> t * t * t;
            case IN_OUT -> t < 0.5f ? 4f * t * t * t : 1f - (float) Math.pow(-2f * t + 2f, 3) / 2f;
            case BACK -> 1f + 2.70158f * (t - 1f) * (t - 1f) * (t - 1f) + 1.70158f * (t - 1f) * (t - 1f);
            case PUSH -> 1f - 1.8f * r * r * r + 1.2f * r * r;
            case ELASTIC -> (float) (Math.pow(2, -10 * t) * Math.sin((t * 10 - 0.75) * (2 * Math.PI / 3)) + 1);
            case BOUNCE -> bounce(t);
        };
    }

    private static float bounce(float t) {
        if (t < 1f / 2.75f) return 7.5625f * t * t;
        if (t < 2f / 2.75f) return 7.5625f * (t -= 1.5f / 2.75f) * t + 0.75f;
        if (t < 2.5f / 2.75f) return 7.5625f * (t -= 2.25f / 2.75f) * t + 0.9375f;
        return 7.5625f * (t -= 2.625f / 2.75f) * t + 0.984375f;
    }
}
