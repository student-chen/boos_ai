package com.bossai.common.security;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 富文本白名单清洗（防 XSS）。离线环境未引入 jsoup，采用无依赖的标签/属性级白名单解析。
 * 文章等允许 HTML 的字段写入与输出时均需经过本类。
 */
public final class HtmlSanitizer {

    private HtmlSanitizer() {
    }

    private static final Set<String> ALLOWED_TAGS = new HashSet<>(Arrays.asList(
            "p", "br", "h1", "h2", "h3", "h4", "h5", "h6", "strong", "b", "em", "i", "u", "s", "del", "ins",
            "span", "div", "ul", "ol", "li", "blockquote", "pre", "code", "a", "img", "hr", "sub", "sup",
            "table", "thead", "tbody", "tfoot", "tr", "th", "td", "figure", "figcaption", "small", "mark"));

    private static final Set<String> VOID_TAGS = new HashSet<>(Arrays.asList("br", "hr", "img"));

    private static final Set<String> DROP_CONTENT = new HashSet<>(Arrays.asList(
            "script", "style", "iframe", "frame", "frameset", "object", "embed", "applet", "svg", "math",
            "template", "noscript", "form", "input", "button", "textarea", "select", "option", "optgroup",
            "title", "head", "meta", "link", "base", "noframes", "xmp", "plaintext", "param", "source"));

    private static final Map<String, Set<String>> ATTRS = new HashMap<>();

    static {
        Set<String> global = new HashSet<>(Arrays.asList("class", "style", "title", "align"));
        ATTRS.put("a", new HashSet<>(Arrays.asList("href", "target", "rel", "title", "class", "style")));
        ATTRS.put("img", new HashSet<>(Arrays.asList("src", "alt", "width", "height", "title", "class", "style")));
        ATTRS.put("td", new HashSet<>(Arrays.asList("colspan", "rowspan", "align", "class", "style", "width")));
        ATTRS.put("th", new HashSet<>(Arrays.asList("colspan", "rowspan", "align", "class", "style", "width")));
        ATTRS.put("table", new HashSet<>(Arrays.asList("border", "cellpadding", "cellspacing", "width", "class", "style")));
        ATTRS.put("p", global);
        ATTRS.put("div", global);
        ATTRS.put("span", global);
        ATTRS.put("blockquote", global);
        ATTRS.put("pre", global);
        ATTRS.put("code", global);
        ATTRS.put("h1", global);
        ATTRS.put("h2", global);
        ATTRS.put("h3", global);
        ATTRS.put("h4", global);
        ATTRS.put("h5", global);
        ATTRS.put("h6", global);
        ATTRS.put("ul", global);
        ATTRS.put("ol", global);
        ATTRS.put("li", global);
        ATTRS.put("figure", global);
        ATTRS.put("figcaption", global);
    }

    private static final Set<String> STYLE_PROPS = new HashSet<>(Arrays.asList(
            "color", "background-color", "background", "text-align", "text-decoration", "text-indent",
            "font-size", "font-weight", "font-style", "font-family", "line-height", "letter-spacing",
            "margin", "margin-top", "margin-right", "margin-bottom", "margin-left",
            "padding", "padding-top", "padding-right", "padding-bottom", "padding-left",
            "border", "border-top", "border-right", "border-bottom", "border-left", "border-color",
            "border-width", "border-style", "border-radius", "width", "max-width", "height", "max-height",
            "display", "white-space", "vertical-align", "list-style-type", "overflow"));

