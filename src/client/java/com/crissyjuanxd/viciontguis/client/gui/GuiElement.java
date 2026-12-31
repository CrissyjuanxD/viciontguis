package com.crissyjuanxd.viciontguis.client.gui;

import com.crissyjuanxd.viciontguis.client.gui.engine.Anim;
import com.crissyjuanxd.viciontguis.client.gui.engine.BarLook;
import com.crissyjuanxd.viciontguis.client.gui.engine.Colors;
import com.crissyjuanxd.viciontguis.client.gui.engine.Easing;
import com.crissyjuanxd.viciontguis.client.gui.engine.Expr;
import com.crissyjuanxd.viciontguis.client.gui.engine.GuiItems;
import com.crissyjuanxd.viciontguis.client.gui.engine.GuiTexts;
import com.crissyjuanxd.viciontguis.client.gui.engine.GuiVars;
import com.crissyjuanxd.viciontguis.client.gui.engine.Json;
import com.crissyjuanxd.viciontguis.client.gui.engine.Measure;
import com.crissyjuanxd.viciontguis.client.gui.engine.Ranking;
import com.crissyjuanxd.viciontguis.client.gui.engine.Scroll;
import com.crissyjuanxd.viciontguis.client.gui.engine.TextBox;
import com.crissyjuanxd.viciontguis.client.gui.engine.TextLook;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.text.MutableText;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Un objeto de una gui: lo que dice su JSON y cómo va su animación. */
public class GuiElement {
    private static final Pattern LAST_NUMBER = Pattern.compile("(?s)(.*?)(-?\\d+)(\\D*)$");
    private static final int COUNT_MS = 600;

    public final JsonObject json;
    public final String id, type, action, anchor, pivot, group;
    public final Measure x, y, width, height, scale, rotation, opacity;
    public int tint;
    private final boolean colorsChange;
    public final String scaleMode;
    public final boolean isButton, disabled, visible, front;
    public final Expr showIf;

    public final Anim enter, exit, idle, hover, press, move;
    public final float animSpeed;

    public final int texWidth, texHeight, slice;
    public final float sliceScale;
    public final boolean animLoop, animRestart;
    private final String textureRaw, hoverTextureRaw;
    public Identifier texture, hoverTexture;

    public final int hoverColor;
    public int color2, borderColor;
    public final float border, radius;
    public final boolean ownHoverColor;

    public final TextLook look;
    public int color;
    public final String textAlign;
    private final String textRaw;
    private final boolean textBold, textItalic, textUnderline, count;
    private final int maxWidth;
    private final Integer maxHeight;
    public List<TextLook.Line> lines = List.of();
    public float textScale, linesWidth;
    public final int lineHeight;
    /** El texto de un cartel y el color de su fondo. */
    public TextBox box;
    public int boxColor;
    public final float padX, padY;
    private String lastText;
    private String countFrom, countTo;
    private long countAt;

    public ItemStack item = ItemStack.EMPTY;
    public final GuiItems.Tooltip itemTooltip;
    public final boolean showCount;
    private final boolean itemDynamic;
    private String lastItem;

    public final String entityId, entityName;
    public final int entityScale;
    public final boolean entityFollow;
    public final float entityTurn, entitySpin;
    private final String playerRaw;
    public String player;

    public final ProgressBarData progressBar;
    public final BarLook bar;
    private final Expr progressExpr;
    public float progress;

    public final Ranking ranking;

    /** Si es una zona que se desplaza, cómo va; y si está metido en una, su id. */
    public final Scroll scroll;
    public final String scrollIn;

    // Ranuras: las de verdad de un contenedor, o las que lleva el plugin por su cuenta
    public final String inventory, slotId;
    public final int firstSlot, columns, rows;
    public final float gapX, gapY;
    public final String slotTexture;

    // Al hacer clic
    public final String rightAction;
    public final List<JsonObject> clicks = new ArrayList<>(), rightClicks = new ArrayList<>();

    public final String hoverSound, clickSound;
    public final float hoverPitch, hoverVolume, clickPitch, clickVolume;
    public final Identifier tooltipStyle;

