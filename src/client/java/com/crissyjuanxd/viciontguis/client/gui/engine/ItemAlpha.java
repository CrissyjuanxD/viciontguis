package com.crissyjuanxd.viciontguis.client.gui.engine;

/** Transparencia con la que se dibujan los items mientras se pinta una gui. */
public final class ItemAlpha {
    public static float current = 1f;

    private ItemAlpha() {}

    public interface Holder { float viciontguis$alpha(); }
}
