package me.phoenixra.multiversion.gradle.stonecutter.tools.renames;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;


public enum CommentStyle {
    SLASHES,
    NESTED_SLASHES,
    HASH,
    XML,
    NONE;

    private static final Set<String> WITH_SLASHES = Set.of("java", "groovy", "gradle", "json5", "fsh", "vsh", "glsl");
    private static final Set<String> WITH_NESTED_SLASHES = Set.of("kt", "kts", "scala", "sc");
    private static final Set<String> WITH_HASH = Set.of("cfg", "aw", "accesswidener", "ct", "classtweaker", "yml",
            "yaml", "toml", "properties");
    private static final Set<String> WITH_XML = Set.of("xml", "html", "htm", "xhtml", "svg", "xsd", "xsl");

    public static CommentStyle of(String fileName) {
        String ending = fileName.substring(fileName.lastIndexOf('.') + 1).toLowerCase();
        if (WITH_SLASHES.contains(ending)) {
            return SLASHES;
        }
        if (WITH_NESTED_SLASHES.contains(ending)) {
            return NESTED_SLASHES;
        }
        if (WITH_HASH.contains(ending)) {
            return HASH;
        }
        return WITH_XML.contains(ending) ? XML : NONE;
    }

    public Code codeOf(String text) {
        List<int[]> comments = switch (this) {
            case SLASHES -> slashComments(text, false);
            case NESTED_SLASHES -> slashComments(text, true);
            case HASH -> hashComments(text);
            case XML -> xmlComments(text);
            case NONE -> List.of();
        };
        char[] marks = marksFor(text);
        if (comments.isEmpty() || marks == null) {
            return new Code(text, List.of(), ' ', ' ');
        }
        StringBuilder code = new StringBuilder(text.length());
        List<String> taken = new ArrayList<>();
        int from = 0;
        for (int[] comment : comments) {
            code.append(text, from, comment[0]).append(marks[0]).append(taken.size()).append(marks[1]);
            taken.add(text.substring(comment[0], comment[1]));
            from = comment[1];
        }
        return new Code(code.append(text, from, text.length()).toString(), taken, marks[0], marks[1]);
    }


    public record Code(String code, List<String> comments, char open, char close) {
        public String withComments(String code) {
            if (comments.isEmpty()) {
                return code;
            }
            StringBuilder text = new StringBuilder(code.length());
            int from = 0;
            for (int at = code.indexOf(open); at >= 0; at = code.indexOf(open, from)) {
                int end = code.indexOf(close, at);
                text.append(code, from, at).append(comments.get(Integer.parseInt(code.substring(at + 1, end))));
                from = end + 1;
            }
            return text.append(code, from, code.length()).toString();
        }
    }

    private static List<int[]> slashComments(String text, boolean nested) {
        List<int[]> comments = new ArrayList<>();
        int length = text.length();
        int at = 0;
        while (at < length) {
            char here = text.charAt(at);
            if (here == '"' || here == '\'') {
                at = endOfQuoted(text, at);
            } else if (text.startsWith("//", at)) {
                int end = endOfLine(text, at);
                comments.add(new int[]{at, end});
                at = end;
            } else if (text.startsWith("/*", at)) {
                int end = at + 2;
                for (int depth = 1; depth > 0 && end < length; ) {
                    if (text.startsWith("*/", end)) {
                        depth--;
                        end += 2;
                    } else if (nested && text.startsWith("/*", end)) {
                        depth++;
                        end += 2;
                    } else {
                        end++;
                    }
                }
                comments.add(new int[]{at, end});
                at = end;
            } else {
                at++;
            }
        }
        return comments;
    }

    private static int endOfQuoted(String text, int at) {
        char quote = text.charAt(at);
        String block = String.valueOf(quote).repeat(3);
        boolean isBlock = text.startsWith(block, at);
        for (int i = at + (isBlock ? 3 : 1); i < text.length(); i++) {
            char here = text.charAt(i);
            if (here == '\\') {
                i++;
            } else if (isBlock ? text.startsWith(block, i) : here == quote) {
                return i + (isBlock ? 3 : 1);
            } else if (!isBlock && here == '\n') {
                return i;
            }
        }
        return text.length();
    }

    private static List<int[]> hashComments(String text) {
        List<int[]> comments = new ArrayList<>();
        int line = 0;
        while (line < text.length()) {
            int end = endOfLine(text, line);
            int first = line;
            while (first < end && Character.isWhitespace(text.charAt(first))) {
                first++;
            }
            if (first < end && text.charAt(first) == '#') {
                comments.add(new int[]{first, end});
            }
            int next = text.indexOf('\n', end);
            line = next < 0 ? text.length() : next + 1;
        }
        return comments;
    }

    private static List<int[]> xmlComments(String text) {
        List<int[]> comments = new ArrayList<>();
        for (int at = text.indexOf("<!--"); at >= 0; ) {
            int close = text.indexOf("-->", at + 4);
            int end = close < 0 ? text.length() : close + 3;
            comments.add(new int[]{at, end});
            at = text.indexOf("<!--", end);
        }
        return comments;
    }

    private static int endOfLine(String text, int at) {
        int end = text.indexOf('\n', at);
        if (end < 0) {
            return text.length();
        }
        return end > at && text.charAt(end - 1) == '\r' ? end - 1 : end;
    }

    private static char[] marksFor(String text) {
        char[] marks = new char[2];
        int found = 0;
        for (char candidate = 0xE000; candidate <= 0xF8FF && found < 2; candidate++) {
            if (text.indexOf(candidate) < 0) {
                marks[found++] = candidate;
            }
        }
        return found == 2 ? marks : null;
    }
}