    // Estado
    public boolean wasHovered;
    public boolean shown;
    public float hoverAmount;
    public long bornAt, hiddenAt, pressedAt, textAt, lastFrame;
    /** Dónde quedó en este fotograma: el punto del que cuelga y su recuadro. */
    public float px, py, rx, ry, rw, rh;
    float displayedProgress = -1f;
    private long lastProgressTime;
    float shownX = Float.NaN, shownY, fromX, fromY, toX, toY;
    long movedAt;
    /** Ya no está en la gui: solo queda hasta que termine su animación de salida. */
    boolean gone;
    LivingEntity cachedEntity;
    boolean entityInitAttempted;

    public GuiElement(JsonObject o) {
        json = o;
        type = Json.string(o, "type", "image");
        id = Json.string(o, "id", type);
        action = Json.string(o, "action", null);
        anchor = Json.string(o, "anchor", "center");
        pivot = Json.string(o, "pivot", "center");
        group = Json.string(o, "group", null);
        x = Measure.read(o, "x", 0f);
        y = Measure.read(o, "y", 0f);
        width = Measure.read(o, "width", 0f);
        height = Measure.read(o, "height", 0f);
        boolean words = type.equals("text") || type.equals("rich_text");
        // En los textos "scale" es el tamaño de la letra
        scale = words ? Measure.read(null, "scale", 1f) : Measure.read(o, "scale", 1f);
        rotation = Measure.read(o, "rotation", 0f);
        opacity = Measure.read(o, "opacity", 1f);
        tint = Colors.parse(Json.string(o, "tint", null), -1);
        scaleMode = Json.string(o, "scale_mode", null);
        visible = Json.flag(o, "visible", true);
        front = Json.flag(o, "front", false);
        disabled = Json.flag(o, "disabled", false);
        showIf = Expr.parse(Json.string(o, "show_if", null));
        enter = Anim.parse(o.get("enter"), Anim.DEFAULT_ENTER_MS);
        exit = Anim.parse(o.get("exit"), Anim.DEFAULT_ENTER_MS);
        idle = Anim.parse(o.get("idle"), 1000);
        hover = Anim.parse(o.get("hover"), 130);
        press = Anim.parse(o.get("press"), 140);
        move = Anim.parse(o.get("move"), 400);
        animSpeed = Json.number(o, "anim_speed", 0f);

        textureRaw = blankToNull(Json.string(o, "texture", null));
        hoverTextureRaw = blankToNull(Json.string(o, "hover_texture", null));
        texWidth = Json.integer(o, "texture_width", 0);
        texHeight = Json.integer(o, "texture_height", 0);
        slice = Json.integer(o, "slice", 0);
        sliceScale = Json.number(o, "slice_scale", 1f);
        animLoop = Json.flag(o, "texture_loop", true);
        animRestart = Json.flag(o, "texture_restart", !animLoop);

        ownHoverColor = Json.has(o, "hover_color");
        hoverColor = ownHoverColor ? readColor(o.get("hover_color")) : 0;

        color2 = Colors.parse(Json.string(o, "color2", null), 0);
        borderColor = Colors.parse(Json.string(o, "border_color", null), 0xFF000000);
        border = Json.number(o, "border", 0f);
        radius = Json.number(o, "radius", 0f);

        look = new TextLook(o, Json.flag(o, "outline", false));
        color = Colors.parse(Json.string(o, "color", null), 0xFFFFFFFF);
        textAlign = Json.string(o, "text_align", type.equals("rich_text") ? "left" : "center");
        textBold = Json.flag(o, "bold", false);
        textItalic = Json.flag(o, "italic", false);
        textUnderline = Json.flag(o, "underline", false);
        count = Json.flag(o, "count", false);
        maxWidth = Json.integer(o, "max_width", type.equals("rich_text") ? 300 : 0);
        maxHeight = Json.has(o, "max_height") ? Json.integer(o, "max_height", 0) : null;
        lineHeight = Json.integer(o, "line_height", 11);
        boxColor = Colors.parse(Json.string(o, "bg_color", null), 0);
        padX = Json.number(o, "padding", 12f);
        padY = Json.number(o, "padding_y", padX);
        JsonElement message = o.get("message");
        textRaw = type.equals("rich_text") ? message == null ? Json.string(o, "text", "") : message.isJsonPrimitive() ? message.getAsString() : message.toString() : Json.string(o, "text", "");

        boolean hasTooltip = Json.array(o, "tooltip") != null;
        itemTooltip = GuiItems.Tooltip.of(Json.string(o, "item_tooltip", null), hasTooltip ? GuiItems.Tooltip.CUSTOM : type.equals("item") ? GuiItems.Tooltip.LORE : GuiItems.Tooltip.NONE);
        showCount = Json.flag(o, "show_count", type.equals("item"));
        itemDynamic = GuiVars.has(Json.string(o, "item_id", "") + Json.string(o, "item", "") + Json.string(o, "item_model", "") + Json.string(o, "item_name", "") + String.join("", Json.strings(o, "item_lore")));

        entityId = Json.string(o, "entity_id", null);
        entityName = Json.string(o, "entity_name", null);
        entityScale = Json.integer(o, "entity_scale", 30);
        entityFollow = Json.flag(o, "entity_follow", true);
        entityTurn = Json.number(o, "entity_turn", 0f);
        entitySpin = Json.number(o, "entity_spin", 0f);
        playerRaw = blankToNull(Json.string(o, "player", null));

        progressBar = type.equals("progress_bar") ? readBar(o) : null;
        bar = progressBar == null ? null : new BarLook(o);
        progressExpr = type.equals("progress_bar") ? Expr.parse(Json.string(o, "progress", "0")) : null;

        ranking = type.equals("ranking") ? new Ranking(o) : null;
        scroll = type.equals("scroll") ? new Scroll(o) : null;
        scrollIn = Json.string(o, "scroll_in", null);

        inventory = Json.string(o, "inventory", "container");
        slotId = Json.string(o, "slot_id", null);
        firstSlot = Json.integer(o, "first_slot", 0);
        columns = Math.max(1, Json.integer(o, "columns", 1));
        rows = Math.max(1, Json.integer(o, "rows", 1));
        gapX = Json.number(o, "gap_x", 18f);
        gapY = Json.number(o, "gap_y", 18f);
        slotTexture = Json.string(o, "slot_texture", "");

        rightAction = Json.string(o, "right_action", null);
        steps(o, "on_click", clicks);
        steps(o, "on_right_click", rightClicks);
        isButton = action != null || rightAction != null || !clicks.isEmpty() || !rightClicks.isEmpty() || switch (type) {
            case "text_input", "custom_button", "item_slot", "invisible_button", "entity", "custom_slot" -> true;
            case "progress_bar" -> bar.dragVar != null;
            default -> false;
        };

        hoverSound = blankToNull(Json.string(o, "hover_sound", null));
        hoverPitch = Json.number(o, "hover_pitch", 1f);
        hoverVolume = Json.number(o, "hover_volume", 1f);
        clickSound = blankToNull(Json.string(o, "click_sound", null));
        clickPitch = Json.number(o, "click_pitch", 1f);
        clickVolume = Json.number(o, "click_volume", 1f);
        colorsChange = GuiVars.has(Json.string(o, "color", "") + Json.string(o, "color2", "") + Json.string(o, "border_color", "") + Json.string(o, "tint", "") + Json.string(o, "bg_color", ""));
        String ts = Json.string(o, "tooltip_style", null);
        tooltipStyle = ts == null ? null : Identifier.tryParse(ts);
    }

