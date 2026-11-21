package me.phoenixra.multiversion.gradle.stonecutter.tools.renames;

import groovy.json.JsonSlurper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Renames in the order they are declared. A rename of a name that an earlier one gave continues it.
 */
public final class RenamesList implements Iterable<RenameRecord> {
    private final List<RenameRecord> renames = new ArrayList<>();

    /** A class Minecraft renamed or moved, by its full names. A {@code $} starts a nested class. */
    public void clazz(String since, String oldName, String newName) {
        renames.add(new RenameRecord(RenameRecord.Type.CLASS, since, oldName, newName));
    }

    public void text(String since, String oldText, String newText) {
        renames.add(new RenameRecord(RenameRecord.Type.TEXT, since, oldText, newText));
    }

    public void addAll(RenamesList others) {
        renames.addAll(others.renames);
    }

    @Override
    public Iterator<RenameRecord> iterator() {
        return Collections.unmodifiableList(renames).iterator();
    }

    /** What {@code version} calls the class or text that {@code rename} renamed, counting its other renames. */
    public String nameIn(RenameRecord rename, String version) {
        int at = renames.indexOf(rename);
        String name;
        if (rename.happenedBy(version)) {
            name = rename.newName();
            for (RenameRecord later : renames.subList(at + 1, renames.size())) {
                if (later.type() == rename.type() && later.oldName().equals(name) && later.happenedBy(version)) {
                    name = later.newName();
                }
            }
        } else {
            name = rename.oldName();
            List<RenameRecord> earlier = new ArrayList<>(renames.subList(0, at));
            Collections.reverse(earlier);
            for (RenameRecord before : earlier) {
                if (before.type() == rename.type() && before.newName().equals(name) && !before.happenedBy(version)) {
                    name = before.oldName();
                }
            }
        }
        return name;
    }


    /** {@code text} in the names {@code version} uses: renames after it are undone newest first, then the others done. */
    public String apply(String text, String version) {
        String result = text;
        for (int i = renames.size() - 1; i >= 0; i--) {
            RenameRecord rename = renames.get(i);
            if (!rename.happenedBy(version)) {
                for (RenameRecord.Replacement replacement : rename.replacements(nameIn(rename, version))) {
                    result = result.replaceAll(replacement.newPattern(), replacement.quotedName());
                }
            }
        }
        for (RenameRecord rename : renames) {
            if (rename.happenedBy(version)) {
                for (RenameRecord.Replacement replacement : rename.replacements(nameIn(rename, version))) {
                    result = result.replaceAll(replacement.oldPattern(), replacement.quotedName());
                }
            }
        }
        return result;
    }

    /** What each rename does on {@code version}, a line each, for task inputs. */
    public String signature(String version) {
        return renames.stream()
                .map(rename -> rename.type() + " " + (rename.happenedBy(version) ? rename.oldName() : rename.newName())
                        + " > " + nameIn(rename, version))
                .collect(Collectors.joining("\n"));
    }


    /** Minecraft's renames, as the plugin knows them: multiversion/minecraft-renames.json, at the jar's root. */
    public static RenamesList minecraft() {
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