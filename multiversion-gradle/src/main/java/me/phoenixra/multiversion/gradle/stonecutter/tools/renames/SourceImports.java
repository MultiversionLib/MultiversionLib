package me.phoenixra.multiversion.gradle.stonecutter.tools.renames;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record SourceImports(Set<String> classes, Set<String> packages, Set<String> declared) {
    private static final Pattern IMPORT = Pattern.compile("(?m)\\bimport\\s+([\\w.]+?)(\\.\\*|\\._)?[ \\t]*(?:;|$)");
    private static final Pattern PACKAGE = Pattern.compile("(?m)^[\\s\\uFEFF]*package\\s+([\\w.]+)[ \\t]*(?:;|$)");
    private static final Pattern DECLARED = Pattern.compile(
            "(?<![\\w$.])(?:class|interface|enum|record)\\s+([A-Za-z_$][\\w$]*)");

    public static SourceImports of(String text) {
        Set<String> classes = new HashSet<>();
        Set<String> packages = new HashSet<>();
        Matcher imports = IMPORT.matcher(text);
        while (imports.find()) {
            (imports.group(2) == null ? classes : packages).add(imports.group(1));
        }
        Matcher own = PACKAGE.matcher(text);
        if (own.find()) {
            packages.add(own.group(1));
        }
        Set<String> declared = new HashSet<>();
        Matcher types = DECLARED.matcher(text);
        while (types.find()) {
            declared.add(types.group(1));
        }
        return new SourceImports(classes, packages, declared);
    }
}