package com.crissyjuanxd.viciontguis.client.gui.engine;

import com.google.gson.JsonObject;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.TextColor;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/** El tipo de letra de un texto: su borde, sus colores y cómo se mueve. Se pueden juntar varios efectos. */
public final class TextLook {
    public enum Border {
        SHADOW("normal", "Con sombra"), PLAIN("plain", "Sin sombra"), OUTLINE("xp", "Tipo XP"),
        THICK("thick", "Borde grueso"), GLOW("glow", "Resplandor"), LONG("long", "Sombra larga"), BLOCK("block", "Relieve 3D");

        public final String key, label;
        Border(String key, String label) { this.key = key; this.label = label; }
    }

    public enum Effect {
        RAINBOW("rainbow", "Arcoíris", true), RAINBOW_FULL("rainbow_full", "Arcoíris parejo", true),
        GRADIENT("gradient", "Degradado", true), GRADIENT_MOVE("gradient_move", "Degradado vivo", true),
        COLOR_PULSE("color_pulse", "Cambiante", true), SHINE("shine", "Destello", true),
        GLIMMER("glimmer", "Brillo que pasa", true), FIRE("fire", "Fuego", true), ICE("ice", "Hielo", true), NEON("neon", "Neón", true),
        PULSE("pulse", "Pulso", false), GROW("grow", "Creciente", false), SIZE_WAVE("size_wave", "Ola de tamaño", false),
        WAVE("wave", "Ola", false), BOUNCE("bounce", "Saltarín", false), SHAKE("shake", "Temblor", false),
        SWING("swing", "Péndulo", false), SPIN("spin", "Girando", false), BLINK("blink", "Parpadeo", false), BREATHE("breathe", "Respirar", false),
        TYPE("typewriter", "Tecleando", false), FADE_IN("fade_in", "Una a una", false),
        DROP_IN("drop_in", "Cayendo", false), DECODE("decode", "Descifrar", false), GLITCH("glitch", "Interferencia", false);

        public final String key, label;
        public final boolean color;
        Effect(String key, String label, boolean color) { this.key = key; this.label = label; this.color = color; }

        static Effect of(String key) {
            for (Effect e : values()) if (e.key.equalsIgnoreCase(key.trim())) return e;
            return null;
        }
    }

    private static final int[] FIRE = {0xFFFFF3A0, 0xFFFFC83D, 0xFFFF7A1A, 0xFFE0301E}, ICE = {0xFFFFFFFF, 0xFFB8F2FF, 0xFF5CC8FF, 0xFFB8F2FF};
    private static final String SCRAMBLE = "ABCDEFGHJKLMNPQRSTUVXYZ0123456789#%&$";

    public final Border border;
    public final int borderColor;
    public final boolean ownBorderColor;
    public final List<Effect> effects = new ArrayList<>();
    public final int[] colors;
    public final float speed, strength, spacing;
    public final int repeat;
    public final Identifier font;
    private final boolean colorEffect, moves;

    public TextLook(JsonObject o, boolean legacyOutline) {
        String style = Json.string(o, "style", null);
        Border b = legacyOutline ? Border.OUTLINE : Border.SHADOW;
        for (Border x : Border.values()) if (x.key.equalsIgnoreCase(style) || x == Border.OUTLINE && "outline".equalsIgnoreCase(style)) b = x;
        border = b;
        ownBorderColor = Json.has(o, "outline_color");
        borderColor = Colors.parse(Json.string(o, "outline_color", null), 0xFF000000);
        for (String e : Json.strings(o, "effects")) {
            Effect x = Effect.of(e);
            if (x != null && !effects.contains(x)) effects.add(x);
        }
        List<String> list = Json.strings(o, "colors");
        colors = list.isEmpty() ? new int[]{0xFFB04DFF, 0xFFFF8AD8} : list.stream().mapToInt(s -> Colors.parse(s, 0xFFFFFFFF)).toArray();
        speed = Json.number(o, "effect_speed", 1f);
        strength = Json.number(o, "effect_strength", 1f);
        spacing = Json.number(o, "spacing", 0f);
        repeat = Json.integer(o, "effect_repeat", 0);
        String f = Json.string(o, "font", null);
        font = f == null ? null : Identifier.tryParse(f);
        colorEffect = effects.stream().anyMatch(e -> e.color);
        moves = effects.stream().anyMatch(e -> !e.color);
    }

