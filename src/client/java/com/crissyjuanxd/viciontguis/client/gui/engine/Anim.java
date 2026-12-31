package com.crissyjuanxd.viciontguis.client.gui.engine;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Una animación ya hecha, o varias juntas. En el JSON puede ser solo el nombre ("fade"), una lista
 * (["fade","slide_up"]) o un objeto con sus ajustes ({"type":"zoom","duration":400,"easing":"back"}).
 */
public final class Anim {
    /** Entrar y salir: van de fuera (0) a su sitio (1). */
    public enum Enter {
        NONE("none", "Ninguna"), FADE("fade", "Aparecer"), ZOOM("zoom", "Zoom"), GROW("grow", "Crecer desde poco"),
        SHRINK("shrink", "Encoger hasta su sitio"),
        SLIDE_UP("slide_up", "Subir"), SLIDE_DOWN("slide_down", "Bajar"), SLIDE_LEFT("slide_left", "Desde la derecha"),
        SLIDE_RIGHT("slide_right", "Desde la izquierda"),
        EDGE_LEFT("edge_left", "Borde izquierdo"), EDGE_RIGHT("edge_right", "Borde derecho"),
        EDGE_UP("edge_up", "Borde de arriba"), EDGE_DOWN("edge_down", "Borde de abajo"),
        DROP("drop", "Caer y rebotar"), POP("pop", "Saltar"),
        SPIN("spin", "Girando"), SWING("swing", "Balanceo"), FLIP("flip", "Voltear como carta"), UNFOLD("unfold", "Desplegar"),
        STRETCH("stretch", "Estirar"), SHAKE("shake", "Temblor"), BLINK("blink", "Parpadear"), FLASH("flash", "Destello");

        public final String key, label;
        Enter(String key, String label) { this.key = key; this.label = label; }
    }

    /** En reposo: se repiten todo el tiempo. */
    public enum Idle {
        NONE("none", "Ninguna"), FLOAT("float", "Flotar"), SWAY("sway", "Ir y venir"), PULSE("pulse", "Latir"),
        HEART("heart", "Latido doble"), SPIN("spin", "Girar"), SWING("swing", "Balancearse"), BLINK("blink", "Parpadear"),
        BREATHE("breathe", "Respirar (transparencia)"), SHAKE("shake", "Temblar"), BOUNCE("bounce", "Rebotar"),
        ORBIT("orbit", "Dar vueltas"), JELLY("jelly", "Gelatina"), GLOW("glow", "Brillar");

        public final String key, label;
        Idle(String key, String label) { this.key = key; this.label = label; }
    }

    /** Al pasar el cursor o al hacer clic. */
    public enum Hover {
        NONE("none", "Ninguna"), GROW("grow", "Agrandar"), SHRINK("shrink", "Encoger"), LIFT("lift", "Levantar"),
        PUSH("push", "Hundir"), RIGHT("right", "Correrse"), TILT("tilt", "Inclinar"), SHAKE("shake", "Temblar"),
        GLOW("glow", "Iluminar"), FADE("fade", "Transparentar"), PULSE("pulse", "Latir");

        public final String key, label;
        Hover(String key, String label) { this.key = key; this.label = label; }
    }

    public static final int DEFAULT_ENTER_MS = 300;

    public final List<String> types = new ArrayList<>();
    public final int duration, delay;
    public final Easing easing;
    public final float distance, speed, strength;
    /** Entra o sale por un borde de la pantalla: hace falta saber a qué distancia está. */
    public final boolean edge;

    private Anim(List<String> types, int duration, int delay, Easing easing, float distance, float speed, float strength) {
        this.types.addAll(types);
        edge = types.stream().anyMatch(t -> t.startsWith("edge_"));
        this.duration = Math.max(1, duration);
        this.delay = Math.max(0, delay);
        this.easing = easing;
        this.distance = distance;
        this.speed = speed;
        this.strength = strength;
    }

    public static Anim of(String type, int duration, Easing easing) {
        return new Anim(List.of(type), duration, 0, easing, 40f, 1f, 1f);
    }