    private static void steps(JsonObject o, String key, List<JsonObject> to) {
        JsonArray list = Json.array(o, key);
        if (list != null) for (JsonElement e : list) if (e.isJsonObject()) to.add(e.getAsJsonObject());
    }

    private static String blankToNull(String s) { return s == null || s.isBlank() ? null : s; }

    private static int readColor(JsonElement e) {
        try {
            return e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber() ? e.getAsInt() : Colors.parse(e.getAsString(), 0);
        } catch (RuntimeException x) {
            return 0;
        }
    }

    private static ProgressBarData readBar(JsonObject o) {
        int w = Json.integer(o, "width", 0), h = Json.integer(o, "height", 0);
        String t = blankToNull(Json.string(o, "progress_texture", null));
        int fx = Json.integer(o, "fill_x", 0), fy = Json.integer(o, "fill_y", 0);
        return new ProgressBarData(t == null ? null : Identifier.tryParse(t), 0f, ProgressBarData.Direction.parse(Json.string(o, "direction", null)),
                fx, fy, Math.max(0, Json.integer(o, "fill_width", w - fx)), Math.max(0, Json.integer(o, "fill_height", h - fy)), Json.number(o, "progress_speed", 0f));
    }

    /** Pone al día lo que depende de variables. Se llama unas pocas veces por segundo. */
    public void refresh(TextRenderer tr, Map<String, String> own, long now) {
        UnaryOperator<String> fill = s -> GuiVars.fill(s, own);
        Function<String, String> vars = n -> GuiVars.get(n, own);
        boolean show = visible && !gone && (showIf == null || showIf.test(vars));
        if (show != shown) {
            shown = show;
            if (show) bornAt = now;
            else hiddenAt = now;
        }
        x.update(vars);
        y.update(vars);
        width.update(vars);
        height.update(vars);
        scale.update(vars);
        rotation.update(vars);
        opacity.update(vars);
        if (colorsChange) {
            color = Colors.parse(fill.apply(Json.string(json, "color", null)), -1);
            color2 = Colors.parse(fill.apply(Json.string(json, "color2", null)), 0);
            borderColor = Colors.parse(fill.apply(Json.string(json, "border_color", null)), 0xFF000000);
            tint = Colors.parse(fill.apply(Json.string(json, "tint", null)), -1);
            boxColor = Colors.parse(fill.apply(Json.string(json, "bg_color", null)), 0);
        }
        if (playerRaw != null) player = fill.apply(playerRaw);
        texture = textureRaw == null ? null : Identifier.tryParse(fill.apply(textureRaw));
        hoverTexture = hoverTextureRaw == null ? null : Identifier.tryParse(fill.apply(hoverTextureRaw));

        if (type.equals("text") || type.equals("rich_text")) {
            String s = GuiVars.has(textRaw) ? type.equals("rich_text") && textRaw.startsWith("[") || textRaw.startsWith("{\"") ? textRaw : fill.apply(textRaw) : textRaw;
            String key = GuiVars.has(s) ? fill.apply(s) : s;
            if (!key.equals(lastText)) {
                if (count && lastText != null) startCount(lastText, key, now);
                if (lastText != null) textAt = now;
                lastText = key;
                layoutText(tr, s, fill);
            }
        }
        if (type.equals("text_box")) {
            // El texto puede venir en una variable y traer otras dentro
            String s = fill.apply(fill.apply(textRaw)), key = s + '|' + width.value;
            if (!key.equals(lastText)) {
                lastText = key;
                float fixed = width.percent ? 0f : width.value;
                box = new TextBox(s, json, look, tr, fixed > 0f ? Math.max(1f, fixed - 2 * padX) : maxWidth);
            }
        }
        if (progressExpr != null) progress = (float) Math.clamp(progressExpr.number(vars, 0), 0d, 1d);
        if (type.equals("item_slot") || type.equals("item")) {
            String key = itemDynamic ? fill.apply(json.toString()) : "";
            if (!key.equals(lastItem)) {
                lastItem = key;
                try {
                    item = GuiItems.parse(json, fill);
                } catch (RuntimeException e) {
                    System.err.println("ViciontGuis: no se pudo armar el item de '" + id + "': " + e.getMessage());
                }
            }
        }
        if (ranking != null) ranking.refresh(tr, own, now);
    }