    public Style apply(Style s) {
        return font == null ? s : s.withFont(new StyleSpriteSource.Font(font));
    }

    /** Una línea ya partida en letras, para no repetir el trabajo cada fotograma. */
    public static final class Line {
        final OrderedText whole;
        public final float width;
        private final TextLook look;
        private Letter[] letters;

        /** Una imagen o un item que va como una letra más. */
        Line(Inline icon, TextLook look) {
            whole = OrderedText.EMPTY;
            this.look = look;
            letters = new Letter[]{new Letter(null, Style.EMPTY, 0xFFFFFFFF, 0f, icon.w(), false, icon)};
            width = icon.w();
        }

        public Line(OrderedText text, TextRenderer tr, TextLook look) {
            whole = text;
            this.look = look;
            if (look.simple()) width = tr.getWidth(text);
            else {
                letters = split(text, tr, look);
                width = letters.length == 0 ? 0 : letters[letters.length - 1].x + letters[letters.length - 1].w;
            }
        }
    }

    private record Letter(OrderedText glyph, Style style, int color, float x, float w, boolean space, Inline icon) {}

    private boolean simple() {
        return effects.isEmpty() && spacing == 0f;
    }

    private static Letter[] split(OrderedText text, TextRenderer tr, TextLook look) {
        List<Letter> list = new ArrayList<>();
        float[] x = {0f};
        text.accept((index, style, code) -> {
            Style plain = style.withColor((TextColor) null);
            OrderedText glyph = OrderedText.styled(code, plain);
            int w = tr.getWidth(glyph), color = style.getColor() == null ? 0 : 0xFF000000 | style.getColor().getRgb();
            list.add(new Letter(glyph, plain, color, x[0], w, Character.isWhitespace(code), null));
            x[0] += w + look.spacing;
            return true;
        });
        return list.toArray(new Letter[0]);
    }

    /**
     * Qué parte de un texto más largo es una línea. offset: letras que van antes, para que los efectos sigan de una a otra;
     * first: letras antes en su palabra; from y span: dónde empieza y cuánto mide todo lo que comparte el efecto; k: su escala.
     */
    public record Place(int offset, int first, float from, float span, float k) {}

    /** x, y: esquina de arriba a la izquierda de la línea. */
    public void draw(DrawContext c, TextRenderer tr, Line line, float x, float y, int color, float alpha, long now, long startedAt, int offset) {
        draw(c, tr, line, x, y, color, alpha, now, startedAt, line.letters == null ? null : new Place(offset, 0, 0f, line.width, 1f));
    }

    public void draw(DrawContext c, TextRenderer tr, Line line, float x, float y, int color, float alpha, long now, long startedAt, Place place) {
        if (alpha <= 0.01f) return;
        if (line.letters == null) {
            whole(c, tr, line.whole, x, y, Colors.fade(color, alpha));
            return;
        }
        Letter[] ls = line.letters;
        int n = ls.length;
        long since = Math.max(0, now - startedAt);
        if (repeat > 0) since %= repeat;
        // Primero todos los bordes y después las letras: así el borde de una no tapa a la otra
        for (int pass = border == Border.PLAIN || border == Border.SHADOW ? 1 : 0; pass < 2; pass++) {
            for (int i = 0; i < n; i++) {
                Letter l = ls[i];
                if (!l.space && !(pass == 0 && l.icon != null)) letter(c, tr, l, x, y, color, alpha, now, since, i, place, pass == 0);
            }
        }
    }

    public static int count(Line line) {
        return line.letters == null ? 0 : line.letters.length;
    }

