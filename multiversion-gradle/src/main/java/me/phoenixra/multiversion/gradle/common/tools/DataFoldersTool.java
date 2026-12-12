package me.phoenixra.multiversion.gradle.common.tools;

import me.phoenixra.multiversion.gradle.common.framework.ResourcesTool;
import me.phoenixra.multiversion.gradle.common.tools.datafolders.DataFoldersList;
import org.gradle.api.Project;
import org.gradle.api.provider.Property;
import org.gradle.api.provider.Provider;
import org.gradle.api.tasks.AbstractCopyTask;
import org.jetbrains.annotations.NotNull;

import javax.inject.Inject;

/**
 * The data folders each version reads. The sources use the newest names, and older versions get their own:
 * Minecraft's renames from multiversion/minecraft-data-folders.json, and the build's own from folder(...)
 */
public abstract class DataFoldersTool extends ResourcesTool {
    private final DataFoldersList own = new DataFoldersList();
    private final Provider<DataFoldersList> folders;

    @Inject
    public DataFoldersTool(Project project) {
        super(project);
        getIncludeBuiltIn().convention(true);
        Property<DataFoldersList> folders = project.getObjects().property(DataFoldersList.class);
        folders.set(project.provider(this::toList));
        // made once, when a copy task first reads it: the scripts have declared every folder by then
        folders.finalizeValueOnRead();
        this.folders = folders;
    }

    public abstract Property<@NotNull Boolean> getIncludeBuiltIn();

    /**
     * A folder Minecraft renamed in version since, as its path inside {@code data/<namespace>/}, such as tags/item
     */
    public void folder(String since, String oldPath, String newPath) {
        own.folder(since, oldPath, newPath);
    }

    public DataFoldersList toList() {
        DataFoldersList list = getIncludeBuiltIn().get() ? DataFoldersList.builtInList() : new DataFoldersList();
        list.addAll(own);
        return list;
    }

    @Override
    protected void configureCopy(AbstractCopyTask copy, Provider<String> minecraftVersion) {
        Provider<DataFoldersList> folders = this.folders;
        copy.getInputs().property("multiversion.dataFolders",
                minecraftVersion.zip(folders, (version, list) -> list.signature(version)));
        copy.filesMatching("data/*/**",
                file -> file.setPath(folders.get().pathIn(file.getPath(), minecraftVersion.get())));
    }
}