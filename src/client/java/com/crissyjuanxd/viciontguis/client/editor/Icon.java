package com.crissyjuanxd.viciontguis.client.editor;

import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

/** Los dibujos de 9x9 del editor. El orden es el de la imagen. */
enum Icon {
    IMAGE, BUTTON, TEXT, RICH, RECT, ITEM, BAR, SLOTS, SLOT, INPUT, ENTITY, HEAD, RANKING, ZONE, GROUP, UNGROUP,
    EYE, EYE_OFF, LOCK, UNLOCK, UNDO, REDO, GRID, MAGNET, PLAY, SAVE, PLUS, MINUS, TRASH, COPY, UP, DOWN,
    RIGHT, LEFT, AL_LEFT, AL_CENTER, AL_RIGHT, AL_TOP, AL_MIDDLE, AL_BOTTOM, CLOSE, GEAR, KEY, SEARCH, BACK, SCREEN, HUD, CHEST,
    OVER, SPARK, NOTE, WARN, CHECK, REFRESH, SHUFFLE, VAR, CLOCK, MOVE, EDIT, PLUGIN, DOTS, SCROLL, SIGN;

    static final int SIZE = 9;
    private static final Identifier ATLAS = Identifier.of("viciontguis", "textures/editor/iconos.png");

    void draw(DrawContext c, int x, int y, int color) {
        c.drawTexture(RenderPipelines.GUI_TEXTURED, ATLAS, x, y, ordinal() % 16 * 10, ordinal() / 16 * 10, SIZE, SIZE, 160, 40, color);
    }

    static Icon ofType(String type) {
        return switch (type) {
            case "custom_button" -> BUTTON;
            case "text" -> TEXT;
            case "rich_text" -> RICH;
            case "text_box" -> SIGN;
            case "scroll" -> SCROLL;
            case "rect" -> RECT;
            case "item", "item_slot" -> ITEM;
            case "progress_bar" -> BAR;
            case "slots" -> SLOTS;
            case "custom_slot" -> SLOT;
            case "text_input" -> INPUT;
            case "entity", "player" -> ENTITY;
            case "head" -> HEAD;
            case "ranking" -> RANKING;
            case "invisible_button" -> ZONE;
            default -> IMAGE;
        };
    }

    static Icon ofTarget(String target) {
        return switch (target) {
            case "hud" -> HUD;
            case "inventory", "over" -> OVER;
            case "container" -> CHEST;
            default -> SCREEN;
        };
    }
}
