package me.phoenixra.multiversion.gradle.common.framework;

import dev.kikugie.stonecutter.StonecutterPlugin;
import dev.kikugie.stonecutter.build.StonecutterBuildExtension;
import org.gradle.api.GradleException;
import org.gradle.api.Project;
import org.jetbrains.annotations.Nullable;

import java.io.File;


public final class StonecutterInfo {
    private StonecutterInfo() {
    }


    public static @Nullable File branchDirectory(Project project) {
        if (project.getExtensions().findByName("stonecutter") instanceof StonecutterBuildExtension node) {
            return node.getBranch().getLocation().toFile();
        }
        return null;
    }

    public static boolean isActiveVersion(Project project) {
        if (project.getExtensions().findByName("stonecutter") instanceof StonecutterBuildExtension node) {
            return node.getCurrent().isActive();
        }
        return true;
    }


    public static File process(Project project, File source, String destination) {
        if (project.getExtensions().findByName("stonecutter") instanceof StonecutterBuildExtension node) {
            return node.process(source, destination);
        }
        throw new GradleException("processFile is for a project of a Stonecutter version, and " + project
                + " is none.");
    }

    public static boolean seesFilesChangeSourceDirectory() {
        return !isBefore010();
    }

    public static boolean isBefore010() {
        return stonecutterVersion().startsWith("0.9.");
    }


    public static String stonecutterVersion() {
        try {
            return (String) StonecutterPlugin.class.getField("VERSION").get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Stonecutter doesn't tell its version", e);
        }
    }
}
