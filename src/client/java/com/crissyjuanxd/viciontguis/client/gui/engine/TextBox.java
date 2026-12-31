package com.crissyjuanxd.viciontguis.client.gui.engine;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * El texto de un cartel, con formato palabra por palabra:
 * <ul>
 * <li>&amp;a, &amp;l, &amp;#RRGGBB: colores y estilos. &amp;+ y &amp;-: brillo que recorre las letras</li>
 * <li>&amp;&lt;arcoiris&gt; ... &amp;&lt;&gt;: cualquier efecto o borde de letra, también juntos: &amp;&lt;degradado:#ff0000:#0000ff+ola&gt;</li>
 * <li>&amp;&lt;fuente=minecraft:alt&gt;: otra fuente solo ahí. También fuerza=2, velocidad=0.5, repetir=3000 y espacio=1</li>
 * <li>{img:textura~alto} e {item:id~alto}: una imagen (animada si tiene .mcmeta) o un item como una letra más</li>
 * <li>50%palabra: 50 % más grande desde ahí (también negativo; 0% vuelve al normal)</li>
 * <li>[left] [center] [right] [justify] al empezar la línea; \n salta de línea; *sss* son tres espacios; \\uE000 un símbolo</li>
 * <li>{lang:clave|dato}: traducido al idioma de quien lo lee</li>
 * </ul>
 */
public final class TextBox {
    private static final Pattern CODE = Pattern.compile("[&§](?:#([A-Fa-f0-9]{6})|<([^<> ]*)>|([0-9a-fk-orA-FK-OR+\\-]))|\uFDD0([^\uFDD1]*)\uFDD1");
    private static final Pattern SIZE = Pattern.compile("(?s)(-?\\d{1,4})%(.*)"), SPACES = Pattern.compile("\\*(s+)\\*"), UNICODE = Pattern.compile("\\\\u([0-9A-Fa-f]{4})");
    private static final Pattern ALIGN = Pattern.compile("(?s)\\[(left|center|right|justify)](.*)");
    private static final int LINE = 9;

    private record Piece(TextLook look, TextLook.Line line, int first) {}

    private static final class Word {
        final List<Piece> pieces = new ArrayList<>();
        float scale, gap, width, height = LINE;
    }

    private static final class Row {
        final List<Word> words = new ArrayList<>();
        String align;
        float width, height = LINE;
    }

    /** Lo que llevan puesto las letras en este punto del texto. */
    private static final class State {
        int color = -1;
        boolean bold, italic, underline, strike, obfuscated, glimmer;
        String tag = "";

        void reset() {
            color = -1;
            bold = italic = underline = strike = obfuscated = glimmer = false;
            tag = "";
        }
    }

    private final List<Row> rows = new ArrayList<>();
    public final float width, height;
    private final float lineGap;

    /** max: ancho en el que salta de línea, 0 si nunca. */
    public TextBox(String text, JsonObject json, TextLook base, TextRenderer tr, float max) {
        lineGap = Json.number(json, "line_gap", 4f);
        String usual = Json.string(json, "text_align", "center");
        Style own = Style.EMPTY.withBold(Json.flag(json, "bold", false) ? true : null).withItalic(Json.flag(json, "italic", false) ? true : null).withUnderline(Json.flag(json, "underline", false) ? true : null);
        Map<String, TextLook> looks = new HashMap<>();
        String clean = TextTokens.resolve(text);
        clean = UNICODE.matcher(clean).replaceAll(m -> Matcher.quoteReplacement(String.valueOf((char) Integer.parseInt(m.group(1), 16))));
        clean = SPACES.matcher(clean).replaceAll(m -> " ".repeat(m.group(1).length()));
        State state = new State();
        int size = 0;
        float space = tr.getWidth(" ");
        for (String line : clean.replace("\\n", "\n").split("\n")) {
            state.reset();
            Row row = new Row();
            line = line.trim();
            Matcher a = ALIGN.matcher(line);
            row.align = a.matches() ? a.group(1) : usual;
            if (a.matches()) line = a.group(2).trim();
            rows.add(row);
            int spaces = 0;
            for (String token : line.split(" ", -1)) {
                Matcher s = SIZE.matcher(token);
                if (s.matches()) {
                    size = Integer.parseInt(s.group(1));
                    token = s.group(2);
                }
                Word w = token.isEmpty() ? null : word(token, state, json, base, own, looks, tr);
                if (w != null) {
                    w.scale = Math.max(0.05f, 1f + size * 0.01f);
                    w.gap = spaces * space * w.scale;
                    w.width *= w.scale;
                    if (max > 0f && !row.words.isEmpty() && row.width + w.gap + w.width > max) {
                        Row next = new Row();
                        next.align = row.align;
                        rows.add(row = next);
                        w.gap = 0f;
                    }
                    row.words.add(w);
                    row.width += w.gap + w.width;
                    row.height = Math.max(row.height, w.height * w.scale);
                    spaces = 0;
                }
                spaces++;
            }
        }
        float wide = 0f, tall = -lineGap;
        for (Row r : rows) {
            wide = Math.max(wide, r.width);
            tall += r.height + lineGap;
        }
        width = wide;
        height = Math.max(0f, tall);
    }

