package com.crissyjuanxd.viciontguis.client.gui.engine;

import com.crissyjuanxd.viciontguis.client.gui.RichTextParser;
import com.google.gson.JsonParser;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import net.minecraft.util.Formatting;

/** Textos con códigos: §a, §l, §#FF8800, §x§f§f§8§8§0§0, o un mensaje JSON del juego. */
public final class GuiTexts {
    private GuiTexts() {}

    public static Text parse(String text) {
        if (text == null || text.isEmpty()) return Text.empty();
        String t = text.trim();
        if (t.startsWith("[") && t.endsWith("]") || t.startsWith("{\"") && t.endsWith("}")) {
            try {
                return RichTextParser.parse(JsonParser.parseString(t));
            } catch (RuntimeException ignored) {
            }
        }
        return legacy(text);
    }

    public static MutableText legacy(String text) {
        MutableText root = Text.empty();
        if (text.indexOf('§') < 0) return root.append(Text.literal(text));
        StringBuilder part = new StringBuilder();
        Style style = Style.EMPTY;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c != '§' || i + 1 >= text.length()) {
                part.append(c);
                continue;
            }
            char code = Character.toLowerCase(text.charAt(i + 1));
            TextColor hex = null;
            int skip = 1;
            if (code == '#' && i + 7 < text.length()) {
                hex = TextColor.parse(text.substring(i + 1, i + 8)).result().orElse(null);
                skip = 7;
            } else if (code == 'x' && i + 13 < text.length()) {
                StringBuilder h = new StringBuilder("#");
                for (int k = 3; k <= 13; k += 2) h.append(text.charAt(i + k));
                hex = TextColor.parse(h.toString()).result().orElse(null);
                skip = 13;
            }
            Formatting f = hex == null ? Formatting.byCode(code) : null;
            if (hex == null && f == null) {
                part.append(c);
                continue;
            }
            if (!part.isEmpty()) {
                root.append(Text.literal(part.toString()).setStyle(style));
                part.setLength(0);
            }
            if (hex != null) style = style.withColor(hex);
            else if (f == Formatting.RESET) style = Style.EMPTY;
            // Como antes: el color no quita la negrita ni la cursiva
            else style = f.isColor() ? style.withColor(f) : style.withFormatting(f);
            i += skip;
        }
        if (!part.isEmpty()) root.append(Text.literal(part.toString()).setStyle(style));
        return root;
    }

    /** Lo que se escribe en el editor con & se guarda con §. */
    public static String fromTyped(String text) {
        StringBuilder out = new StringBuilder(text);
        for (int i = 0; i + 1 < out.length(); i++)
            if (out.charAt(i) == '&' && "0123456789abcdefklmnorxABCDEFKLMNORX#".indexOf(out.charAt(i + 1)) >= 0) out.setCharAt(i, '§');
        return out.toString();
    }
}