    /** null si no hay animación. */
    public static Anim parse(JsonElement e, int defaultDuration) {
        if (e == null || e.isJsonNull()) return null;
        JsonElement types = e;
        JsonObject o = null;
        if (e.isJsonObject()) {
            o = e.getAsJsonObject();
            types = o.get("type");
        }
        List<String> list = types(types);
        if (list.isEmpty()) return null;
        return new Anim(list, Json.integer(o, "duration", defaultDuration), Json.integer(o, "delay", 0),
                Easing.of(Json.string(o, "easing", null), null), Json.number(o, "distance", 40f),
                Json.number(o, "speed", 1f), Json.number(o, "strength", 1f));
    }

    public static List<String> types(JsonElement types) {
        List<String> list = new ArrayList<>();
        if (types == null || types.isJsonNull()) return list;
        if (types.isJsonArray()) {
            for (JsonElement t : (JsonArray) types) add(list, t.getAsString());
        } else if (types.isJsonPrimitive()) {
            for (String t : types.getAsString().split("[+,]")) add(list, t);
        }
        return list;
    }

    private static void add(List<String> list, String type) {
        String t = type.trim().toLowerCase();
        if (!t.isEmpty() && !t.equals("none")) list.add(t);
    }

    public long total() { return (long) delay + duration; }

    /** t: tiempo desde que empezó a entrar. */
    public void enter(Pose p, long elapsed) {
        float t = Math.clamp((elapsed - delay) / (float) duration, 0f, 1f);
        if (t >= 1f) return;
        for (String type : types) step(p, type, t, false);
    }

    /** Lo mismo al revés. */
    public void exit(Pose p, long elapsed) {
        float t = Math.clamp((elapsed - delay) / (float) duration, 0f, 1f);
        if (t <= 0f) return;
        for (String type : types) step(p, type, 1f - t, true);
    }

    private void step(Pose p, String type, float t, boolean leaving) {
        Easing def = switch (type) {
            case "drop" -> Easing.BOUNCE;
            case "pop" -> Easing.BACK;
            case "edge_left", "edge_right", "edge_up", "edge_down" -> Easing.PUSH;
            default -> Easing.SMOOTH;
        };
        Easing curve = easing != null ? easing : def;
        // Al salir se usa la curva al revés, para que arranque despacio y se vaya rápido
        float k = leaving ? 1f - (easing == null || easing == Easing.SMOOTH ? Easing.IN.at(1f - t) : easing.at(1f - t)) : curve.at(t);
        if (leaving && easing == null && def == Easing.PUSH) k = t * t * t;
        float left = 1f - k;
        if (def == Easing.PUSH) p.alpha *= Math.min(1f, t * 4f);
        switch (type) {
            case "fade" -> p.alpha *= Math.clamp(k, 0f, 1f);
            case "zoom" -> p.scale(Math.max(0f, k));
            case "grow" -> { p.scale(0.6f + 0.4f * k); p.alpha *= Math.min(1f, t * 2f); }
            case "shrink" -> { p.scale(1f + 0.6f * left * strength); p.alpha *= Math.min(1f, t * 2f); }
            case "pop" -> p.scale(Math.max(0f, k));
            case "slide_up" -> p.dy += distance * left;
            case "slide_down", "drop" -> p.dy -= distance * left;
            case "slide_left" -> p.dx += distance * left;
            case "slide_right" -> p.dx -= distance * left;
            case "edge_left" -> p.dx -= p.left * left;
            case "edge_right" -> p.dx += p.right * left;
            case "edge_up" -> p.dy -= p.up * left;
            case "edge_down" -> p.dy += p.down * left;
            case "spin" -> { p.angle += (float) (-2 * Math.PI) * left * strength; p.scale(Math.max(0f, k)); }
            case "swing" -> p.angle += (float) Math.sin(t * Math.PI * 4) * 0.35f * strength * (1f - t);
            case "flip" -> p.sx *= Math.max(0f, k);
            case "unfold" -> p.sy *= Math.max(0f, k);
            case "stretch" -> { p.sx *= 1f + 0.8f * left * strength; p.sy *= Math.max(0f, k); }
            case "shake" -> p.dx += (float) Math.sin(t * Math.PI * 12) * 5f * strength * (1f - t);
            case "blink" -> p.alpha *= (int) (t * 7) % 2 == 0 ? 0.15f : 1f;
            case "flash" -> p.light = Math.max(p.light, left);
            default -> { }
        }
    }

