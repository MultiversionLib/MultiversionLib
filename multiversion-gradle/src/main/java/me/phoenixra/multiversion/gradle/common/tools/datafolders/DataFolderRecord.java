package me.phoenixra.multiversion.gradle.common.tools.datafolders;

import me.phoenixra.multiversion.gradle.common.framework.version.McVersionInfo;
import org.gradle.api.GradleException;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

/**
 * A data folder Minecraft renamed in version {@code since}. Both paths start inside a namespace's folder:
 * {@code tags/item} stands for {@code data/<namespace>/tags/item}.
 */
public record DataFolderRecord(String since, String oldPath, String newPath) {

    public DataFolderRecord {
        String declared = declared(since, oldPath, newPath);
        try {
            McVersionInfo.numbers(since);
        } catch (GradleException noRelease) {
            throw new GradleException(declared + ": " + noRelease.getMessage());
        }
        if (!isFolder(oldPath) || !isFolder(newPath)) {
            throw new GradleException(declared + ": write a folder as its path inside data/<namespace>/, as in"
                    + " tags/item.");
        }
        if (oldPath.equals(newPath)) {
            throw new GradleException(declared + ": the old and the new folder are the same.");
        }
    }

    public boolean isValidFor(String version) {
        return McVersionInfo.compare(version, since) >= 0;
    }

    boolean holdsOld(String path) {
        return path.startsWith(oldPath + "/");
    }

    boolean holdsNew(String path) {
        return path.startsWith(newPath + "/");
    }

    /**
     * The path in the old folder, for a path in the new one
     */
    @Nullable String oldPathOf(String path) {
        return holdsNew(path) ? oldPath + path.substring(newPath.length()) : null;
    }

    @Override
    public String toString() {
        return declared(since, oldPath, newPath);
    }

    private static String declared(String since, String oldPath, String newPath) {
        return "folder(\"" + since + "\", \"" + oldPath + "\", \"" + newPath + "\")";
    }

    private static boolean isFolder(String path) {
        return Arrays.stream(path.split("/", -1))
                .noneMatch(part -> part.isEmpty() || part.equals(".") || part.equals("..") || part.contains("\\"));
    }
}
