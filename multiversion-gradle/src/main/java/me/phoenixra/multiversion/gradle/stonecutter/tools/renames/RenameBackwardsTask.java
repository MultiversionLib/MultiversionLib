package me.phoenixra.multiversion.gradle.stonecutter.tools.renames;

import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * For version switch to older version.
 */
@DisableCachingByDefault(because = "Only reads the sources")
public abstract class RenameBackwardsTask extends DefaultTask {
    private static final int FILES = 10;
    private static final int LINES = 3;

    @Internal
    public abstract ConfigurableFileCollection getSources();

    @Internal
    public abstract Property<@NotNull RenamesList> getRenames();

    @Internal
    public abstract Property<@NotNull String> getMinecraftVersion();

    @Internal
    public abstract Property<@NotNull String> getActiveVersion();

    @Internal
    public abstract ListProperty<@NotNull String> getVersions();

    @TaskAction
    public void check() {
        String version = getMinecraftVersion().get();
        String active = getActiveVersion().get();
        RenamesList renames = getRenames().get();
        List<String> changed = new ArrayList<>();
        for (File source : getSources()) {
            String text;
            try {
                text = Files.readString(source.toPath());
            } catch (IOException toldByTheGenerateTask) {
                continue;
            }
            CommentStyle comments = CommentStyle.of(source.getName());
            if (!renames.comesBack(text, version, getVersions().get(), comments)) {
                changed.add(describe(source, text, renames, version, active, comments));
            }
        }
        if (!changed.isEmpty()) {
            int more = changed.size() - FILES;
            throw new GradleException("Switch to Minecraft " + version + " stopped: these lines use names of another"
                    + " Minecraft version.\n"
                    + String.join("\n", changed.subList(0, Math.min(FILES, changed.size())))
                    + (more > 0 ? "\n... and " + more + " more" : "")
                    + "\nUse the names of one version in the code of each file. Nothing was switched.");
        }
    }

    private static String describe(File source, String text, RenamesList renames, String version, String active,
                                   CommentStyle comments) {
        StringBuilder lines = new StringBuilder(source.toString());
        String back;
        try {
            back = renames.thereAndBack(text, version, active, comments);
        } catch (IllegalStateException toldByTheGenerateTask) {
            return lines.toString();
        }
        String[] was = text.split("\n");
        String[] now = back.split("\n");
        int shown = 0;
        for (int i = 0; i < Math.min(was.length, now.length) && shown < LINES; i++) {
            if (!was[i].equals(now[i])) {
                lines.append("\n  line ").append(i + 1).append(": ").append(was[i].strip())
                        .append("\n  would become: ").append(now[i].strip());
                shown++;
            }
        }
        return lines.toString();
    }
}
