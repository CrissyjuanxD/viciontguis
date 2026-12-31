package com.crissyjuanxd.viciontguis.client.gui;

import com.crissyjuanxd.viciontguis.client.gui.engine.BarLook;
import com.crissyjuanxd.viciontguis.client.gui.engine.Colors;
import com.crissyjuanxd.viciontguis.client.gui.engine.GuiTextures;
import com.crissyjuanxd.viciontguis.client.gui.engine.ItemAlpha;
import com.crissyjuanxd.viciontguis.client.gui.engine.Pose;
import com.crissyjuanxd.viciontguis.client.gui.engine.Ranking;
import com.crissyjuanxd.viciontguis.client.gui.engine.SlotStore;
import com.crissyjuanxd.viciontguis.client.gui.engine.TextLook;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;

import java.util.function.BiPredicate;

/** Pinta cada tipo de objeto en el recuadro que ya se le calculó. */
public final class GuiElementRenderer {
    public static final Identifier SLOT_SPRITE = Identifier.of("container/slot");

    private GuiElementRenderer() {}

    /** Lo que cambia en cada fotograma. */
    public static final class Brush {
        public float alpha = 1f, light;
        public boolean hovered;
        public long now;
        public GuiForm form;
        /** El cursor en la pantalla, para las entidades que lo siguen. */
        public int mouseX = -1, mouseY = -1;
        /** Dentro del editor se dibuja también lo que en el juego no se ve. */
        public boolean editing, calm;
        /** Las ranuras de verdad las dibuja la pantalla del contenedor. */
        public BiPredicate<String, Integer> realSlots;
        /** Encima de una pantalla del juego, un botón sin nada propio se oscurece al pasar el cursor. */
        public boolean shade;
    }

    public static void paint(DrawContext c, TextRenderer tr, GuiElement e, Brush b) {
        if (b.alpha <= 0.004f) return;
        switch (e.type) {
            case "text", "rich_text" -> text(c, tr, e, b);
            case "text_box" -> textBox(c, tr, e, b);
            case "text_input" -> { if (b.form != null) b.form.render(e, c, tr); }
            case "item_slot" -> itemSlot(c, tr, e, b);
            case "item" -> item(c, tr, e, e.item, e.rx, e.ry, Math.min(e.rw, e.rh) / 16f, b);
            case "entity", "player" -> {
                image(c, e, b);
                EntityRenderHandler.render(c, e, b);
            }
            case "head" -> head(c, e, b);
            case "rect" -> rect(c, e, b, e.color, e.color2);
            case "progress_bar" -> bar(c, e, b);
            case "ranking" -> ranking(c, tr, e, b);
            case "slots" -> slots(c, tr, e, b);
            case "custom_slot" -> customSlot(c, tr, e, b);
            case "scroll" -> { }
            case "invisible_button" -> { if (b.editing) frame(c, e.rx, e.ry, e.rw, e.rh, 0x66FFFFFF); }
            default -> image(c, e, b);
        }
    }

    private static int color(GuiElement e, Brush b) {
        return Colors.fade(e.tint, b.alpha);
    }

    private static void image(DrawContext c, GuiElement e, Brush b) {
        Identifier texture = b.hovered && e.hoverTexture != null ? e.hoverTexture : e.texture;
        if (texture == null) return;
        texture(c, e, texture, e.rx, e.ry, e.rw, e.rh, color(e, b), b.light);
    }

    private static void texture(DrawContext c, GuiElement e, Identifier id, float x, float y, float w, float h, int color, float light) {
        long start = e.animRestart ? e.bornAt : -1L;
        Runnable draw;
        if (e.slice > 0) draw = () -> GuiTextures.nineSlice(c, id, x, y, w, h, e.slice, e.sliceScale, color, start);
        else {
            // texture_width y texture_height distintos del tamaño recortan o repiten la textura, como siempre
            float u = e.texWidth > 0 ? w / e.texWidth : 1f, v = e.texHeight > 0 ? h / e.texHeight : 1f;
            draw = () -> GuiTextures.draw(c, id, x, y, w, h, 0f, 0f, u, v, color, start, e.animLoop);
        }
        draw.run();
        if (light > 0.01f) {
            int glow = Colors.fade(color, Math.min(1f, light));
            if (e.slice > 0) GuiTextures.glowing(() -> GuiTextures.nineSlice(c, id, x, y, w, h, e.slice, e.sliceScale, glow, start));
            else {
                float u = e.texWidth > 0 ? w / e.texWidth : 1f, v = e.texHeight > 0 ? h / e.texHeight : 1f;
                GuiTextures.glowing(() -> GuiTextures.draw(c, id, x, y, w, h, 0f, 0f, u, v, glow, start, e.animLoop));
            }
        }
    }