    private Word word(String token, State state, JsonObject json, TextLook base, Style own, Map<String, TextLook> looks, TextRenderer tr) {
        Word w = new Word();
        Matcher m = CODE.matcher(token);
        int from = 0, first = 0;
        while (true) {
            boolean more = m.find();
            int to = more ? m.start() : token.length();
            if (to > from) {
                TextLook look = look(state, json, base, looks);
                Style style = own;
                if (state.color >= 0) style = style.withColor(state.color);
                if (state.bold) style = style.withBold(true);
                if (state.italic) style = style.withItalic(true);
                if (state.underline) style = style.withUnderline(true);
                if (state.strike) style = style.withStrikethrough(true);
                if (state.obfuscated) style = style.withObfuscated(true);
                TextLook.Line line = new TextLook.Line(Text.literal(token.substring(from, to)).setStyle(look.apply(style)).asOrderedText(), tr, look);
                w.pieces.add(new Piece(look, line, first));
                w.width += line.width;
                first += to - from;
            }
            if (!more) break;
            from = m.end();
            if (m.group(4) != null) {
                Inline icon = Inline.parse(m.group(4));
                if (icon == null) continue;
                TextLook look = look(state, json, base, looks);
                w.pieces.add(new Piece(look, new TextLook.Line(icon, look), first++));
                w.width += icon.w();
                w.height = Math.max(w.height, icon.h());
            } else if (m.group(1) != null) state.color = Integer.parseInt(m.group(1), 16);
            else if (m.group(2) != null) state.tag = m.group(2);
            else switch (Character.toLowerCase(m.group(3).charAt(0))) {
                case '+' -> state.glimmer = true;
                case '-' -> state.glimmer = false;
                case 'k' -> state.obfuscated = true;
                case 'l' -> state.bold = true;
                case 'm' -> state.strike = true;
                case 'n' -> state.underline = true;
                case 'o' -> state.italic = true;
                case 'r' -> state.reset();
                default -> state.color = Formatting.byCode(Character.toLowerCase(m.group(3).charAt(0))).getColorValue();
            }
        }
        return w.pieces.isEmpty() ? null : w;
    }

    private static TextLook look(State state, JsonObject json, TextLook base, Map<String, TextLook> looks) {
        if (state.tag.isEmpty() && !state.glimmer) return base;
        return looks.computeIfAbsent(state.tag + (state.glimmer ? "+" + TextLook.Effect.GLIMMER.key : ""), tag -> {
            JsonObject o = new JsonObject();
            for (String k : List.of("style", "outline_color", "font", "spacing", "colors", "effect_speed", "effect_strength", "effect_repeat")) if (json.has(k)) o.add(k, json.get(k));
            JsonArray effects = new JsonArray(), colors = new JsonArray();
            if (state.tag.isEmpty()) Json.strings(json, "effects").forEach(effects::add);
            for (String part : tag.split("[+,]")) {
                int equal = part.indexOf('=');
                if (equal > 0) setting(part.substring(0, equal), part.substring(equal + 1), o);
                else for (String s : part.split(":")) {
                    if (s.startsWith("#")) colors.add(s);
                    else if (!s.isEmpty()) named(s, o, effects);
                }
            }
            o.add("effects", effects);
            if (!colors.isEmpty()) o.add("colors", colors);
            return new TextLook(o, Json.flag(json, "outline", false));
        });
    }