    private void letter(DrawContext c, TextRenderer tr, Letter l, float x, float y, int base, float alpha, long now, long since, int index, Place place, boolean borderPass) {
        int i = index + place.offset;
        int color = l.color != 0 ? l.color : base;
        float dx = 0, dy = 0, scale = 1f, angle = 0, a = alpha, light = 0f;
        OrderedText glyph = l.glyph;
        double time = now % 3_600_000L / 1000d * speed;
        float at = place.span <= 0 ? 0 : (place.from + (l.x + l.w / 2f) * place.k) / place.span;
        boolean ghost = false;
        for (Effect e : effects) {
            switch (e) {
                case RAINBOW -> color = Colors.hsv((float) (i * 0.055 - time * 0.35), 0.62f, 1f);
                case RAINBOW_FULL -> color = Colors.hsv((float) (time * 0.2), 0.62f, 1f);
                case GRADIENT -> color = Colors.gradient(colors, at);
                case GRADIENT_MOVE -> color = Colors.loop(colors, (float) (at * 0.75 - time * 0.35));
                case COLOR_PULSE -> color = Colors.loop(colors, (float) (time * 0.35));
                case FIRE -> { color = Colors.gradient(FIRE, (float) (0.5 + 0.5 * Math.sin(time * 5 + i * 1.7) * 0.7 + 0.15 * Math.sin(time * 13 + i * 3))); dy += (float) Math.sin(time * 9 + i * 2.1) * 0.35f * strength; }
                case ICE -> color = Colors.loop(ICE, (float) (at * 0.8 - time * 0.2));
                case NEON -> {
                    float flicker = Anim.noise((long) (time * 14) * 7919L) > 0.82f ? 0.45f : 1f;
                    a *= flicker * (0.88f + 0.12f * (float) Math.sin(time * 6));
                }
                case GLIMMER -> color = Colors.mix(color, 0xFFE6E6E6, (float) Math.pow(Math.sin(Math.max(0, time * 1000 - (index + place.first) * 80L) % 1500 / 1500 * Math.PI), 6)) | 0xFF000000;
                case SHINE -> {
                    double band = time * 0.55 % 1.6 - 0.3;
                    light = Math.max(light, (float) Math.max(0, 1 - Math.abs(at - band) * 5));
                }
                case PULSE -> scale *= 1f + (float) Math.sin(time * 5) * 0.08f * strength;
                case SIZE_WAVE -> scale *= 1f + (float) Math.max(0, Math.sin(time * 4 - i * 0.55)) * 0.35f * strength;
                case WAVE -> dy += (float) Math.sin(time * 5 - i * 0.6) * 1.8f * strength;
                case BOUNCE -> dy -= (float) Math.max(0, Math.sin(time * 6 - i * 0.5)) * 3f * strength;
                case SHAKE -> { long s = (long) (time * 22); dx += Anim.noise(s * 131 + i * 17L) * 0.8f * strength; dy += Anim.noise(s * 173 + i * 29L + 5) * 0.8f * strength; }
                case SWING -> angle += (float) Math.sin(time * 4 + i * 0.3) * 0.22f * strength;
                case SPIN -> angle += (float) Math.max(0, Math.min(1, (time * 0.9 - i * 0.08) % 2.4)) * 6.2832f;
                case BLINK -> a *= Math.sin(time * 6) > 0 ? 1f : 0.12f;
                case BREATHE -> a *= 0.4f + 0.6f * (float) (0.5 + 0.5 * Math.sin(time * 2.5));
                case GROW -> { float t = progress(since, 0, 900); scale *= 0.25f + 0.75f * Easing.BACK.at(t); a *= Math.min(1f, t * 3f); }
                case TYPE -> { if (since * speed < i * 45f) return; }
                case FADE_IN -> { float t = progress(since, i * 40, 350); a *= t; dy += (1f - t) * 3f; }
                case DROP_IN -> { float t = progress(since, i * 45, 550); a *= Math.min(1f, t * 3f); dy -= (1f - Easing.BOUNCE.at(t)) * 14f * strength; }
                case DECODE -> {
                    if (glyph != null && since * speed < 200f + i * 60f) glyph = OrderedText.styled(SCRAMBLE.charAt((int) ((now / 45 * 31 + i * 7L) % SCRAMBLE.length())), l.style);
                }
                case GLITCH -> { long s = (long) (time * 9); if (Anim.noise(s * 977 + i * 13L) > 0.7f) { dx += Anim.noise(s + i) * 2.5f * strength; ghost = true; } }
            }
        }
        if (light > 0f) color = Colors.mix(color, 0xFFFFFFFF, light) | 0xFF000000;
        color = Colors.fade(color, a);
        if (color >>> 24 < 4) return;
        // Los efectos que cambian el tamaño de todo el texto crecen desde el centro de la palabra
        float px = l.x + l.w / 2f, center = (place.span / 2f - place.from) / place.k;
        boolean together = effects.contains(Effect.PULSE) || effects.contains(Effect.GROW);
        var m = c.getMatrices();
        m.pushMatrix();
        m.translate(x + (together ? center + (px - center) * scale : px) + dx, y + 4f + dy);
        if (angle != 0f) m.rotate(angle);
        if (scale != 1f) m.scale(scale, scale);
        if (l.icon != null) {
            l.icon.draw(c, color);
            m.popMatrix();
            return;
        }
        m.translate(-l.w / 2f, -4f);
        if (borderPass) border(c, tr, glyph, color, a);
        else {
            if (ghost) {
                c.drawText(tr, glyph, -1, 0, Colors.fade(0xFFFF2D55, a * 0.7f), false);
                c.drawText(tr, glyph, 1, 0, Colors.fade(0xFF25E0FF, a * 0.7f), false);
            }
            c.drawText(tr, glyph, 0, 0, color, border == Border.SHADOW);
        }
        m.popMatrix();
    }

