package com.crissyjuanxd.viciontguis.client.gui.engine;

import java.util.function.Function;

/**
 * Cuentas y condiciones con variables: {@code {vida}/{vida_max}}, {@code {nivel} >= 10 && {mundo} == "nether"}.
 * Se lee una vez y después solo se calcula. Los valores son texto, número o sí/no.
 */
public final class Expr {
    private interface Node { Object get(Function<String, String> vars); }

    private final Node root;
    public final boolean usesVars;

    private Expr(Node root, boolean usesVars) {
        this.root = root;
        this.usesVars = usesVars;
    }

    /** Devuelve null si el texto no es una expresión válida. */
    public static Expr parse(String source) {
        if (source == null || source.isBlank()) return null;
        try {
            Parser p = new Parser(source);
            Node node = p.or();
            p.skip();
            return p.i == p.s.length() ? new Expr(node, p.vars) : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    public boolean test(Function<String, String> vars) {
        return bool(eval(vars));
    }

    public double number(Function<String, String> vars, double fallback) {
        Object v = eval(vars);
        if (v instanceof Boolean b) return b ? 1 : 0;
        Double d = toNumber(v);
        return d == null || !Double.isFinite(d) ? fallback : d;
    }

    private Object eval(Function<String, String> vars) {
        try {
            return root.get(vars);
        } catch (RuntimeException e) {
            return "";
        }
    }

    private static boolean bool(Object v) {
        if (v instanceof Boolean b) return b;
        Double d = toNumber(v);
        if (d != null) return d != 0;
        String s = String.valueOf(v).trim().toLowerCase();
        return !s.isEmpty() && !s.equals("false") && !s.equals("no");
    }

    private static Double toNumber(Object v) {
        if (v instanceof Double d) return d;
        if (v instanceof Boolean) return null;
        try {
            return Double.valueOf(String.valueOf(v).trim().replace(",", ""));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static double num(Object v) {
        if (v instanceof Boolean b) return b ? 1 : 0;
        Double d = toNumber(v);
        return d == null ? 0 : d;
    }

    /** "si" y "no" escritos en una variable valen lo mismo que en la condición. null: no es ni una cosa ni la otra. */
    private static Boolean flag(Object v) {
        if (v instanceof Boolean b) return b;
        return switch (String.valueOf(v).trim().toLowerCase()) {
            case "si", "sí", "true", "1" -> true;
            case "no", "false", "0", "" -> false;
            default -> null;
        };
    }

    private static int compare(Object a, Object b) {
        if (a instanceof Boolean || b instanceof Boolean) {
            Boolean x = flag(a), y = flag(b);
            return x == null || y == null ? 1 : Boolean.compare(x, y);
        }
        Double x = toNumber(a), y = toNumber(b);
        if (x != null && y != null) return Double.compare(x, y);
        return String.valueOf(a).trim().compareToIgnoreCase(String.valueOf(b).trim());
    }

    private static final class Parser {
        final String s;
        int i;
        boolean vars;

        Parser(String s) { this.s = s; }

        void skip() { while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++; }

        boolean take(String op) {
            skip();
            if (!s.startsWith(op, i)) return false;
            i += op.length();
            return true;
        }

        Node or() {
            Node a = and();
            while (take("||") || word("o")) { Node l = a, r = and(); a = v -> bool(l.get(v)) || bool(r.get(v)); }
            return a;
        }

        Node and() {
            Node a = compareNode();
            while (take("&&") || word("y")) { Node l = a, r = compareNode(); a = v -> bool(l.get(v)) && bool(r.get(v)); }
            return a;
        }

        /** "y" y "o" sueltas, para escribir condiciones como se hablan. */
        boolean word(String w) {
            skip();
            int end = i + w.length();
            if (!s.regionMatches(true, i, w, 0, w.length()) || i == 0 || end >= s.length()) return false;
            if (!Character.isWhitespace(s.charAt(end)) || !Character.isWhitespace(s.charAt(i - 1))) return false;
            i = end;
            return true;
        }

        Node compareNode() {
            Node a = sum();
            if (take("==") || take("=")) { Node b = sum(); return v -> compare(a.get(v), b.get(v)) == 0; }
            if (take("!=")) { Node b = sum(); return v -> compare(a.get(v), b.get(v)) != 0; }
            if (take("<=")) { Node b = sum(); return v -> compare(a.get(v), b.get(v)) <= 0; }
            if (take(">=")) { Node b = sum(); return v -> compare(a.get(v), b.get(v)) >= 0; }
            if (take("<")) { Node b = sum(); return v -> compare(a.get(v), b.get(v)) < 0; }
            if (take(">")) { Node b = sum(); return v -> compare(a.get(v), b.get(v)) > 0; }
            return a;
        }

        Node sum() {
            Node a = product();
            while (true) {
                Node l = a;
                if (take("+")) { Node r = product(); a = v -> num(l.get(v)) + num(r.get(v)); }
                else if (take("-")) { Node r = product(); a = v -> num(l.get(v)) - num(r.get(v)); }
                else return a;
            }
        }

        Node product() {
            Node a = unary();
            while (true) {
                Node l = a;
                if (take("*")) { Node r = unary(); a = v -> num(l.get(v)) * num(r.get(v)); }
                else if (take("/")) { Node r = unary(); a = v -> { double d = num(r.get(v)); return d == 0 ? 0d : num(l.get(v)) / d; }; }
                else if (take("%")) { Node r = unary(); a = v -> { double d = num(r.get(v)); return d == 0 ? 0d : num(l.get(v)) % d; }; }
                else return a;
            }
        }

        Node unary() {
            skip();
            if (i < s.length() && s.charAt(i) == '!' && !s.startsWith("!=", i)) { i++; Node a = unary(); return v -> !bool(a.get(v)); }
            if (take("-")) { Node a = unary(); return v -> -num(a.get(v)); }
            return atom();
        }

        Node atom() {
            skip();
            char c = s.charAt(i);
            if (c == '(') {
                i++;
                Node a = or();
                if (!take(")")) throw new IllegalArgumentException();
                return a;
            }
            if (c == '{') {
                int end = s.indexOf('}', i);
                if (end < 0) throw new IllegalArgumentException();
                String name = s.substring(i + 1, end);
                i = end + 1;
                vars = true;
                return v -> { String x = v.apply(name); return x == null ? "" : x; };
            }
            if (c == '"' || c == '\'') {
                int end = s.indexOf(c, i + 1);
                if (end < 0) throw new IllegalArgumentException();
                String text = s.substring(i + 1, end);
                i = end + 1;
                return v -> text;
            }
            int from = i;
            while (i < s.length() && (Character.isLetterOrDigit(s.charAt(i)) || "._:".indexOf(s.charAt(i)) >= 0)) i++;
            if (from == i) throw new IllegalArgumentException();
            String word = s.substring(from, i);
            Double d = toNumber(word);
            if (d != null) return v -> d;
            if (word.equalsIgnoreCase("true") || word.equalsIgnoreCase("si") || word.equalsIgnoreCase("sí")) return v -> true;
            if (word.equalsIgnoreCase("false") || word.equalsIgnoreCase("no")) return v -> false;
            return v -> word;
        }
    }
}
