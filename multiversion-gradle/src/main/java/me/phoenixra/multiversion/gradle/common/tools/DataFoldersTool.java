package me.phoenixra.multiversion.gradle.common.tools;

import me.phoenixra.multiversion.gradle.common.framework.version.McVersionInfo;
import me.phoenixra.multiversion.gradle.common.framework.ResourcesTool;
import org.gradle.api.GradleException;
import org.gradle.api.Project;
import org.gradle.api.provider.Provider;
import org.gradle.api.tasks.AbstractCopyTask;

import javax.inject.Inject;
import java.util.List;

/**
 * The data folders renames
 */
public abstract class DataFoldersTool extends ResourcesTool {
    public static final String SINCE = "1.21";

    public static final List<String> RENAMED = List.of("advancement", "function", "item_modifier", "loot_table",
            "predicate", "recipe", "structure", "tags/block", "tags/entity_type", "tags/fluid", "tags/function",
            "tags/game_event", "tags/item");

    @Inject
    public DataFoldersTool(Project project) {
        super(project);
    }

    @Override
    protected void configureCopy(AbstractCopyTask copy, Provider<String> minecraftVersion) {
        copy.getInputs().property("multiversion.dataFolders", minecraftVersion.map(DataFoldersTool::signature));
        copy.filesMatching("data/*/**", file -> file.setPath(pathIn(file.getPath(), minecraftVersion.get())));
    }

    public static String pathIn(String path, String version) {
        String[] parts = path.split("/", 3);
        if (parts.length < 3) {
            return path;
        }
        for (String folder : RENAMED) {
            if (parts[2].startsWith(folder + "s/")) {
                throw new GradleException(path + ": name the folder " + folder + ", as Minecraft " + SINCE
                        + " does. The plugin renames it for older versions.");
            }
        }
        if (McVersionInfo.compare(version, SINCE) >= 0) {
            return path;
        }
        for (String folder : RENAMED) {
            if (parts[2].startsWith(folder + "/")) {
                return parts[0] + "/" + parts[1] + "/" + folder + "s" + parts[2].substring(folder.length());
            }
        }
        return path;
    }

    private static String signature(String version) {
        return McVersionInfo.compare(version, SINCE) < 0 ? "with an s: " + String.join(", ", RENAMED) : "as written";
    }
}