package com.crissyjuanxd.viciontguis.client.gui;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;

import java.util.ArrayList;
import java.util.List;

/** Pasa los objetos del JSON a objetos de la gui. Uno mal escrito se salta, los demás salen igual. */
public final class GuiElementFactory {

    private GuiElementFactory() {}

    public static List<GuiElement> elements(JsonArray json) {
        List<GuiElement> list = new ArrayList<>();
        if (json == null) return list;
        for (JsonElement e : json) {
            if (!e.isJsonObject()) continue;
            try {
                list.add(new GuiElement(e.getAsJsonObject()));
            } catch (RuntimeException x) {
                System.err.println("ViciontGuis: objeto mal escrito, se salta: " + x + " en " + e);
            }
        }
        return list;
    }
}