    public void idle(Pose p, long now, int seed) {
        float time = (now % 3_600_000L) / 1000f * speed + seed * 0.37f;
        double w = time * Math.PI * 2;
        for (String type : types) {
            switch (type) {
                case "float" -> p.dy += (float) Math.sin(w * 0.5) * 3f * strength;
                case "sway" -> p.dx += (float) Math.sin(w * 0.5) * 4f * strength;
                case "pulse" -> p.scale(1f + (float) Math.sin(w * 0.8) * 0.06f * strength);
                case "heart" -> {
                    float t = time % 1.2f;
                    float beat = t < 0.15f ? (float) Math.sin(t / 0.15f * Math.PI) : t > 0.22f && t < 0.42f ? (float) Math.sin((t - 0.22f) / 0.2f * Math.PI) * 0.6f : 0f;
                    p.scale(1f + beat * 0.14f * strength);
                }
                case "spin" -> p.angle += (float) (w * 0.25 % (Math.PI * 2));
                case "swing" -> p.angle += (float) Math.sin(w * 0.5) * 0.14f * strength;
                case "blink" -> p.alpha *= Math.sin(w) > 0 ? 1f : 1f - 0.85f * Math.min(1f, strength);
                case "breathe" -> p.alpha *= 1f - (float) (0.5 - 0.5 * Math.cos(w * 0.5)) * 0.55f * Math.min(1.8f, strength);
                case "shake" -> {
                    long step = (long) (time * 20);
                    p.dx += noise(step * 31 + seed) * 1.2f * strength;
                    p.dy += noise(step * 57 + seed + 7) * 1.2f * strength;
                }
                case "bounce" -> p.dy -= (float) Math.abs(Math.sin(w * 0.6)) * 5f * strength;
                case "orbit" -> { p.dx += (float) Math.cos(w * 0.4) * 4f * strength; p.dy += (float) Math.sin(w * 0.4) * 4f * strength; }
                case "jelly" -> { float s = (float) Math.sin(w * 0.9) * 0.07f * strength; p.sx *= 1f + s; p.sy *= 1f - s; }
                case "glow" -> p.light = Math.max(p.light, (float) (0.5 + 0.5 * Math.sin(w * 0.7)) * 0.5f * Math.min(2f, strength));
                default -> { }
            }
        }
    }

    /** k: 0 sin cursor, 1 con el cursor encima del todo. */
    public void hover(Pose p, float k, long now) {
        if (k <= 0f) return;
        for (String type : types) {
            switch (type) {
                case "grow" -> p.scale(1f + 0.1f * strength * k);
                case "shrink" -> p.scale(1f - 0.08f * strength * k);
                case "lift" -> p.dy -= 3f * strength * k;
                case "push" -> { p.dy += 1.5f * strength * k; p.scale(1f - 0.03f * strength * k); }
                case "right" -> p.dx += 4f * strength * k;
                case "tilt" -> p.angle += 0.09f * strength * k;
                case "shake" -> p.dx += (float) Math.sin(now / 1000d * 55) * 1.1f * strength * k;
                case "glow" -> p.light = Math.max(p.light, 0.35f * strength * k);
                case "fade" -> p.alpha *= 1f - 0.45f * Math.min(2f, strength) * k;
                case "pulse" -> p.scale(1f + (0.05f + (float) Math.sin(now / 1000d * 9) * 0.05f) * strength * k);
                default -> { }
            }
        }
    }

    /** Ruido entre -1 y 1 que siempre da lo mismo para la misma semilla. */
    public static float noise(long seed) {
        long x = seed * 0x9E3779B97F4A7C15L;
        x ^= x >>> 32;
        x *= 0xD6E8FEB86659FD93L;
        x ^= x >>> 32;
        return (x & 0xFFFF) / 32767.5f - 1f;
    }
}