    private static void itemSlot(DrawContext c, TextRenderer tr, GuiElement e, Brush b) {
        image(c, e, b);
        if (b.hovered && e.hover == null && !e.ownHoverColor)
            fill(c, e.rx + 2, e.ry + 2, e.rw - 4, e.rh - 4, Colors.fade(0x80FFFFFF, b.alpha));
        item(c, tr, e, e.item, e.rx + 4, e.ry + 4, (e.rw - 8) / 16f, b);
    }

    private static void item(DrawContext c, TextRenderer tr, GuiElement e, ItemStack stack, float x, float y, float scale, Brush b) {
        if (stack.isEmpty() || scale <= 0f) return;
        var m = c.getMatrices();
        m.pushMatrix();
        m.translate(x, y);
        m.scale(scale, scale);
        ItemAlpha.current = b.alpha;
        c.drawItem(stack, 0, 0);
        ItemAlpha.current = 1f;
        if (e.showCount) {
            if (b.alpha > 0.95f) c.drawStackOverlay(tr, stack, 0, 0);
            else if (stack.getCount() > 1) {
                String n = String.valueOf(stack.getCount());
                c.drawText(tr, n, 17 - tr.getWidth(n), 9, Colors.fade(0xFFFFFFFF, b.alpha), true);
            }
        }
        m.popMatrix();
    }

    private static void text(DrawContext c, TextRenderer tr, GuiElement e, Brush b) {
        e.runCount(tr, b.now);
        if (e.lines.isEmpty() || e.textScale <= 0f) return;
        boolean right = "right".equalsIgnoreCase(e.textAlign), left = "left".equalsIgnoreCase(e.textAlign);
        int color = b.light > 0f ? Colors.mix(e.color, 0xFFFFFFFF, b.light) | e.color & 0xFF000000 : e.color;
        float alpha = b.alpha * (e.color >>> 24) / 255f;
        long since = Math.max(e.bornAt, e.textAt);
        var m = c.getMatrices();
        m.pushMatrix();
        m.translate(e.px, e.py);
        m.scale(e.textScale, e.textScale);
        int offset = 0, y = 0;
        for (TextLook.Line line : e.lines) {
            float x = right ? -line.width : left ? 0f : -(float) Math.floor(line.width / 2f);
            e.look.draw(c, tr, line, x, y, color | 0xFF000000, alpha, b.now, since, offset);
            offset += TextLook.count(line);
            y += e.lineHeight;
        }
        m.popMatrix();
    }

    /** Un cartel: su fondo se hace del tamaño del texto. */
    private static void textBox(DrawContext c, TextRenderer tr, GuiElement e, Brush b) {
        if (e.box == null) return;
        if (e.texture != null) image(c, e, b);
        else rect(c, e, b, e.boxColor, e.color2);
        int color = Colors.mix(e.color, 0xFFFFFFFF, b.light) | 0xFF000000;
        e.box.draw(c, tr, e.rx + e.padX, e.ry + (e.rh - e.box.height) / 2f, e.rw - 2 * e.padX, color, b.alpha * (e.color >>> 24) / 255f, b.now, e.bornAt);
    }

    private static void head(DrawContext c, GuiElement e, Brush b) {
        SkinTextures skin = skin(e.player);
        Identifier id = skin.body().texturePath();
        int color = color(e, b);
        GuiTextures.draw(c, id, e.rx, e.ry, e.rw, e.rh, 0.125f, 0.125f, 0.25f, 0.25f, color, -1L, true);
        GuiTextures.draw(c, id, e.rx, e.ry, e.rw, e.rh, 0.625f, 0.125f, 0.75f, 0.25f, color, -1L, true);
    }

