package me.phoenixra.multiversion.gradle.stonecutter.tools.renames;

import me.phoenixra.multiversion.gradle.McVersionInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A name Minecraft changed in version {@code since}.
 */
public record RenameRecord(Type type, String since, String oldName, String newName) {

    public enum Type {
        /** A class: its dotted and slashed full names, its nested classes, and the name code writes after the import. */
        CLASS,
        /** A literal, outside any class name. */
        TEXT
    }

    /** One regex replacement: what to find where the rename happened, what to find where it hasn't, and what to write. */
    public record Replacement(String oldPattern, String newPattern, String name) {
        /** The name as a regex replacement, where {@code $} and {@code \} are special. */
        public String quotedName() {
            return Matcher.quoteReplacement(name);
        }
    }

    /** Whether the rename happened by {@code version}. */
    public boolean happenedBy(String version) {
        return McVersionInfo.compare(version, since) >= 0;
    }

    /**
     * The replacements that write {@code name}, what a version calls this class or text. A class has one for its dotted
     * names, one for its slashed names, and one for the name code writes after the import when the rename changes it.
     */
    public List<Replacement> replacements(String name) {
        if (type == Type.TEXT) {
            return List.of(new Replacement(Pattern.quote(oldName), Pattern.quote(newName), name));
        }
        List<Replacement> replacements = new ArrayList<>();
        replacements.add(new Replacement(fullPattern(dotted(oldName)), fullPattern(dotted(newName)), dotted(name)));
        replacements.add(new Replacement(fullPattern(slashed(oldName)), fullPattern(slashed(newName)), slashed(name)));
        if (!bareName(oldName).equals(bareName(newName))) {
            replacements.add(new Replacement(barePattern(bareName(oldName)), barePattern(bareName(newName)),
                    bareName(name)));
        }
        return replacements;
    }

    // a full name, followed by its nested classes
    private static String fullPattern(String name) {
        return Pattern.quote(name) + "\\b";
    }

    // a name never inside a full name: not right after a letter, digit, dot or slash
    private static String barePattern(String name) {
        return "(?<![\\w./])" + Pattern.quote(name) + "\\b";
    }

    private static String dotted(String name) {
        return name.replace('$', '.');
    }

    private static String slashed(String name) {
        return name.replace('.', '/');
    }

    // the part after the package, as code writes it: VertexFormat$Mode is VertexFormat.Mode
    private static String bareName(String name) {
        return dotted(name.substring(name.lastIndexOf('.') + 1));
    }
}