    /** &<fuente=minecraft:alt>, &<ola+fuerza=2+velocidad=0.5> */
    private static void setting(String name, String value, JsonObject o) {
        String key = switch (plain(name)) {
            case "font", "fuente" -> "font";
            case "strength", "fuerza" -> "effect_strength";
            case "speed", "velocidad" -> "effect_speed";
            case "repeat", "repetir" -> "effect_repeat";
            case "spacing", "espacio" -> "spacing";
            default -> null;
        };
        if (key == null) return;
        if (key.equals("font")) o.addProperty(key, value);
        else try {
            o.addProperty(key, Float.parseFloat(value));
        } catch (NumberFormatException e) {
            // Un ajuste mal escrito no cambia nada
        }
    }

    /** Se acepta tanto el nombre corto (rainbow) como el que sale en la interfaz (arcoiris). */
    private static void named(String name, JsonObject o, JsonArray effects) {
        String n = plain(name);
        for (TextLook.Effect e : TextLook.Effect.values()) if (n.equals(plain(e.key)) || n.equals(plain(e.label))) { effects.add(e.key); return; }
        for (TextLook.Border b : TextLook.Border.values()) if (n.equals(plain(b.key)) || n.equals(plain(b.label))) { o.addProperty("style", b.key); return; }
    }

    private static String plain(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("[^A-Za-z0-9]", "").toLowerCase();
    }

    /** x, y: esquina de la zona del texto, de w de ancho. */
    public void draw(DrawContext c, TextRenderer tr, float x, float y, float w, int color, float alpha, long now, long since) {
        var m = c.getMatrices();
        int offset = 0;
        for (Row row : rows) {
            float gap = row.align.equals("justify") && row.words.size() > 1 ? (w - row.width) / (row.words.size() - 1) : 0f;
            float at = switch (row.align) { case "left", "justify" -> 0f; case "right" -> w - row.width; default -> (w - row.width) / 2f; };
            float[] run = null;
            TextLook last = null;
            for (int i = 0; i < row.words.size(); i++) {
                Word word = row.words.get(i);
                at += word.gap;
                float px = at;
                for (int k = 0; k < word.pieces.size(); k++) {
                    Piece p = word.pieces.get(k);
                    // Un degradado va de punta a punta de todo lo que lleva ese mismo efecto, no palabra por palabra
                    if (p.look != last) run = run(row, i, k, px, gap);
                    last = p.look;
                    m.pushMatrix();
                    m.translate(x + px, y + (row.height - LINE * word.scale) / 2f);
                    m.scale(word.scale, word.scale);
                    p.look.draw(c, tr, p.line, 0f, 0f, color, alpha, now, since, new TextLook.Place(offset, p.first, px - run[0], run[1], word.scale));
                    m.popMatrix();
                    offset += TextLook.count(p.line);
                    px += p.line.width * word.scale;
                }
                at += word.width + gap;
            }
            y += row.height + lineGap;
        }
    }

    private static float[] run(Row row, int word, int piece, float from, float gap) {
        TextLook look = row.words.get(word).pieces.get(piece).look;
        float at = from, end = from;
        for (int i = word; i < row.words.size(); i++) {
            Word w = row.words.get(i);
            if (i > word) at += gap + w.gap;
            for (int k = i == word ? piece : 0; k < w.pieces.size(); k++) {
                if (w.pieces.get(k).look != look) return new float[]{from, end - from};
                at += w.pieces.get(k).line.width * w.scale;
                end = at;
            }
        }
        return new float[]{from, end - from};
    }
}