    static SkinTextures skin(String player) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getNetworkHandler() != null) {
            PlayerListEntry entry = player == null || player.isBlank()
                    ? client.player == null ? null : client.getNetworkHandler().getPlayerListEntry(client.player.getUuid())
                    : client.getNetworkHandler().getPlayerListEntry(player.trim());
            if (entry != null) return entry.getSkinTextures();
        }
        return DefaultSkinHelper.getSteve();
    }

    private static void rect(DrawContext c, GuiElement e, Brush b, int color, int color2) {
        int top = Colors.fade(Colors.multiply(color, e.tint), b.alpha);
        int bottom = color2 == 0 ? top : Colors.fade(Colors.multiply(color2, e.tint), b.alpha);
        if (b.light > 0f) {
            top = Colors.mix(top, top & 0xFF000000 | 0xFFFFFF, b.light);
            bottom = Colors.mix(bottom, bottom & 0xFF000000 | 0xFFFFFF, b.light);
        }
        float k = Math.max(0f, e.border);
        if (k > 0f) {
            int edge = Colors.fade(e.borderColor, b.alpha);
            // El borde va por fuera del relleno, para que con transparencia no se sumen los dos
            ring(c, e.rx, e.ry, e.rw, e.rh, e.radius, k, edge);
        }
        rounded(c, e.rx + k, e.ry + k, e.rw - 2 * k, e.rh - 2 * k, Math.max(0f, e.radius - k), top, bottom);
    }

    /** Recuadro con esquinas redondas y degradado de arriba a abajo. */
    public static void rounded(DrawContext c, float x, float y, float w, float h, float radius, int top, int bottom) {
        if (w <= 0f || h <= 0f) return;
        int r = Math.round(Math.min(radius, Math.min(w, h) / 2f));
        for (int i = 0; i < r; i++) {
            float in = inset(r, i);
            band(c, x + in, y + i, w - 2 * in, 1f, Colors.mix(top, bottom, i / h), Colors.mix(top, bottom, (i + 1) / h));
            band(c, x + in, y + h - 1 - i, w - 2 * in, 1f, Colors.mix(top, bottom, (h - 1 - i) / h), Colors.mix(top, bottom, (h - i) / h));
        }
        band(c, x, y + r, w, h - 2 * r, Colors.mix(top, bottom, r / h), Colors.mix(top, bottom, (h - r) / h));
    }

    private static float inset(int r, int row) {
        float dy = r - row - 0.5f;
        return Math.round(r - (float) Math.sqrt(Math.max(0f, r * r - dy * dy)));
    }

    private static void ring(DrawContext c, float x, float y, float w, float h, float radius, float k, int color) {
        int r = Math.round(Math.min(radius, Math.min(w, h) / 2f));
        if (r == 0) {
            fill(c, x, y, w, k, color);
            fill(c, x, y + h - k, w, k, color);
            fill(c, x, y + k, k, h - 2 * k, color);
            fill(c, x + w - k, y + k, k, h - 2 * k, color);
            return;
        }
        int inner = Math.max(0, Math.round(r - k));
        for (int i = 0; i < r; i++) {
            float out = inset(r, i), at = i - k;
            float in = at < 0 ? w / 2f : k + (at < inner ? inset(inner, (int) at) : 0f);
            for (float yy : new float[]{y + i, y + h - 1 - i}) {
                fill(c, x + out, yy, in - out, 1f, color);
                fill(c, x + w - in, yy, in - out, 1f, color);
            }
        }
        fill(c, x, y + r, k, h - 2 * r, color);
        fill(c, x + w - k, y + r, k, h - 2 * r, color);
    }

    private static void band(DrawContext c, float x, float y, float w, float h, int top, int bottom) {
        if (w <= 0f || h <= 0f) return;
        if (top == bottom) {
            fill(c, x, y, w, h, top);
            return;
        }
        var m = c.getMatrices();
        m.pushMatrix();
        m.translate(x, y);
        m.scale(w, h);
        c.fillGradient(0, 0, 1, 1, top, bottom);
        m.popMatrix();
    }

    public static void fill(DrawContext c, float x, float y, float w, float h, int color) {
        if (w <= 0f || h <= 0f || color >>> 24 == 0) return;
        if (x == (int) x && y == (int) y && w == (int) w && h == (int) h) {
            c.fill((int) x, (int) y, (int) (x + w), (int) (y + h), color);
            return;
        }
        var m = c.getMatrices();
        m.pushMatrix();
        m.translate(x, y);
        m.scale(w, h);
        c.fill(0, 0, 1, 1, color);
        m.popMatrix();
    }

    public static void frame(DrawContext c, float x, float y, float w, float h, int color) {
        ring(c, x, y, w, h, 0f, 1f, color);
    }

    private static void bar(DrawContext c, GuiElement e, Brush b) {
        ProgressBarData bar = e.progressBar;
        BarLook look = e.bar;
        float progress = look.snapped(e.updateDisplayedProgress());
        if (look.ring) {
            ring(c, e, b, progress);
            return;
        }
        // Fondo (barra vacía) completo, igual que la bossbar vanilla
        image(c, e, b);

        // fill_x y compañía están en unidades del objeto; si el objeto cambia de tamaño, se estiran con él
        float baseW = bar.fillX() + bar.fillWidth(), baseH = bar.fillY() + bar.fillHeight();
        float x = bar.fillX(), y = bar.fillY(), w = bar.fillWidth(), h = bar.fillHeight();
        if (w <= 0f && h <= 0f || baseW <= 0f || baseH <= 0f) { x = y = 0f; w = e.rw; h = e.rh; }
        boolean plain = bar.progressTexture() == null;
        float edge = plain ? Math.max(0f, e.border) : 0f;
        if (edge > 0f) {
            ring(c, e.rx + x, e.ry + y, w, h, e.radius, edge, Colors.fade(e.borderColor, b.alpha));
            x += edge;
            y += edge;
            w -= edge * 2;
            h -= edge * 2;
        }
        float[] all = {x, y, w, h};
        if (look.empty != 0) piece(c, e, b, all, 1f, look.empty, 0, false);
        float trail = look.trail();
        if (look.ghost != 0 && trail > progress + 0.002f) piece(c, e, b, all, trail, look.ghost, 0, !plain);
        if (progress <= 0f) return;
        int color = look.color(progress, plain ? e.color : e.tint);
        piece(c, e, b, all, progress, color, plain ? e.color2 == 0 || look.colors.length > 0 ? 0 : e.color2 : 0, !plain);
        if (!look.effect.equals("none")) effect(c, e, b, cut(all, bar.direction(), progress), bar.direction().isHorizontal());
        if (b.light > 0.01f && !plain) {
            float light = b.light * b.alpha;
            GuiTextures.glowing(() -> textured(c, e, cut(all, bar.direction(), progress), Colors.fade(-1, light)));
        }
    }

    /** El trozo lleno de una zona, según hacia dónde se llena. */
    private static float[] cut(float[] all, ProgressBarData.Direction d, float progress) {
        float x = all[0], y = all[1], w = all[2], h = all[3];
        switch (d) {
            case LEFT_TO_RIGHT -> w *= progress;
            case RIGHT_TO_LEFT -> { x += w * (1f - progress); w *= progress; }
            case TOP_TO_BOTTOM -> h *= progress;
            case BOTTOM_TO_TOP -> { y += h * (1f - progress); h *= progress; }
            case CENTER_HORIZONTAL -> { x += w * (1f - progress) / 2f; w *= progress; }
            case CENTER_VERTICAL -> { y += h * (1f - progress) / 2f; h *= progress; }
        }
        return new float[]{x, y, w, h};
    }

    private static void piece(DrawContext c, GuiElement e, Brush b, float[] all, float progress, int color, int color2, boolean texture) {
        float[] r = cut(all, e.progressBar.direction(), progress);
        int n = e.bar.segments;
        if (n < 2) {
            piece(c, e, b, r, color, color2, texture);
            return;
        }
        boolean across = e.progressBar.direction().isHorizontal();
        float size = across ? all[2] : all[3], from = across ? r[0] : r[1], to = from + (across ? r[2] : r[3]), start = across ? all[0] : all[1];
        float each = (size - e.bar.gap * (n - 1)) / n;
        if (each <= 0f) return;
        for (int i = 0; i < n; i++) {
            float a = Math.max(from, start + i * (each + e.bar.gap)), z = Math.min(to, start + i * (each + e.bar.gap) + each);
            if (z <= a) continue;
            piece(c, e, b, across ? new float[]{a, r[1], z - a, r[3]} : new float[]{r[0], a, r[2], z - a}, color, color2, texture);
        }
    }

    private static void piece(DrawContext c, GuiElement e, Brush b, float[] r, int color, int color2, boolean texture) {
        if (texture) {
            textured(c, e, r, Colors.fade(color, b.alpha));
            return;
        }
        int top = Colors.fade(color, b.alpha), bottom = color2 == 0 ? top : Colors.fade(color2, b.alpha);
        if (b.light > 0f) {
            top = Colors.mix(top, top & 0xFF000000 | 0xFFFFFF, b.light);
            bottom = Colors.mix(bottom, bottom & 0xFF000000 | 0xFFFFFF, b.light);
        }
        rounded(c, e.rx + r[0], e.ry + r[1], r[2], r[3], Math.max(0f, e.radius - e.border), top, bottom);
    }

    // Mismo mapeo que el fondo: solo se toma el trozo lleno de la textura de progreso
    private static void textured(DrawContext c, GuiElement e, float[] r, int color) {
        float tw = e.texWidth > 0 ? e.texWidth : e.rw, th = e.texHeight > 0 ? e.texHeight : e.rh;
        GuiTextures.draw(c, e.progressBar.progressTexture(), e.rx + r[0], e.ry + r[1], r[2], r[3], r[0] / tw, r[1] / th, (r[0] + r[2]) / tw, (r[1] + r[3]) / th, color, -1L, true);
    }

    /** Un brillo que recorre lo lleno, o rayas que avanzan. */
    private static void effect(DrawContext c, GuiElement e, Brush b, float[] r, boolean across) {
        float length = across ? r[2] : r[3], wide = across ? r[3] : r[2];
        if (length < 1f || wide < 1f) return;
        boolean stripes = e.bar.effect.equals("stripes");
        float time = b.now % 3_600_000L / 1000f * e.bar.effectSpeed;
        int bands = 7;
        float each = Math.max(1.5f, wide * (stripes ? 0.12f : 0.16f)), step = stripes ? each * 10f : 0f;
        float at = stripes ? time * 14f % step - step : (time * 0.45f % 1.6f - 0.3f) * length;
        for (float s = at; s < length + step; s += step) {
            for (int i = 0; i < bands; i++) {
                float k = stripes ? i < 5 ? 0.22f : 0f : (1f - Math.abs(i - bands / 2) / (bands / 2f + 1f)) * 0.45f;
                float from = Math.clamp(s + i * each, 0f, length), to = Math.clamp(s + (i + 1) * each, 0f, length);
                if (to <= from || k <= 0f) continue;
                int color = Colors.fade(0xFFFFFFFF, k * b.alpha);
                if (across) fill(c, e.rx + r[0] + from, e.ry + r[1], to - from, r[3], color);
                else fill(c, e.rx + r[0], e.ry + r[1] + from, r[2], to - from, color);
            }
            if (!stripes) break;
        }
    }

    /** Un aro que se llena como un reloj, desde arriba. */
    private static void ring(DrawContext c, GuiElement e, Brush b, float progress) {
        BarLook look = e.bar;
        float radius = Math.min(e.rw, e.rh) / 2f, cx = e.rx + e.rw / 2f, cy = e.ry + e.rh / 2f;
        boolean back = e.progressBar.direction() == ProgressBarData.Direction.RIGHT_TO_LEFT;
        if (look.empty != 0) arc(c, look, cx, cy, radius, 0f, 1f, back, Colors.fade(look.empty, b.alpha), 0);
        if (look.ghost != 0 && look.trail() > progress + 0.002f) arc(c, look, cx, cy, radius, progress, look.trail(), back, Colors.fade(look.ghost, b.alpha), 0);
        int color = Colors.mix(look.color(progress, e.color), 0xFFFFFFFF, b.light), end = e.color2 == 0 || look.colors.length > 0 ? 0 : Colors.fade(Colors.mix(e.color2, 0xFFFFFFFF, b.light), b.alpha);
        arc(c, look, cx, cy, radius, 0f, progress, back, Colors.fade(color, b.alpha), end);
    }

    private static void arc(DrawContext c, BarLook look, float cx, float cy, float radius, float from, float to, boolean back, int color, int end) {
        if (to <= from || color >>> 24 == 0) return;
        int n = look.segments > 1 ? look.segments * Math.max(1, 60 / look.segments) : Math.clamp(Math.round(radius * 2.4f), 24, 120);
        int each = look.segments > 1 ? n / look.segments : n;
        float step = 1f / n, thick = Math.min(look.ringWidth, radius);
        var m = c.getMatrices();
        for (int i = (int) (from * n); i < n && i * step < to; i++) {
            float a = Math.max(from, i * step), z = Math.min(to, (i + 1) * step);
            // Un hueco del ancho pedido entre parte y parte
            if (look.segments > 1 && i % each == each - 1) z -= Math.min(step * 0.8f, look.gap / (float) (2 * Math.PI * radius));
            if (z <= a) continue;
            double angle = (a + z) / 2 * Math.PI * 2 * (back ? -1 : 1);
            // Un pelín más largo que su parte, para que no se vean rayas entre trozos si es opaco
            float length = (float) ((z - a) * Math.PI * 2 * radius) + (color >>> 24 == 0xFF ? 0.35f : 0f);
            m.pushMatrix();
            m.translate(cx, cy);
            m.rotate((float) angle);
            fill(c, -length / 2f, -radius, length, thick, end == 0 ? color : Colors.mix(color, end, (a + z) / 2f));
            m.popMatrix();
        }
    }

    private static void ranking(DrawContext c, TextRenderer tr, GuiElement e, Brush b) {
        Ranking r = e.ranking;
        float x = e.px - (float) Math.floor(r.rowWidth / 2f), y = e.py - (float) Math.floor(r.rowHeight / 2f);
        float alpha = b.alpha, light = b.light;
        var m = c.getMatrices();
        Pose p = new Pose();
        for (Ranking.Row row : r.ordered(b.now)) {
            r.pose(row, p.reset(), b.now);
            b.alpha = alpha * p.alpha;
            b.light = Math.max(light, p.light);
            if (b.alpha <= 0.004f) continue;
            m.pushMatrix();
            m.translate(x, y);
            p.apply(m, r.rowWidth / 2f, r.rowHeight / 2f);
            for (GuiElement s : row.elements) {
                if (!s.alive(b.now)) continue;
                GuiView.place(s, r.rowWidth, r.rowHeight, b.now);
                float before = b.alpha;
                GuiView.paintPlaced(c, tr, s, b);
                b.alpha = before;
            }
            int flash = r.flash(row, b.now);
            if (flash >>> 24 > 0) fill(c, 0, 0, r.rowWidth, r.rowHeight, Colors.fade(flash, 0.45f * b.alpha));
            m.popMatrix();
        }
        b.alpha = alpha;
        b.light = light;
    }

    /** Fondo de una ranura: el del juego, una textura propia o ninguno. */
    private static void slotBack(DrawContext c, GuiElement e, float x, float y, Brush b) {
        if (e.slotTexture.equals("none")) {
            if (b.editing) frame(c, x, y, 18, 18, 0x66FFFFFF);
            return;
        }
        Identifier own = e.slotTexture.isEmpty() ? null : Identifier.tryParse(e.slotTexture);
        if (own != null) GuiTextures.draw(c, own, x, y, 18, 18, color(e, b));
        else {
            var m = c.getMatrices();
            m.pushMatrix();
            m.translate(x, y);
            c.drawGuiTexture(RenderPipelines.GUI_TEXTURED, SLOT_SPRITE, 0, 0, 18, 18, color(e, b));
            m.popMatrix();
        }
    }

    private static void slots(DrawContext c, TextRenderer tr, GuiElement e, Brush b) {
        for (int r = 0; r < e.rows; r++)
            for (int k = 0; k < e.columns; k++) {
                float x = e.rx + k * e.gapX, y = e.ry + r * e.gapY;
                // Un cofre normal tiene menos ranuras que uno doble: las que no hay no se dibujan
                if (b.realSlots != null && !b.realSlots.test(e.inventory, e.firstSlot + r * e.columns + k)) continue;
                slotBack(c, e, x, y, b);
                if (b.editing) {
                    String n = String.valueOf(e.firstSlot + r * e.columns + k);
                    c.getMatrices().pushMatrix();
                    c.getMatrices().translate(x + 9 - tr.getWidth(n) * 0.35f, y + 6);
                    c.getMatrices().scale(0.7f, 0.7f);
                    c.drawText(tr, n, 0, 0, 0xAAFFFFFF, false);
                    c.getMatrices().popMatrix();
                }
            }
    }

    private static void customSlot(DrawContext c, TextRenderer tr, GuiElement e, Brush b) {
        slotBack(c, e, e.rx, e.ry, b);
        ItemStack stack = SlotStore.get(e.slotId);
        if (stack.isEmpty()) {
            // Dibujo de fondo, como la silueta del casco en el inventario
            if (e.texture != null) texture(c, e, e.texture, e.rx + 1, e.ry + 1, e.rw - 2, e.rh - 2, color(e, b), 0f);
        } else {
            ItemAlpha.current = b.alpha;
            var m = c.getMatrices();
            m.pushMatrix();
            m.translate(e.rx + 1, e.ry + 1);
            c.drawItem(stack, 0, 0);
            c.drawStackOverlay(tr, stack, 0, 0);
            m.popMatrix();
            ItemAlpha.current = 1f;
        }
        if (b.hovered) fill(c, e.rx + 1, e.ry + 1, e.rw - 2, e.rh - 2, 0x80FFFFFF);
    }
}
