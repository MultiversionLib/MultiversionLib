package me.phoenixra.multiversion.gradle.stonecutter;

import dev.kikugie.stonecutter.StonecutterPlugin;
import dev.kikugie.stonecutter.controller.StonecutterControllerExtension;
import me.phoenixra.multiversion.gradle.stonecutter.tools.renames.RenameRecord;
import me.phoenixra.multiversion.gradle.stonecutter.tools.renames.RenamesList;
import org.gradle.api.GradleException;
import org.gradle.api.Project;

import java.util.function.Supplier;

/**
 * Implementation for Stonecutter tools
 */
final class StonecutterHandler {
    private StonecutterHandler() {
    }


    static void doRenames(Project controller, Supplier<RenamesList> renames) {
        StonecutterControllerExtension stonecutter = controllerOf(controller);
        boolean regexValues = readsValuesAsRegex();
        controller.afterEvaluate(evaluated -> {
            RenamesList list = renames.get();
            stonecutter.parameters(node -> {
                String version = node.getCurrent().getVersion();
                for (RenameRecord rename : list) {
                    for (RenameRecord.Replacement replacement : rename.replacements(list.nameIn(rename, version))) {
                        String name = regexValues ? replacement.quotedName() : replacement.name();
                        node.getReplacements().regex(rename.happenedBy(version),
                                regex -> regex.replace(replacement.oldPattern(), name, replacement.newPattern(), name));
                    }
                }
            });
        });
    }

    private static StonecutterControllerExtension controllerOf(Project project) {
        if (project.getExtensions().findByName("stonecutter") instanceof StonecutterControllerExtension controller) {
            return controller;
        }
        throw new GradleException("renames { } goes in stonecutter.gradle, the project of Stonecutter's controller, not in "
                + project);
    }

    /** Whether Stonecutter reads a value as a Java regex replacement, where $ is special: 0.10 does, 0.9 writes it as is. */
    private static boolean readsValuesAsRegex() {
        return !stonecutterVersion().startsWith("0.9.");
    }

    // read at run time: javac would copy in the version this plugin compiles against
    private static String stonecutterVersion() {
        try {
            return (String) StonecutterPlugin.class.getField("VERSION").get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Stonecutter doesn't tell its version", e);
        }
    }
}