    private float progress(long since, float delay, float duration) {
        return Math.clamp((since * speed - delay) / duration, 0f, 1f);
    }

    private void whole(DrawContext c, TextRenderer tr, OrderedText text, float x, float y, int color) {
        var m = c.getMatrices();
        m.pushMatrix();
        m.translate(x, y);
        if (border != Border.PLAIN && border != Border.SHADOW) border(c, tr, text, color, (color >>> 24) / 255f);
        c.drawText(tr, text, 0, 0, color, border == Border.SHADOW);
        m.popMatrix();
    }

    private void border(DrawContext c, TextRenderer tr, OrderedText text, int color, float alpha) {
        switch (border) {
            case OUTLINE -> { int k = Colors.fade(borderColor, alpha); OrderedText o = recolor(text, k); for (int[] d : CROSS) c.drawText(tr, o, d[0], d[1], k, false); }
            case THICK -> {
                int k = Colors.fade(borderColor, alpha);
                OrderedText o = recolor(text, k);
                for (int[] d : CROSS) c.drawText(tr, o, d[0], d[1], k, false);
                for (int[] d : CORNERS) c.drawText(tr, o, d[0], d[1], k, false);
            }
            case GLOW -> {
                int base = ownBorderColor ? borderColor : color;
                int near = Colors.fade(base | 0xFF000000, alpha * 0.26f), far = Colors.fade(base | 0xFF000000, alpha * 0.11f);
                OrderedText o = recolor(text, base);
                for (int[] d : CROSS) { c.drawText(tr, o, d[0], d[1], near, false); c.drawText(tr, o, d[0] * 2, d[1] * 2, far, false); }
                for (int[] d : CORNERS) { c.drawText(tr, o, d[0], d[1], near, false); c.drawText(tr, o, d[0] * 2, d[1] * 2, far, false); }
            }
            case LONG -> { for (int i = 4; i >= 1; i--) { int k = Colors.fade(borderColor, alpha * (0.62f - i * 0.12f)); c.drawText(tr, recolor(text, k), i, i, k, false); } }
            case BLOCK -> { int k = Colors.fade(ownBorderColor ? borderColor : Colors.mix(color | 0xFF000000, 0xFF000000, 0.55f), alpha); OrderedText o = recolor(text, k); c.drawText(tr, o, 0, 2, k, false); c.drawText(tr, o, 0, 1, k, false); }
            default -> { }
        }
    }

    private static final int[][] CROSS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}}, CORNERS = {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}};

    // El color del propio texto manda sobre el que se le pasa al dibujar, así que el borde va con una copia recoloreada
    private static OrderedText recolor(OrderedText text, int argb) {
        TextColor color = TextColor.fromRgb(argb & 0xFFFFFF);
        return visitor -> text.accept((index, style, code) -> visitor.accept(index, style.withColor(color), code));
    }
}
