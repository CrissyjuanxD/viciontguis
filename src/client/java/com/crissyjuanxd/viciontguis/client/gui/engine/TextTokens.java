package com.crissyjuanxd.viciontguis.client.gui.engine;

import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * Traducciones dentro de un texto: {lang:clave}, {lang:clave|dato1|dato2} o {lang:clave~texto de reserva|dato}.
 * Se resuelven aquí, así cada jugador lo lee en su idioma. Un dato puede traer sus colores u otra traducción dentro.
 * También deja apartadas las imágenes y los items: {img:textura~alto} e {item:id~alto}.
 * Para escribir { } | ~ \ tal cual se les pone \ delante.
 */
public final class TextTokens {
    private static final String TOKEN = "{lang:", SPECIAL = "{}|~\\";
    private static final int MAX_DEPTH = 8;
    static final char ICON = '\uFDD0', ICON_END = '\uFDD1';

    private TextTokens() {}

    public static String resolve(String s) {
        if (s == null || s.isEmpty()) return "";
        s = s.replace(ICON, ' ').replace(ICON_END, ' ');
        if (s.indexOf('{') < 0 && s.indexOf('\\') < 0) return s;
        StringBuilder out = new StringBuilder(s.length() + 32);
        read(s, 0, s.length(), out, 0);
        return out.toString();
    }

    private static String part(String s, int from, int to, int depth) {
        StringBuilder out = new StringBuilder();
        read(s, from, to, out, depth);
        return out.toString();
    }

    private static void read(String s, int from, int to, StringBuilder out, int depth) {
        for (int i = from; i < to; i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < to && SPECIAL.indexOf(s.charAt(i + 1)) >= 0) {
                out.append(s.charAt(++i));
                continue;
            }
            if (c == '{' && depth < MAX_DEPTH && s.startsWith(TOKEN, i)) {
                int end = find(s, i + TOKEN.length(), to, '}');
                if (end >= 0) {
                    out.append(token(s, i + TOKEN.length(), end, depth + 1));
                    i = end;
                    continue;
                }
            }
            // Las imágenes y los items quedan marcados: así lo que venga con \\ delante se lee como texto
            if (c == '{' && (s.startsWith("{img:", i) || s.startsWith("{item:", i))) {
                int end = find(s, i + 1, to, '}');
                if (end >= 0) {
                    out.append(ICON).append(part(s, i + 1, end, depth + 1).replace(" ", "")).append(ICON_END);
                    i = end;
                    continue;
                }
            }
            out.append(c);
        }
    }

    /** Dónde está ese signo, saltando lo que haya dentro de otras llaves. -1 si no está. */
    private static int find(String s, int from, int to, char what) {
        int level = 0;
        for (int i = from; i < to; i++) {
            char c = s.charAt(i);
            if (c == '\\') i++;
            else if (c == what && level == 0) return i;
            else if (c == '{') level++;
            else if (c == '}') level--;
        }
        return -1;
    }

    private static String token(String s, int from, int to, int depth) {
        List<String> args = new ArrayList<>();
        int bar = find(s, from, to, '|'), headEnd = bar < 0 ? to : bar;
        while (bar >= 0) {
            int next = find(s, bar + 1, to, '|');
            args.add(part(s, bar + 1, next < 0 ? to : next, depth));
            bar = next;
        }
        int tilde = find(s, from, headEnd, '~');
        String key = part(s, from, tilde < 0 ? headEnd : tilde, depth).trim(), spare = tilde < 0 ? null : part(s, tilde + 1, headEnd, depth);
        if (key.isEmpty()) return "";
        try {
            return (spare == null ? Text.translatable(key, args.toArray()) : Text.translatableWithFallback(key, spare, args.toArray())).getString();
        } catch (RuntimeException e) {
            return spare == null ? key : spare;
        }
    }
}
