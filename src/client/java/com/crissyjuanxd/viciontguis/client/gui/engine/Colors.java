package com.crissyjuanxd.viciontguis.client.gui.engine;

import net.minecraft.text.TextColor;
import net.minecraft.util.math.MathHelper;

/** Colores ARGB. En el JSON se escriben "#RRGGBB", "#AARRGGBB" o con su nombre en inglés. */
public final class Colors {
    private Colors() {}

    public static int parse(String s, int fallback) {
        if (s == null || s.isBlank()) return fallback;
        s = s.trim();
        try {
            if (s.startsWith("#") && s.length() == 9) return (int) Long.parseLong(s.substring(1), 16);
            if (s.startsWith("#")) return 0xFF000000 | Integer.parseInt(s.substring(1), 16);
            return 0xFF000000 | TextColor.parse(s).getOrThrow().getRgb();
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    public static String write(int argb) {
        return argb >>> 24 == 0xFF ? String.format("#%06X", argb & 0xFFFFFF) : String.format("#%08X", argb);
    }

    public static int fade(int argb, float alpha) {
        int a = Math.round((argb >>> 24) * Math.clamp(alpha, 0f, 1f));
        return a << 24 | argb & 0xFFFFFF;
    }

    public static int mix(int a, int b, float t) {
        t = Math.clamp(t, 0f, 1f);
        int out = 0;
        for (int s = 0; s < 32; s += 8) {
            int x = a >>> s & 0xFF, y = b >>> s & 0xFF;
            out |= Math.round(x + (y - x) * t) << s;
        }
        return out;
    }

    public static int multiply(int a, int b) {
        if (b == -1) return a;
        if (a == -1) return b;
        int out = 0;
        for (int s = 0; s < 32; s += 8) out |= (a >>> s & 0xFF) * (b >>> s & 0xFF) / 255 << s;
        return out;
    }

    /** Recorre la lista de colores: t de 0 a 1. */
    public static int gradient(int[] colors, float t) {
        if (colors.length == 1) return colors[0];
        t = Math.clamp(t, 0f, 1f) * (colors.length - 1);
        int i = Math.min(colors.length - 2, (int) t);
        return mix(colors[i], colors[i + 1], t - i);
    }

    /** Igual, pero al llegar al final vuelve al primero sin salto. */
    public static int loop(int[] colors, float t) {
        t = (t % 1f + 1f) % 1f * colors.length;
        int i = Math.min(colors.length - 1, (int) t);
        return mix(colors[i], colors[(i + 1) % colors.length], t - i);
    }

    public static int hsv(float h, float s, float v) {
        return 0xFF000000 | MathHelper.hsvToRgb((h % 1f + 1f) % 1f, s, v);
    }
}