    public static String sanitize(String html) {
        if (html == null || html.isEmpty()) {
            return html;
        }
        StringBuilder out = new StringBuilder(html.length());
        int n = html.length();
        int i = 0;
        while (i < n) {
            char c = html.charAt(i);
            if (c != '<') {
                out.append(c);
                i++;
                continue;
            }
            if (html.startsWith("<!--", i)) {
                int end = html.indexOf("-->", i + 4);
                i = end < 0 ? n : end + 3;
                continue;
            }
            if (i + 1 >= n) {
                out.append("&lt;");
                break;
            }
            char next = html.charAt(i + 1);
            if (next == '!' || next == '?') {
                int end = html.indexOf('>', i + 1);
                i = end < 0 ? n : end + 1;
                continue;
            }
            int j = i + 1;
            boolean closing = html.charAt(j) == '/';
            if (closing) {
                j++;
            }
            int nameStart = j;
            while (j < n) {
                char ch = html.charAt(j);
                if (Character.isLetterOrDigit(ch) || ch == '-' || ch == ':' || ch == '_') {
                    j++;
                } else {
                    break;
                }
            }
            if (j == nameStart || !Character.isLetter(html.charAt(nameStart))) {
                out.append("&lt;");
                i++;
                continue;
            }
            String tag = html.substring(nameStart, j).toLowerCase(Locale.ROOT);
            int tagEnd = findTagEnd(html, j);
            if (tagEnd < 0) {
                out.append("&lt;");
                i++;
                continue;
            }
            String inner = html.substring(j, tagEnd);
            i = tagEnd + 1;

            if (DROP_CONTENT.contains(tag)) {
                if (!closing && !inner.trim().endsWith("/")) {
                    int close = findClosingTag(html, i, tag);
                    if (close < 0) {
                        i = n;
                    } else {
                        int closeEnd = html.indexOf('>', close);
                        i = closeEnd < 0 ? n : closeEnd + 1;
                    }
                }
                continue;
            }
            if (!ALLOWED_TAGS.contains(tag)) {
                // 未在白名单内的标签仅丢弃标签本身，保留内部文本
                continue;
            }
            if (closing) {
                if (!VOID_TAGS.contains(tag)) {
                    out.append("</").append(tag).append('>');
                }
                continue;
            }

            Map<String, String> attrs = parseAttributes(inner);
            Set<String> allowed = ATTRS.get(tag);
            StringBuilder t = new StringBuilder();
            t.append('<').append(tag);
            boolean selfClose = VOID_TAGS.contains(tag) || inner.trim().endsWith("/");
            boolean blankTarget = false;
            if (allowed != null) {
                for (Map.Entry<String, String> e : attrs.entrySet()) {
                    String name = e.getKey();
                    if (!allowed.contains(name)) {
                        continue;
                    }
                    String value = e.getValue() == null ? "" : e.getValue();
                    if ("href".equals(name) || "src".equals(name)) {
                        value = sanitizeUrl(value, tag);
                        if (value == null) {
                            continue;
                        }
                    } else if ("style".equals(name)) {
                        value = sanitizeStyle(value);
                        if (value == null || value.isEmpty()) {
                            continue;
                        }
                    } else if ("target".equals(name)) {
                        if (!"_blank".equals(value)) {
                            continue;
                        }
                        blankTarget = true;
                    } else if ("rel".equals(name)) {
                        continue;
                    } else if ("class".equals(name) || "align".equals(name)) {
                        value = value.replaceAll("[^a-zA-Z0-9 _\\-]", "");
                    } else if ("width".equals(name) || "height".equals(name)
                            || "colspan".equals(name) || "rowspan".equals(name)
                            || "border".equals(name) || "cellpadding".equals(name) || "cellspacing".equals(name)) {
                        value = value.replaceAll("[^0-9%]", "");
                        if (value.isEmpty()) {
                            continue;
                        }
                    }
                    t.append(' ').append(name).append("=\"").append(escapeAttr(value)).append('"');
                }
            }
            if ("a".equals(tag) && blankTarget) {
                t.append(" rel=\"noopener noreferrer\"");
            }
            t.append(selfClose ? "/>" : ">");
            out.append(t);
        }
        return out.toString();
    }

    private static int findTagEnd(String html, int from) {
        char quote = 0;
        for (int i = from; i < html.length(); i++) {
            char c = html.charAt(i);
            if (quote != 0) {
                if (c == quote) {
                    quote = 0;
                }
            } else if (c == '"' || c == '\'') {
                quote = c;
            } else if (c == '>') {
                return i;
            } else if (c == '<') {
                return -1;
            }
        }
        return -1;
    }

    private static int findClosingTag(String html, int from, String tag) {
        String needle = "</" + tag;
        String lower = html.toLowerCase(Locale.ROOT);
        int idx = from;
        while (true) {
            int p = lower.indexOf(needle, idx);
            if (p < 0) {
                return -1;
            }
            int after = p + needle.length();
            if (after >= lower.length()) {
                return p;
            }
            char ch = lower.charAt(after);
            if (ch == '>' || Character.isWhitespace(ch)) {
                return p;
            }
            idx = after;
        }
    }

    private static Map<String, String> parseAttributes(String inner) {
        Map<String, String> attrs = new LinkedHashMap<>();
        int n = inner.length();
        int i = 0;
        while (i < n) {
            while (i < n && (Character.isWhitespace(inner.charAt(i)) || inner.charAt(i) == '/')) {
                i++;
            }
            if (i >= n) {
                break;
            }
            int ns = i;
            while (i < n) {
                char c = inner.charAt(i);
                if (Character.isWhitespace(c) || c == '=' || c == '/' || c == '>') {
                    break;
                }
                i++;
            }
            if (i == ns) {
                i++;
                continue;
            }
            String name = inner.substring(ns, i).toLowerCase(Locale.ROOT);
            while (i < n && Character.isWhitespace(inner.charAt(i))) {
                i++;
            }
            String value = "";
            if (i < n && inner.charAt(i) == '=') {
                i++;
                while (i < n && Character.isWhitespace(inner.charAt(i))) {
                    i++;
                }
                if (i < n && (inner.charAt(i) == '"' || inner.charAt(i) == '\'')) {
                    char q = inner.charAt(i++);
                    int vs = i;
                    while (i < n && inner.charAt(i) != q) {
                        i++;
                    }
                    value = inner.substring(vs, Math.min(i, n));
                    if (i < n) {
                        i++;
                    }
                } else {
                    int vs = i;
                    while (i < n && !Character.isWhitespace(inner.charAt(i)) && inner.charAt(i) != '>') {
                        i++;
                    }
                    value = inner.substring(vs, i);
                }
            }
            if (!attrs.containsKey(name)) {
                attrs.put(name, decodeEntities(value));
            }
        }
        return attrs;
    }

