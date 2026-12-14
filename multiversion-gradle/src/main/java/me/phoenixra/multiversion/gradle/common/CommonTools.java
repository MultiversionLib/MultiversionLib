package me.phoenixra.multiversion.gradle.common;

import me.phoenixra.multiversion.gradle.common.framework.ResourcesTool;
import me.phoenixra.multiversion.gradle.common.framework.StonecutterInfo;
import me.phoenixra.multiversion.gradle.common.framework.VersionRenames;
import me.phoenixra.multiversion.gradle.common.tools.DataFoldersTool;
import me.phoenixra.multiversion.gradle.common.tools.RangeFilesTool;
import me.phoenixra.multiversion.gradle.common.tools.RecipeFormsTool;
import org.gradle.api.Action;
import org.gradle.api.GradleException;
import org.gradle.api.Project;

import javax.inject.Inject;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;

/**
 * API for Common tools (Intended for usage anywhere)
 */
public class CommonTools {
    private final Project project;
    private DataFoldersTool dataFolders;
    private RangeFilesTool rangeFiles;
    private RecipeFormsTool recipeForms;

    @Inject
    public CommonTools(Project project) {
        this.project = project;
    }

    /**
     * Gives each version the names of the data folders it reads: the sources use the newest names
     */
    public void dataFolders(Action<? super DataFoldersTool> action) {
        if (dataFolders == null) {
            dataFolders = ResourcesTool.create(project, DataFoldersTool.class);
        }
        action.execute(dataFolders);
    }

    /**
     * Gives each version the forms of its crafting recipes and their unlocks: the sources use the newest forms
     */
    public void recipeForms(Action<? super RecipeFormsTool> action) {
        if (recipeForms == null) {
            recipeForms = ResourcesTool.create(project, RecipeFormsTool.class);
        }
        action.execute(recipeForms);
    }

    public void rangeFiles(Action<? super RangeFilesTool> action) {
        if (rangeFiles == null) {
            rangeFiles = project.getObjects().newInstance(RangeFilesTool.class);
            rangeFiles.apply();
        }
        action.execute(rangeFiles);
    }


    public File processFile(File source, String destination) {
        File processed = StonecutterInfo.process(project, source, destination);
        VersionRenames renames = project.getExtensions().findByType(VersionRenames.class);
        if (renames == null) {
            return processed;
        }
        try {
            String text = Files.readString(processed.toPath());
            String renamed = renames.apply(source.getName(), text);
            if (!renamed.equals(text)) {
                Files.writeString(processed.toPath(), renamed);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (IllegalStateException clash) {
            throw new GradleException(source + ": " + clash.getMessage());
        }
        return processed;
    }
}
