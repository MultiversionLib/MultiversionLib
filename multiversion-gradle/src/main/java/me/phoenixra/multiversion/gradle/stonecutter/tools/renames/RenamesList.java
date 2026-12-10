package me.phoenixra.multiversion.gradle.stonecutter.tools.renames;

import groovy.json.JsonSlurper;
import org.gradle.api.logging.Logger;
import org.gradle.api.logging.Logging;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public final class RenamesList implements Iterable<RenameRecord> {
    private static final Logger LOGGER = Logging.getLogger(RenamesList.class);
    private final List<RenameRecord> renames = new ArrayList<>();
    private final Map<String, List<RenameRecord>> orders = new ConcurrentHashMap<>();


    public void clazz(String since, String oldName, String newName) {
        RenameRecord rename = new RenameRecord(RenameRecord.Type.CLASS, since, oldName, newName);
        if (rename.doubt() != null) {
            LOGGER.warn(rename.doubt());
        }
        renames.add(rename);
        orders.clear();
    }

    public void text(String since, String oldText, String newText) {
        renames.add(new RenameRecord(RenameRecord.Type.TEXT, since, oldText, newText));
        orders.clear();
    }

    public void addAll(RenamesList others) {
        renames.addAll(others.renames);
        orders.clear();
    }

    @Override
    public Iterator<RenameRecord> iterator() {
        return Collections.unmodifiableList(renames).iterator();
    }

    public String nameIn(RenameRecord rename, String version) {
        int at = renames.indexOf(rename);
        String name;
        if (rename.isValidFor(version)) {
            name = rename.newName();
            for (RenameRecord later : renames.subList(at + 1, renames.size())) {
                if (later.type() == rename.type() && later.oldName().equals(name) && later.isValidFor(version)) {
                    name = later.newName();
                }
            }
        } else {
            name = rename.oldName();
            List<RenameRecord> earlier = new ArrayList<>(renames.subList(0, at));
            Collections.reverse(earlier);
            for (RenameRecord before : earlier) {
                if (before.type() == rename.type() && before.newName().equals(name) && !before.isValidFor(version)) {
                    name = before.oldName();
                }
            }
        }
        return name;
    }


    public String apply(String text, String version) {
        return apply(text, version, Set.of());
    }

    public String apply(String text, String version, Set<String> packageClasses) {
        return apply(text, version, packageClasses, CommentStyle.SLASHES);
    }

    public String apply(String text, String version, Set<String> packageClasses, CommentStyle comments) {
        CommentStyle.Code source = comments.codeOf(text);
        SourceImports written = SourceImports.of(source.code());
        return source.withComments(
                applyShortNames(everywhere(source.code(), version), version, packageClasses, written));
    }

    public String thereAndBack(String text, String version, String active, CommentStyle comments) {
        return apply(apply(text, version, Set.of(), comments), active, Set.of(), comments);
    }

    public boolean comesBack(String text, String version, List<String> versions, CommentStyle comments) {
        for (String written : versions) {
            try {
                if (apply(text, written, Set.of(), comments).equals(text)
                        && thereAndBack(text, version, written, comments).equals(text)) {
                    return true;
                }
            } catch (IllegalStateException notInItsNames) {
                // two classes of one short name there: the text is not written for that version
            }
        }
        return false;
    }

    private String applyShortNames(String text, String version, Set<String> packageClasses, SourceImports written) {
        String result = text;
        for (RenameRecord rename : inOrderFor(version)) {
            result = shortName(rename, result, version, packageClasses, written);
        }
        return result;
    }

    private String everywhere(String text, String version) {
        String result = text;
        for (RenameRecord rename : inOrderFor(version)) {
            result = everywhere(rename, result, version);
        }
        return result;
    }

    private List<RenameRecord> inOrderFor(String version) {
        return orders.computeIfAbsent(version, this::order);
    }

    private List<RenameRecord> order(String version) {
        List<RenameRecord> order = new ArrayList<>();
        for (int i = renames.size() - 1; i >= 0; i--) {
            if (!renames.get(i).isValidFor(version)) {
                order.add(renames.get(i));
            }
        }
        for (RenameRecord rename : renames) {
            if (rename.isValidFor(version)) {
                order.add(rename);
            }
        }
        order.sort(Comparator.comparingInt(
                (RenameRecord rename) -> -(rename.isValidFor(version) ? rename.oldName() : rename.newName()).length()));
        return List.copyOf(order);
    }

    private String everywhere(RenameRecord rename, String text, String version) {
        boolean has = rename.isValidFor(version);
        if (!text.contains(rename.lastWord(has))) {
            return text;
        }
        String result = text;
        for (RenameRecord.Replacement replacement : rename.replacements(nameIn(rename, version))) {
            String pattern = has ? replacement.oldPattern() : replacement.newPattern();
            result = result.replaceAll(pattern, replacement.quotedName());
        }
        return result;
    }

    private String shortName(RenameRecord rename, String text, String version, Set<String> packageClasses,
                             SourceImports written) {
        boolean has = rename.isValidFor(version);
        if (!rename.hasShortName() || !text.contains(rename.lastWord(has))) {
            return text;
        }
        String name = nameIn(rename, version);
        UnaryOperator<String> inVersion = className -> everywhere(className, version);
        Matcher found = Pattern.compile(rename.shortPattern(has, name, written, inVersion)).matcher(text);
        if (!found.find()) {
            return text;
        }
        SourceImports imports = SourceImports.of(text);
        if (!rename.isImportedBy(imports, name, inVersion)) {
            return text;
        }
        String rival = rename.rivalIn(imports, name, inVersion);
        if (rival != null) {
            throw new IllegalStateException("This source imports two classes that share a short name: "
                    + rename.newName().replace('$', '.') + " (" + rename.oldName().replace('$', '.') + " before "
                    + rename.since() + ") and " + rival + ". A rename can't tell them apart: write one of them with"
                    + " its full name, without an import.");
        }
        String own = rename.packageRivalIn(text, packageClasses, name, inVersion);
        if (own != null) {
            throw new IllegalStateException("This source uses two classes that share a short name: "
                    + rename.newName().replace('$', '.') + " (" + rename.oldName().replace('$', '.') + " before "
                    + rename.since() + ") and " + own + ", a class of its own package. A rename can't tell them apart:"
                    + " write the first with its full name here, without an import.");
        }
        return found.replaceAll(Matcher.quoteReplacement(rename.shortName(name, imports)));
    }

    public String signature(String version) {
        return renames.stream()
                .map(rename -> rename.type() + " " + (rename.isValidFor(version) ? rename.oldName() : rename.newName())
                        + " > " + nameIn(rename, version))
                .collect(Collectors.joining("\n"));
    }


    public static RenamesList builtInList() {
        RenamesList renames = new RenamesList();
        for (Map<String, String> rename : readJson()) {
            String since = rename.get("since");
            String oldName = rename.get("old");
            String newName = rename.get("new");
            switch (rename.get("type")) {
                case "class" -> renames.clazz(since, oldName, newName);
                case "text" -> renames.text(since, oldName, newName);
                default -> throw new IllegalStateException("Unknown type in minecraft-renames.json: " + rename);
            }
        }
        return renames;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, String>> readJson() {
        try (InputStream json = RenamesList.class.getResourceAsStream("/multiversion/minecraft-renames.json")) {
            return (List<Map<String, String>>) new JsonSlurper().parse(json, "UTF-8");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}