    private static String sanitizeUrl(String raw, String tag) {
        String v = raw == null ? "" : raw.trim();
        if (v.isEmpty()) {
            return null;
        }
        StringBuilder clean = new StringBuilder();
        for (int i = 0; i < v.length(); i++) {
            char c = v.charAt(i);
            if (c > 0x20 && c != 0x7f) {
                clean.append(c);
            }
        }
        String compact = clean.toString();
        String lower = compact.toLowerCase(Locale.ROOT);
        int colon = lower.indexOf(':');
        int slash = lower.indexOf('/');
        int hash = lower.indexOf('#');
        int question = lower.indexOf('?');
        boolean hasScheme = colon > 0 && (slash < 0 || colon < slash) && (hash < 0 || colon < hash) && (question < 0 || colon < question);
        if (hasScheme) {
            String scheme = lower.substring(0, colon);
            if ("a".equals(tag)) {
                if (!"http".equals(scheme) && !"https".equals(scheme) && !"mailto".equals(scheme) && !"tel".equals(scheme)) {
                    return null;
                }
            } else if ("img".equals(tag)) {
                if (!"http".equals(scheme) && !"https".equals(scheme)) {
                    return null;
                }
            } else {
                return null;
            }
        } else if (lower.startsWith("//")) {
            return null;
        }
        if (lower.contains("javascript:") || lower.contains("vbscript:") || lower.contains("data:text/html")) {
            return null;
        }
        return compact;
    }

    private static String sanitizeStyle(String raw) {
        if (raw == null) {
            return null;
        }
        String lower = raw.toLowerCase(Locale.ROOT);
        if (lower.contains("expression") || lower.contains("javascript:") || lower.contains("vbscript:")
                || lower.contains("url(") || lower.contains("@import") || lower.contains("behavior")
                || lower.contains("-moz-binding") || lower.contains("position:fixed") || lower.contains("position: absolute")
                || lower.contains("/*") || lower.contains("<") || lower.contains(">") || lower.contains("\\")) {
            return null;
        }
        StringBuilder out = new StringBuilder();
        for (String decl : raw.split(";")) {
            int idx = decl.indexOf(':');
            if (idx <= 0) {
                continue;
            }
            String prop = decl.substring(0, idx).trim().toLowerCase(Locale.ROOT);
            String val = decl.substring(idx + 1).trim();
            if (!STYLE_PROPS.contains(prop) || val.isEmpty()) {
                continue;
            }
            if (!val.matches("[#%(),.\\-a-zA-Z0-9 ']+")) {
                continue;
            }
            if (out.length() > 0) {
                out.append(';');
            }
            out.append(prop).append(':').append(val);
        }
        return out.toString();
    }

    private static String decodeEntities(String s) {
        if (s == null || s.indexOf('&') < 0) {
            return s == null ? "" : s;
        }
        StringBuilder out = new StringBuilder(s.length());
        int i = 0;
        int n = s.length();
        while (i < n) {
            char c = s.charAt(i);
            if (c == '&') {
                int semi = s.indexOf(';', i + 1);
                if (semi > i && semi - i <= 10) {
                    String ent = s.substring(i + 1, semi);
                    String decoded = decodeEntity(ent);
                    if (decoded != null) {
                        out.append(decoded);
                        i = semi + 1;
                        continue;
                    }
                }
            }
            out.append(c);
            i++;
        }
        return out.toString();
    }

    private static String decodeEntity(String ent) {
        String lower = ent.toLowerCase(Locale.ROOT);
        if ("amp".equals(lower)) {
            return "&";
        }
        if ("lt".equals(lower)) {
            return "<";
        }
        if ("gt".equals(lower)) {
            return ">";
        }
        if ("quot".equals(lower)) {
            return "\"";
        }
        if ("apos".equals(lower) || "#39".equals(lower)) {
            return "'";
        }
        if ("nbsp".equals(lower)) {
            return " ";
        }
        if ("colon".equals(lower)) {
            return ":";
        }
        if ("tab".equals(lower) || "newline".equals(lower)) {
            return " ";
        }
        try {
            if (ent.startsWith("#x") || ent.startsWith("#X")) {
                int cp = Integer.parseInt(ent.substring(2), 16);
                if (cp > 0 && cp < 0x110000) {
                    return new String(Character.toChars(cp));
                }
            } else if (ent.startsWith("#")) {
                int cp = Integer.parseInt(ent.substring(1));
                if (cp > 0 && cp < 0x110000) {
                    return new String(Character.toChars(cp));
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static String escapeAttr(String v) {
        if (v == null) {
            return "";
        }
        return v.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
}
