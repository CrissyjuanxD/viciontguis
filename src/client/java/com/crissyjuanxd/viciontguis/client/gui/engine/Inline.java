package com.crissyjuanxd.viciontguis.client.gui.engine;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;

import com.google.gson.JsonObject;

/**
 * Una imagen o un item en medio de un texto, que se mueve y se colorea como una letra más:
 * {img:viciont:textures/gui/flecha.png~12} (el número es el alto; con su .mcmeta sale animada) e {item:minecraft:diamond~12},
 * con #123 o #carpeta:modelo detrás del id para un item custom.
 */
record Inline(Identifier texture, ItemStack item, float w, float h) {
    /** s: lo de dentro de las llaves. null si no se entiende. */
    static Inline parse(String s) {
        int colon = s.indexOf(':'), tilde = s.lastIndexOf('~');
        if (colon < 0) return null;
        String id = s.substring(colon + 1, tilde > colon ? tilde : s.length()).trim();
        float size = 0f;
        if (tilde > colon) try {
            size = Math.clamp(Float.parseFloat(s.substring(tilde + 1).trim()), 1f, 512f);
        } catch (NumberFormatException e) {
            return null;
        }
        if (s.startsWith("item:")) {
            int model = id.indexOf('#');
            JsonObject o = new JsonObject();
            o.addProperty("item", model < 0 ? id : id.substring(0, model));
            if (model >= 0) {
                String m = id.substring(model + 1);
                if (m.matches("\\d{1,9}")) o.addProperty("custom_model_data", Integer.parseInt(m));
                else o.addProperty("item_model", m);
            }
            ItemStack stack = GuiItems.parse(o, x -> x);
            if (size == 0f) size = 10f;
            return stack.isEmpty() ? null : new Inline(null, stack, size, size);
        }
        if (!id.endsWith(".png")) {
            int c = id.indexOf(':');
            id = (c < 0 ? "" : id.substring(0, c + 1)) + "textures/" + id.substring(c + 1) + ".png";
        }
        Identifier texture = Identifier.tryParse(id);
        if (texture == null) return null;
        GuiTextures.Info info = GuiTextures.info(texture);
        if (size == 0f) size = 9f;
        return new Inline(texture, null, size * info.frameWidth / Math.max(1, info.frameHeight), size);
    }

    /** Con su centro en 0,0. */
    void draw(DrawContext c, int color) {
        if (texture != null) {
            GuiTextures.draw(c, texture, -w / 2f, -h / 2f, w, h, color);
            return;
        }
        var m = c.getMatrices();
        m.pushMatrix();
        m.translate(-w / 2f, -h / 2f);
        m.scale(w / 16f, h / 16f);
        ItemAlpha.current = (color >>> 24) / 255f;
        c.drawItem(item, 0, 0);
        ItemAlpha.current = 1f;
        m.popMatrix();
    }
}
