package com.crissyjuanxd.viciontguis.client.gui;

import net.minecraft.util.Identifier;

/**
 * Datos de un elemento "progress_bar" (bossbar custom / barra de progreso).
 * <p>
 * Funciona igual que la bossbar nativa: {@code texture} del elemento es el fondo (barra vacía)
 * y {@code progressTexture} es la barra llena. Ambas se dibujan con el mismo tamaño y la de
 * progreso se recorta según {@code progress} en la dirección indicada.
 * <p>
 * El área de relleno ({@code fillX/fillY/fillWidth/fillHeight}, en unidades del elemento) permite
 * que solo una parte de la textura sea la "barra" (ej. una textura con icono + título arriba y la
 * barra abajo): lo que queda fuera del área se dibuja siempre completo desde la textura de fondo.
 */
public record ProgressBarData(
        Identifier progressTexture,
        float progress,
        Direction direction,
        int fillX, int fillY, int fillWidth, int fillHeight,
        float progressSpeed
) {

    public enum Direction {
        LEFT_TO_RIGHT,
        RIGHT_TO_LEFT,
        BOTTOM_TO_TOP,
        TOP_TO_BOTTOM,
        CENTER_HORIZONTAL,
        CENTER_VERTICAL;

        public static Direction parse(String value) {
            if (value == null) return LEFT_TO_RIGHT;
            switch (value.trim().toLowerCase()) {
                case "right" -> { return LEFT_TO_RIGHT; }
                case "left" -> { return RIGHT_TO_LEFT; }
                case "up" -> { return BOTTOM_TO_TOP; }
                case "down" -> { return TOP_TO_BOTTOM; }
                default -> { }
            }
            try {
                return Direction.valueOf(value.trim().toUpperCase());
            } catch (IllegalArgumentException e) {
                return LEFT_TO_RIGHT;
            }
        }

        public boolean isHorizontal() {
            return this == LEFT_TO_RIGHT || this == RIGHT_TO_LEFT || this == CENTER_HORIZONTAL;
        }
    }
}
