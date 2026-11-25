package me.phoenixra.multiversion.gradle.common;

import me.phoenixra.multiversion.gradle.common.framework.ResourcesTool;
import me.phoenixra.multiversion.gradle.common.tools.DataFoldersTool;
import me.phoenixra.multiversion.gradle.common.tools.RangeFilesTool;
import org.gradle.api.Action;
import org.gradle.api.Project;

import javax.inject.Inject;

/**
 * API for Common tools (Intended for usage anywhere)
 */
public class CommonTools {
    private final Project project;
    private DataFoldersTool dataFolders;
    private RangeFilesTool rangeFiles;

    @Inject
    public CommonTools(Project project) {
        this.project = project;
    }

    /**
     * Gives the versions before 1.21 the old names of the data folders that were renamed in 1.21
     */
    public void dataFolders(Action<? super DataFoldersTool> action) {
        if (dataFolders == null) {
            dataFolders = ResourcesTool.create(project, DataFoldersTool.class);
        }
        action.execute(dataFolders);
    }

    public void rangeFiles(Action<? super RangeFilesTool> action) {
        if (rangeFiles == null) {
            rangeFiles = project.getObjects().newInstance(RangeFilesTool.class);
            rangeFiles.apply();
        }
        action.execute(rangeFiles);
    }
}