    private void layoutText(TextRenderer tr, String s, UnaryOperator<String> fill) {
        float base = Json.number(json, "scale", type.equals("text") ? 1.5f : 1f);
        List<OrderedText> wrapped;
        Text content;
        if (type.equals("rich_text") && (s.startsWith("[") || s.startsWith("{"))) {
            try {
                content = RichTextParser.parse(JsonParser.parseString(s), fill);
            } catch (RuntimeException e) {
                content = Text.literal("Error al leer el mensaje.");
            }
        } else content = GuiTexts.parse(s);
        MutableText styled = Text.empty().setStyle(look.apply(Text.empty().getStyle().withBold(textBold).withItalic(textItalic).withUnderline(textUnderline))).append(content);
        if (type.equals("rich_text")) {
            RichTextParser.WrappedResult r = RichTextParser.wrapAndScale(tr, styled, Math.max(1, maxWidth), maxHeight);
            wrapped = r.lines();
            if (!Json.has(json, "scale")) base = r.scale();
        } else if (maxWidth > 0 || s.indexOf('\n') >= 0) wrapped = tr.wrapLines(styled, maxWidth > 0 ? maxWidth : 10000);
        else wrapped = List.of(styled.asOrderedText());
        setLines(tr, wrapped);
        textScale = base;
    }

