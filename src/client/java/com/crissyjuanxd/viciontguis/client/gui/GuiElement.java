package com.crissyjuanxd.viciontguis.client.gui;

import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

import java.util.List;

public class GuiElement {

    public final String id;
    public final String type;
    public final String action;
    public final String anchor;

    public final Identifier texture;
    public final ItemStack mcItem;

    public int offsetX, offsetY;
    public final int targetOffsetX, targetOffsetY;
    public final float animSpeed;

    public final int width, height;
    public final int texWidth, texHeight;

    public final boolean isButton;
    public final List<Text> tooltipLines;

    public final String text;
    public final int textColor;
    public final float textScale;
    public final boolean textBold;
    public final String textAlign;

    public final String entityId;
    public final String entityName;
    public final int entityScale;

    public final List<OrderedText> richLines;
    public final int richColor;
    public final float richScale;
    public final boolean richOutline;

    public final String hoverSound;
    public final float hoverPitch;
    public final float hoverVolume;
    public final String clickSound;
    public final float clickPitch;
    public final float clickVolume;
    public boolean wasHovered = false;

    public final ProgressBarData progressBar;
    // Progreso que se está dibujando ahora (interpola hacia progressBar.progress()). -1 = sin inicializar.
    public float displayedProgress = -1f;
    private long lastProgressTime = 0L;

    LivingEntity cachedEntity = null;
    boolean entityInitAttempted = false;

    public GuiElement(String id, String type, Identifier texture, ItemStack mcItem, String anchor, int offsetX, int offsetY, int width, int height,
                      int texWidth, int texHeight, boolean isButton, List<Text> tooltipLines, String action,
                      String text, int textColor, float textScale, boolean textBold, String textAlign,
                      String entityId, String entityName, int entityScale,
                      List<OrderedText> richLines, int richColor, float richScale, boolean richOutline, float animSpeed,
                      String hoverSound, float hoverPitch, float hoverVolume, String clickSound, float clickPitch, float clickVolume,
                      ProgressBarData progressBar) {
        this.id = id;
        this.type = type;
        this.texture = texture;
        this.mcItem = mcItem;
        this.anchor = anchor;

        this.offsetX = offsetX;
        this.offsetY = offsetY;
        this.targetOffsetX = offsetX;
        this.targetOffsetY = offsetY;
        this.animSpeed = animSpeed;

        this.width = width;
        this.height = height;
        this.texWidth = texWidth;
        this.texHeight = texHeight;
        this.isButton = isButton;
        this.tooltipLines = tooltipLines;
        this.action = action;
        this.text = text;
        this.textColor = textColor;
        this.textScale = textScale;
        this.textBold = textBold;
        this.textAlign = textAlign;
        this.entityId = entityId;
        this.entityName = entityName;
        this.entityScale = entityScale;
        this.richLines = richLines;
        this.richColor = richColor;
        this.richScale = richScale;
        this.richOutline = richOutline;

        this.hoverSound = hoverSound;
        this.hoverPitch = hoverPitch;
        this.hoverVolume = hoverVolume;
        this.clickSound = clickSound;
        this.clickPitch = clickPitch;
        this.clickVolume = clickVolume;
        this.progressBar = progressBar;
    }

    /** Copia el estado visual (hover y progreso animado) de la versión anterior de este mismo elemento. */
    public void inheritStateFrom(GuiElement old) {
        this.wasHovered = old.wasHovered;
        if (this.progressBar != null && old.progressBar != null && old.displayedProgress >= 0f) {
            this.displayedProgress = old.displayedProgress;
            this.lastProgressTime = old.lastProgressTime;
        }
    }

    /** Avanza la animación de la barra y devuelve el progreso (0..1) a dibujar en este frame. */
    public float updateDisplayedProgress() {
        if (progressBar == null) return 0f;
        float target = progressBar.progress();
        long now = Util.getMeasuringTimeMs();

        if (displayedProgress < 0f || progressBar.progressSpeed() <= 0f) {
            displayedProgress = target;
        } else {
            float dt = Math.min((now - lastProgressTime) / 1000f, 0.25f);
            displayedProgress += (target - displayedProgress) * Math.min(progressBar.progressSpeed() * dt, 1f);
            if (Math.abs(target - displayedProgress) < 0.001f) displayedProgress = target;
        }
        lastProgressTime = now;
        return displayedProgress;
    }

    public int getBaseX(int screenWidth) {
        if (anchor == null) return screenWidth / 2;
        return switch (anchor) {
            case "top_left", "bottom_left", "left" -> 0;
            case "top_right", "bottom_right", "right" -> screenWidth;
            default -> screenWidth / 2;
        };
    }

    public int getBaseY(int screenHeight) {
        if (anchor == null) return screenHeight / 2;
        return switch (anchor) {
            case "top_left", "top_right", "top_center" -> 0;
            case "bottom_left", "bottom_right", "bottom_center" -> screenHeight;
            default -> screenHeight / 2;
        };
    }

    public int getRenderX(int screenWidth, int shiftX) {
        return getBaseX(screenWidth) + shiftX + offsetX - (width / 2);
    }

    public int getRenderY(int screenHeight, int shiftY) {
        return getBaseY(screenHeight) + shiftY + offsetY - (height / 2);
    }

    public boolean isHovered(int mouseX, int mouseY, int screenWidth, int screenHeight) {
        return isHovered(mouseX, mouseY, screenWidth, screenHeight, 0, 0);
    }

    public boolean isHovered(int mouseX, int mouseY, int screenWidth, int screenHeight, int shiftX, int shiftY) {
        int rx = getRenderX(screenWidth, shiftX);
        int ry = getRenderY(screenHeight, shiftY);
        return mouseX >= rx && mouseX <= rx + width && mouseY >= ry && mouseY <= ry + height;
    }
}