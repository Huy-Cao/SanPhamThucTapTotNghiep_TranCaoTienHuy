package com.example.appchamsocbenhnhan.api;

import java.util.LinkedHashMap;
import java.util.Map;

public final class Json {

    private Json() {
    }

    public static String quote(String s) {
        if (s == null) {
            return "null";
        }
        StringBuilder sb = new StringBuilder(s.length() + 16).append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"':  sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.append('"').toString();
    }

    public static String obj(Object... kv) {
        if (kv.length % 2 != 0) {
            throw new IllegalArgumentException("Can so luong chan khoa va gia tri");
        }
        StringBuilder sb = new StringBuilder("{");
        for (int i = 0; i < kv.length; i += 2) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(quote(String.valueOf(kv[i]))).append(':').append(value(kv[i + 1]));
        }
        return sb.append('}').toString();
    }

    private static String value(Object v) {
        if (v == null) {
            return "null";
        }
        if (v instanceof Number || v instanceof Boolean) {
            return String.valueOf(v);
        }
        return quote(String.valueOf(v));
    }

    public static Map<String, String> parse(String body) {
        Map<String, String> out = new LinkedHashMap<>();
        if (body == null) {
            return out;
        }
        int i = body.indexOf('{');
        if (i < 0) {
            return out;
        }
        i++;
        while (i < body.length()) {
            i = skipWs(body, i);
            if (i >= body.length() || body.charAt(i) == '}') {
                break;
            }
            if (body.charAt(i) != '"') {
                return out;
            }
            StringBuilder key = new StringBuilder();
            i = readString(body, i, key);
            i = skipWs(body, i);
            if (i >= body.length() || body.charAt(i) != ':') {
                return out;
            }
            i = skipWs(body, i + 1);
            if (i >= body.length()) {
                return out;
            }
            StringBuilder val = new StringBuilder();
            if (body.charAt(i) == '"') {
                i = readString(body, i, val);
            } else {
                while (i < body.length() && body.charAt(i) != ',' && body.charAt(i) != '}') {
                    val.append(body.charAt(i++));
                }
            }
            out.put(key.toString(), val.toString().trim());
            i = skipWs(body, i);
            if (i < body.length() && body.charAt(i) == ',') {
                i++;
            }
        }
        return out;
    }

    private static int skipWs(String s, int i) {
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) {
            i++;
        }
        return i;
    }

    private static int readString(String s, int i, StringBuilder out) {
        i++;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c == '"') {
                return i + 1;
            }
            if (c == '\\' && i + 1 < s.length()) {
                char n = s.charAt(++i);
                switch (n) {
                    case 'n': out.append('\n'); break;
                    case 'r': out.append('\r'); break;
                    case 't': out.append('\t'); break;
                    case 'u':
                        if (i + 4 < s.length()) {
                            out.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16));
                            i += 4;
                        }
                        break;
                    default: out.append(n);
                }
            } else {
                out.append(c);
            }
            i++;
        }
        return i;
    }
}
