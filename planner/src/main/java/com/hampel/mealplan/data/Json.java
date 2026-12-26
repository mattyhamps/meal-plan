package com.hampel.mealplan.data;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads and writes JSON with plain Java only, because JSON libraries like Jackson can't be
 * compiled for the browser.
 * Values are Map, List, String, Double, Boolean or null.
 */
public final class Json {
    private final String src;
    private int pos;

    private Json(String src) { this.src = src; }

    public static Object parse(String text) {
        Json j = new Json(text);
        Object v = j.value();
        j.space();
        if (j.pos != text.length()) throw j.bad("unexpected text after the value");
        return v;
    }

    public static String write(Object v) {
        StringBuilder sb = new StringBuilder();
        write(sb, v);
        return sb.toString();
    }

    // ------------------------------------------------------------------ reading

    private Object value() {
        space();
        if (pos >= src.length()) throw bad("unexpected end");
        char c = src.charAt(pos);
        return switch (c) {
            case '{' -> object();
            case '[' -> array();
            case '"' -> string();
            case 't' -> word("true", Boolean.TRUE);
            case 'f' -> word("false", Boolean.FALSE);
            case 'n' -> word("null", null);
            default -> number();
        };
    }

    private Map<String, Object> object() {
        Map<String, Object> out = new LinkedHashMap<>();
        pos++;
        if (closes('}')) return out;
        do {
            space();
            String key = string();
            space();
            expect(':');
            out.put(key, value());
        } while (another('}'));
        return out;
    }

    private List<Object> array() {
        List<Object> out = new ArrayList<>();
        pos++;
        if (closes(']')) return out;
        do out.add(value()); while (another(']'));
        return out;
    }

    private boolean closes(char end) {
        space();
        if (pos < src.length() && src.charAt(pos) == end) {
            pos++;
            return true;
        }
        return false;
    }

    /** After an item: true on a comma, false on the closing bracket. */
    private boolean another(char end) {
        if (closes(end)) return false;
        expect(',');
        return true;
    }

    private String string() {
        expect('"');
        StringBuilder sb = new StringBuilder();
        while (pos < src.length()) {
            char c = src.charAt(pos++);
            if (c == '"') return sb.toString();
            if (c != '\\') {
                sb.append(c);
                continue;
            }
            if (pos >= src.length()) break;
            char e = src.charAt(pos++);
            switch (e) {
                case 'n' -> sb.append('\n');
                case 't' -> sb.append('\t');
                case 'r' -> sb.append('\r');
                case 'b' -> sb.append('\b');
                case 'f' -> sb.append('\f');
                case 'u' -> {
                    if (pos + 4 > src.length()) throw bad("short \\u escape");
                    sb.append((char) Integer.parseInt(src.substring(pos, pos + 4), 16));
                    pos += 4;
                }
                case '"', '\\', '/' -> sb.append(e);
                default -> throw bad("unknown escape \\" + e);
            }
        }
        throw bad("unfinished string");
    }

    private Double number() {
        int start = pos;
        while (pos < src.length() && "+-.eE0123456789".indexOf(src.charAt(pos)) >= 0) pos++;
        if (pos == start) throw bad("unexpected character");
        return Double.parseDouble(src.substring(start, pos));
    }

    private Object word(String word, Object v) {
        if (!src.startsWith(word, pos)) throw bad("unexpected character");
        pos += word.length();
        return v;
    }

    private void expect(char c) {
        if (pos >= src.length() || src.charAt(pos) != c) throw bad("expected " + c);
        pos++;
    }

    private void space() {
        while (pos < src.length() && " \t\r\n".indexOf(src.charAt(pos)) >= 0) pos++;
    }

    private IllegalArgumentException bad(String what) {
        return new IllegalArgumentException("Bad JSON at " + pos + ": " + what);
    }

    // ------------------------------------------------------------------ writing

    private static void write(StringBuilder sb, Object v) {
        if (v == null || v instanceof Boolean) {
            sb.append(v);
        } else if (v instanceof Number n) {
            double d = n.doubleValue();
            if (Double.isNaN(d) || Double.isInfinite(d)) throw new IllegalArgumentException("JSON can't hold " + d);
            if (d == Math.rint(d) && Math.abs(d) < 1e15) sb.append((long) d); // 3, not 3.0
            else sb.append(d);
        } else if (v instanceof Map<?, ?> m) {
            char sep = '{';
            for (Map.Entry<?, ?> e : m.entrySet()) {
                sb.append(sep);
                quote(sb, (String) e.getKey());
                sb.append(':');
                write(sb, e.getValue());
                sep = ',';
            }
            sb.append(m.isEmpty() ? "{}" : "}");
        } else if (v instanceof List<?> l) {
            sb.append('[');
            for (int i = 0; i < l.size(); i++) {
                if (i > 0) sb.append(',');
                write(sb, l.get(i));
            }
            sb.append(']');
        } else {
            quote(sb, (String) v);
        }
    }

    private static void quote(StringBuilder sb, String s) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' || c == '\\') {
                sb.append('\\').append(c);
            } else if (c < ' ') {
                sb.append("\\u00").append(Character.forDigit(c >> 4, 16)).append(Character.forDigit(c & 15, 16));
            } else {
                sb.append(c);
            }
        }
        sb.append('"');
    }
}
