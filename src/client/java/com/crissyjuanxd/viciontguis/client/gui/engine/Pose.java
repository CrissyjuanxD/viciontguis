package com.crissyjuanxd.viciontguis.client.gui.engine;

import org.joml.Matrix3x2f;

/** Cuánto se mueve, gira, crece o se transparenta algo en este fotograma. */
public final class Pose {
    public float dx, dy, sx = 1f, sy = 1f, angle, alpha = 1f, light;
    /** Cuánto hay que correrlo hacia cada lado para que salga entero de la pantalla. */
    public float left = 60f, right = 60f, up = 60f, down = 60f;

    public Pose reset() {
        dx = dy = angle = light = 0f;
        sx = sy = alpha = 1f;
        return this;
    }

    public void scale(float s) {
        sx *= s;
        sy *= s;
    }

    public boolean moves() {
        return dx != 0f || dy != 0f || sx != 1f || sy != 1f || angle != 0f;
    }

    /** Aplica la pose alrededor de un punto. */
    public void apply(Matrix3x2f m, float px, float py) {
        if (!moves()) return;
        m.translate(px + dx, py + dy);
        if (angle != 0f) m.rotate(angle);
        if (sx != 1f || sy != 1f) m.scale(sx, sy);
        m.translate(-px, -py);
    }
}
