package com.crissyjuanxd.viciontguis.client.editor;

import com.google.gson.JsonObject;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

import java.util.Set;
import java.util.function.Consumer;

/** Espera a que se pulse la tecla que se quiere usar. */
final class KeyPopup extends Popup {
    private static final Set<Integer> MODIFIERS = Set.of(GLFW.GLFW_KEY_LEFT_SHIFT, GLFW.GLFW_KEY_RIGHT_SHIFT, GLFW.GLFW_KEY_LEFT_CONTROL, GLFW.GLFW_KEY_RIGHT_CONTROL,
            GLFW.GLFW_KEY_LEFT_ALT, GLFW.GLFW_KEY_RIGHT_ALT, GLFW.GLFW_KEY_LEFT_SUPER, GLFW.GLFW_KEY_RIGHT_SUPER);

    private final Consumer<JsonObject> done;

    KeyPopup(Consumer<JsonObject> done) {
        super("Pulsa la tecla", 250, 74);
        this.done = done;
    }

    @Override
    void draw(Ui ui) {
        ui.wrapped("Pulsa la tecla que quieras usar. También vale con Ctrl, Alt o Shift.\nEsc para cancelar.", x + 10, y + 24, w - 20, Ui.TEXT);
    }

    @Override
    boolean key(KeyInput input) {
        if (input.isEscape()) {
            close();
            return true;
        }
        if (MODIFIERS.contains(input.key())) return true;
        JsonObject o = new JsonObject();
        o.addProperty("key", InputUtil.fromKeyCode(input).getTranslationKey());
        if (input.hasCtrl()) o.addProperty("ctrl", true);
        if (input.hasAlt()) o.addProperty("alt", true);
        if (input.hasShift()) o.addProperty("shift", true);
        close();
        done.accept(o);
        return true;
    }

    /** Deja en target solo la tecla nueva, con sus combinaciones. */
    static void apply(JsonObject target, JsonObject key) {
        for (String k : new String[]{"key", "ctrl", "alt", "shift"}) Doc.put(target, k, key.get(k));
    }
}
