package com.crissyjuanxd.viciontguis.client.gui.engine;

import com.crissyjuanxd.viciontguis.client.gui.GuiElementRenderer;
import com.google.gson.JsonObject;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

/** Una zona que se desplaza: lo que no cabe en ella se recorta y se baja con la rueda o con su barra, que es opcional. */
public final class Scroll {
    /** Hacia los lados en vez de hacia abajo. */
    public final boolean across;
    /** Lo que salta de una vez, para que las filas de slots caigan siempre en su sitio. 0: suave. */
    private final float step;
    private final float speed, margin;
    /** Empieza por el final y se queda ahí cuando llega algo nuevo, como un chat. */
    private final boolean end;

    private final boolean bar, first;
    private final float size, gap;
    private final int color, hoverColor, back, slice;
    private final float radius;
    private final Identifier texture, backTexture;

    private float target, shown, max;
    private long updatedAt;
    private float grabbed = Float.NaN;
    /** El cursor está sobre la barra. */
    public boolean over;
    /** El recuadro de la zona en este fotograma, en las medidas de la gui: izquierda, arriba, derecha y abajo. */
    public float[] area = new float[4];

    public Scroll(JsonObject o) {
        across = Json.string(o, "direction", "vertical").equals("horizontal");
        step = Math.max(0f, Json.number(o, "step", 0f));
        speed = Math.max(1f, Json.number(o, "speed", 24f));
        margin = Math.max(0f, Json.number(o, "margin", 0f));
        end = Json.string(o, "start", "start").equals("end");
        bar = Json.flag(o, "bar", true);
        first = Json.string(o, "bar_side", "end").equals("start");
        size = Math.max(1f, Json.number(o, "bar_size", 4f));
        gap = Json.number(o, "bar_gap", 0f);
        color = Colors.parse(Json.string(o, "bar_color", null), 0xFFC9A6FF);
        hoverColor = Colors.parse(Json.string(o, "bar_hover_color", null), Colors.mix(color, 0xFFFFFFFF, 0.35f));
        back = Colors.parse(Json.string(o, "bar_back", null), 0x60000000);
        radius = Json.number(o, "bar_radius", 2f);
        slice = Json.integer(o, "bar_slice", 0);
        texture = texture(o, "bar_texture");
        backTexture = texture(o, "bar_back_texture");
    }

    private static Identifier texture(JsonObject o, String key) {
        String s = Json.string(o, key, null);
        return s == null || s.isBlank() ? null : Identifier.tryParse(s);
    }

    public void inherit(Scroll old) {
        if (old == null || old.across != across) return;
        target = old.target;
        shown = old.shown;
        max = old.max;
        updatedAt = old.updatedAt;
        grabbed = old.grabbed;
    }

    /** far: hasta dónde llega lo de dentro, sin contar lo ya desplazado. */
    public void update(float far, long now) {
        float most = Math.max(0f, far - area[across ? 2 : 3]);
        if (most > 0f) most = step > 0f ? (float) Math.ceil(most / step - 0.01f) * step : most + margin;
        boolean fresh = updatedAt == 0;
        if (end && (fresh || target >= max - 0.5f)) target = most;
        max = most;
        target = Math.clamp(target, 0f, max);
        float k = fresh ? 1f : Math.min(1f, (now - updatedAt) / 1000f * 18f);
        updatedAt = now;
        shown = Math.clamp(shown + (target - shown) * k, 0f, max);
        if (Math.abs(target - shown) < 0.05f) shown = target;
    }

    public float offset() { return step > 0f ? Math.round(target / step) * step : shown; }

    public boolean needed() { return max > 0f; }

    /** Con una rueda normal, una zona que va hacia los lados también se mueve. true si había algo que mover. */
    public boolean wheel(double sideways, double upDown) {
        if (max <= 0f) return false;
        move(-(float) (across && sideways != 0 ? sideways : upDown) * (step > 0f ? step : speed));
        return true;
    }

    public void move(float by) { target = Math.clamp(target + by, 0f, max); }

    /** Lo que se ve de una vez. */
    public float page() { return across ? area[2] - area[0] : area[3] - area[1]; }

    public boolean holds(float x, float y) { return x >= area[0] && y >= area[1] && x <= area[2] && y <= area[3]; }

    // ---- La barra ----

    private float side() {
        float a = area[across ? 1 : 0], b = area[across ? 3 : 2];
        return first ? a + gap : b - size - gap;
    }

    private float thumb() { return max <= 0f ? page() : Math.min(page(), Math.max(10f, page() * page() / (page() + max))); }

    private float thumbAt() { return area[across ? 0 : 1] + (max <= 0f ? 0f : (page() - thumb()) * offset() / max); }

    public boolean onBar(float x, float y) {
        if (!bar || max <= 0f) return false;
        float along = across ? x : y, away = across ? y : x, s = side();
        return away >= s - 1.5f && away <= s + size + 1.5f && along >= area[across ? 0 : 1] && along <= area[across ? 2 : 3];
    }

    /** Lleva la barra donde está el cursor. El primer toque fuera del botón lo trae hasta ahí. */
    public void drag(float x, float y) {
        float at = across ? x : y;
        if (Float.isNaN(grabbed)) grabbed = at >= thumbAt() && at <= thumbAt() + thumb() ? at - thumbAt() : thumb() / 2f;
        float room = page() - thumb();
        if (room <= 0f) return;
        target = shown = Math.clamp((at - grabbed - area[across ? 0 : 1]) / room, 0f, 1f) * max;
    }

    public void drop() { grabbed = Float.NaN; }

    public void draw(DrawContext c, float alpha, boolean always) {
        if (!bar || max <= 0f && !always) return;
        boolean lit = over || !Float.isNaN(grabbed);
        piece(c, area[across ? 0 : 1], page(), backTexture, back, alpha);
        piece(c, thumbAt(), thumb(), texture, texture != null ? lit ? 0xFFFFFFFF : 0xFFE8E8E8 : lit ? hoverColor : color, alpha);
    }

    private void piece(DrawContext c, float from, float length, Identifier id, int color, float alpha) {
        float x = across ? from : side(), y = across ? side() : from, w = across ? length : size, h = across ? size : length;
        int tint = Colors.fade(id == backTexture && id != null ? -1 : color, alpha);
        if (id == null) GuiElementRenderer.rounded(c, x, y, w, h, radius, tint, tint);
        else if (slice > 0) GuiTextures.nineSlice(c, id, x, y, w, h, slice, 1f, tint, -1L);
        else GuiTextures.draw(c, id, x, y, w, h, 0f, 0f, 1f, 1f, tint, -1L, true);
    }
}