    private void setLines(TextRenderer tr, List<OrderedText> wrapped) {
        List<TextLook.Line> list = new ArrayList<>(wrapped.size());
        float w = 0;
        for (OrderedText t : wrapped) {
            TextLook.Line l = new TextLook.Line(t, tr, look);
            list.add(l);
            w = Math.max(w, l.width);
        }
        lines = list;
        linesWidth = w;
    }

    // Si solo cambió el último número del texto, el número va corriendo del viejo al nuevo
    private void startCount(String from, String to, long now) {
        Matcher a = LAST_NUMBER.matcher(from), b = LAST_NUMBER.matcher(to);
        if (a.matches() && b.matches() && a.group(1).equals(b.group(1)) && a.group(3).equals(b.group(3)) && !a.group(2).equals(b.group(2)) && b.group(2).length() < 10 && a.group(2).length() < 10) {
            countFrom = countAt > 0 && now - countAt < COUNT_MS ? countFrom : from;
            countTo = to;
            countAt = now;
        } else countAt = 0;
    }

    /** Mientras un número va corriendo hay que rehacer el texto en cada fotograma. */
    void runCount(TextRenderer tr, long now) {
        if (countAt == 0) return;
        float t = Math.min(1f, (now - countAt) / (float) COUNT_MS);
        Matcher a = LAST_NUMBER.matcher(countFrom), b = LAST_NUMBER.matcher(countTo);
        if (t >= 1f || !a.matches() || !b.matches()) {
            countAt = 0;
            layoutText(tr, countTo, UnaryOperator.identity());
            return;
        }
        int from = Integer.parseInt(a.group(2)), to = Integer.parseInt(b.group(2));
        layoutText(tr, b.group(1) + Math.round(from + (to - from) * Easing.SMOOTH.at(t)) + b.group(3), UnaryOperator.identity());
    }

    /** El texto que sale al pasar el cursor. */
    public List<Text> tooltip(Map<String, String> own) {
        ItemStack stack = item;
        if (itemTooltip != GuiItems.Tooltip.CUSTOM) return GuiItems.tooltip(stack, itemTooltip);
        List<Text> out = new ArrayList<>();
        JsonArray list = Json.array(json, "tooltip");
        if (list == null) return out;
        for (JsonElement e : list) {
            JsonObject line = e.isJsonObject() ? e.getAsJsonObject() : null;
            String txt = GuiVars.fill(line == null ? e.getAsString() : Json.string(line, "text", ""), own);
            if (txt.equalsIgnoreCase("default") && !stack.isEmpty()) {
                out.add(stack.getName());
                continue;
            }
            Text parsed = GuiTexts.parse(txt);
            if (line != null && !(txt.startsWith("[") || txt.startsWith("{"))) {
                TextColor c = TextColor.parse(Json.string(line, "color", "#FFFFFF")).result().orElse(null);
                parsed = Text.empty().setStyle(Text.empty().getStyle().withColor(c).withBold(Json.flag(line, "bold", false))).append(parsed);
            }
            out.add(parsed);
        }
        return out;
    }

