package me.phoenixra.multiversion.gradle.stonecutter.tools.renames;

import me.phoenixra.multiversion.gradle.common.framework.version.McVersionInfo;
import org.gradle.api.GradleException;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A name Minecraft changed in version {@code since}.
 */
public record RenameRecord(Type type, String since, String oldName, String newName) {
    private static final Pattern CLASS_NAME = Pattern.compile("[A-Za-z_$][\\w$]*(?:\\.[A-Za-z_$][\\w$]*)*");

    public enum Type {
        CLASS,
        TEXT
    }


    public record Replacement(String oldPattern, String newPattern, String name) {
        public String quotedName() {
            return Matcher.quoteReplacement(name);
        }
    }

    public RenameRecord {
        String declared = declared(type, since, oldName, newName);
        try {
            McVersionInfo.numbers(since);
        } catch (GradleException noRelease) {
            throw new GradleException(declared + ": " + noRelease.getMessage());
        }
        if (oldName.isEmpty() || newName.isEmpty()) {
            throw new GradleException(declared + ": a rename needs both names. An empty one would be found between any"
                    + " two characters of every source.");
        }
        if (type == Type.CLASS && !(CLASS_NAME.matcher(oldName).matches() && CLASS_NAME.matcher(newName).matches())) {
            throw new GradleException(declared + ": a class is written with dots, and a nested class with $, as in"
                    + " a.b.Outer$Inner.");
        }
    }

    public @Nullable String doubt() {
        for (String name : List.of(oldName, newName)) {
            List<String> parts = List.of(name.split("\\."));
            for (int i = 0; type == Type.CLASS && i < parts.size() - 1; i++) {
                if (Character.isUpperCase(parts.get(i).charAt(0))) {
                    List<String> nested = parts.subList(i + 1, parts.size());
                    return declared(type, since, oldName, newName) + ": " + name + " reads as the class "
                            + parts.get(parts.size() - 1) + " in the package " + name.substring(0, name.lastIndexOf('.'))
                            + ". If " + String.join(".", nested) + " is nested in the class " + parts.get(i) + ", write "
                            + String.join(".", parts.subList(0, i + 1)) + "$" + String.join("$", nested)
                            + ": with the dot, its short name and its name with slashes are not found. A Groovy"
                            + " script needs single quotes around a name with $.";
                }
            }
        }
        return null;
    }

    private static String declared(Type type, String since, String oldName, String newName) {
        return (type == Type.TEXT ? "text" : "clazz") + "(\"" + since + "\", \"" + oldName + "\", \"" + newName + "\")";
    }

    public boolean isValidFor(String version) {
        return McVersionInfo.compare(version, since) >= 0;
    }

    public List<Replacement> replacements(String name) {
        if (type == Type.TEXT) {
            return List.of(new Replacement(Pattern.quote(oldName), Pattern.quote(newName), name));
        }
        return List.of(
                new Replacement(fullPattern(dotted(oldName)), fullPattern(dotted(newName)), dotted(name)),
                new Replacement(fullPattern(slashed(oldName)), fullPattern(slashed(newName)), slashed(name)));
    }
    public boolean hasShortName() {
        return type == Type.CLASS && !bareName(oldName).equals(bareName(newName));
    }


    public String shortPattern(boolean old, String name, SourceImports written, UnaryOperator<String> inVersion) {
        String each = old ? oldName : newName;
        String simple = simpleName(each);
        boolean byOwnName = !simple.equals(bareName(each)) && !written.declared().contains(simple)
                && written.classes().stream().anyMatch(imported -> simpleName(imported).equals(simple)
                        && inVersion.apply(imported).equals(dotted(name)));
        return byOwnName
                ? "(?<![\\w./])(?:" + Pattern.quote(bareName(each)) + "|" + Pattern.quote(simple) + ")\\b"
                : barePattern(bareName(each));
    }


    public String shortName(String name, SourceImports imports) {
        String simple = simpleName(name);
        boolean byOwnName = imports.classes().contains(dotted(name)) && !imports.declared().contains(simple)
                && !imports.classes().contains(outer(name)) && !imports.packages().contains(packageOf(name));
        return byOwnName ? simple : bareName(name);
    }

    public String lastWord(boolean old) {
        String name = old ? oldName : newName;
        return type == Type.TEXT ? name : simpleName(name);
    }

    public boolean isImportedBy(SourceImports imports, String name, UnaryOperator<String> inVersion) {
        return ownNames(name, inVersion).anyMatch(imports.classes()::contains)
                || Stream.of(oldName, newName, name).anyMatch(each -> imports.packages().contains(packageOf(each)));
    }

    public @Nullable String rivalIn(SourceImports imports, String name, UnaryOperator<String> inVersion) {
        return rivals(imports.classes(), name, inVersion).findFirst().orElse(null);
    }

    public @Nullable String packageRivalIn(String text, Set<String> packageClasses, String name,
                                           UnaryOperator<String> inVersion) {
        return rivals(packageClasses, name, inVersion)
                .filter(rival -> Pattern.compile(barePattern(rival.substring(rival.lastIndexOf('.') + 1))).matcher(text).find())
                .findFirst().orElse(null);
    }

    private Stream<String> rivals(Set<String> classes, String name, UnaryOperator<String> inVersion) {
        Set<String> shortNames = Stream.of(oldName, newName, name)
                .map(each -> outer(each).substring(outer(each).lastIndexOf('.') + 1)).collect(Collectors.toSet());
        List<String> named = classes.stream()
                .filter(other -> shortNames.contains(other.substring(other.lastIndexOf('.') + 1))).sorted().toList();
        if (named.isEmpty()) {
            return Stream.empty();
        }
        Set<String> own = ownNames(name, inVersion).collect(Collectors.toSet());
        return named.stream().filter(other -> !own.contains(other));
    }

    private Stream<String> ownNames(String name, UnaryOperator<String> inVersion) {
        return Stream.of(oldName, newName, name).flatMap(each -> Stream.of(dotted(each), outer(each)))
                .flatMap(each -> Stream.of(each, inVersion.apply(each)));
    }

    private static String outer(String name) {
        return name.contains("$") ? name.substring(0, name.indexOf('$')) : name;
    }
    private static String packageOf(String name) {
        return outer(name).substring(0, Math.max(0, outer(name).lastIndexOf('.')));
    }
    private static String fullPattern(String name) {
        String quoted = Pattern.quote(name);
        return quoted + "(?<![a-z0-9_$]" + quoted + ")(?<![\\w$][./]" + quoted + ")\\b";
    }
    private static String barePattern(String name) {
        return "(?<![\\w./])" + Pattern.quote(name) + "\\b";
    }
    private static String dotted(String name) {
        return name.replace('$', '.');
    }
    private static String slashed(String name) {
        return name.replace('.', '/');
    }
    private static String bareName(String name) {
        return dotted(name.substring(name.lastIndexOf('.') + 1));
    }
    private static String simpleName(String name) {
        return name.substring(Math.max(name.lastIndexOf('.'), name.lastIndexOf('$')) + 1);
    }
}