    /** Copia lo que se estaba moviendo de la versión anterior de este mismo objeto. */
    public void inheritStateFrom(GuiElement old) {
        wasHovered = old.wasHovered;
        hoverAmount = old.hoverAmount;
        bornAt = old.bornAt;
        hiddenAt = old.hiddenAt;
        pressedAt = old.pressedAt;
        textAt = old.textAt;
        lastFrame = old.lastFrame;
        shownX = old.shownX;
        shownY = old.shownY;
        fromX = old.fromX;
        fromY = old.fromY;
        toX = old.toX;
        toY = old.toY;
        movedAt = old.movedAt;
        shown = old.shown;
        if (type.equals(old.type)) {
            lastText = old.lastText;
            lines = old.lines;
            linesWidth = old.linesWidth;
            textScale = old.textScale;
            box = old.box;
            countFrom = old.countFrom;
            countTo = old.countTo;
            countAt = old.countAt;
            // Si cambió algo del estilo, hay que volver a armar las letras
            if (!sameLook(old)) lastText = null;
            if (progressBar != null && old.displayedProgress >= 0f) {
                displayedProgress = old.displayedProgress;
                lastProgressTime = old.lastProgressTime;
                bar.inherit(old.bar);
            }
            if (ranking != null && old.ranking != null) ranking.inherit(old.ranking);
            if (scroll != null) scroll.inherit(old.scroll);
            if (entityId != null && entityId.equals(old.entityId)) {
                cachedEntity = old.cachedEntity;
                entityInitAttempted = old.entityInitAttempted;
            }
        }
    }

    private static final String[] LOOK_KEYS = {"scale", "style", "effects", "colors", "color", "font", "spacing", "bold", "italic", "underline", "outline", "outline_color", "max_width", "max_height", "effect_speed", "effect_strength", "effect_repeat", "text_align", "line_gap", "padding", "width"};

    private boolean sameLook(GuiElement old) {
        for (String k : LOOK_KEYS) if (!java.util.Objects.equals(json.get(k), old.json.get(k))) return false;
        return true;
    }

    /** Dónde va ahora mismo, contando su animación al cambiar de sitio. */
    void updatePosition(float targetX, float targetY, long now) {
        if (Float.isNaN(shownX) || animSpeed <= 0f && move == null) {
            shownX = toX = targetX;
            shownY = toY = targetY;
            return;
        }
        if (move != null) {
            if (targetX != toX || targetY != toY) {
                fromX = shownX;
                fromY = shownY;
                toX = targetX;
                toY = targetY;
                movedAt = now;
            }
            float t = Math.clamp((now - movedAt - move.delay) / (float) move.duration, 0f, 1f);
            float k = movedAt == 0 ? 1f : (move.easing == null ? Easing.SMOOTH : move.easing).at(t);
            shownX = fromX + (toX - fromX) * k;
            shownY = fromY + (toY - fromY) * k;
            if (movedAt == 0 || t >= 1f) { shownX = toX; shownY = toY; }
            return;
        }
        float dt = lastFrame == 0 ? 0f : Math.min(0.1f, (now - lastFrame) / 1000f);
        float k = Math.min(1f, animSpeed * dt);
        shownX += (targetX - shownX) * k;
        shownY += (targetY - shownY) * k;
        if (Math.abs(targetX - shownX) < 0.3f) shownX = targetX;
        if (Math.abs(targetY - shownY) < 0.3f) shownY = targetY;
        toX = targetX;
        toY = targetY;
    }

    /** Avanza la barra y devuelve lo que se dibuja en este fotograma. */
    public float updateDisplayedProgress() {
        long now = Util.getMeasuringTimeMs();
        if (displayedProgress < 0f || progressBar.progressSpeed() <= 0f) displayedProgress = progress;
        else {
            float dt = Math.min((now - lastProgressTime) / 1000f, 0.25f);
            displayedProgress += (progress - displayedProgress) * Math.min(progressBar.progressSpeed() * dt, 1f);
            if (Math.abs(progress - displayedProgress) < 0.001f) displayedProgress = progress;
        }
        lastProgressTime = now;
        bar.update(progress, displayedProgress, now);
        return displayedProgress;
    }

    /** Si todavía hay que dibujarlo: está visible o le queda animación de salida. */
    public boolean alive(long now) {
        return shown || exit != null && hiddenAt > 0 && now - hiddenAt < exit.total();
    }

    public boolean isText() { return type.equals("text") || type.equals("rich_text"); }
}
