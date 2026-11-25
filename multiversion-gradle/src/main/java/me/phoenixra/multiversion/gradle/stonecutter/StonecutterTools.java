package me.phoenixra.multiversion.gradle.stonecutter;
import me.phoenixra.multiversion.gradle.stonecutter.tools.BuildTasksTool;
import me.phoenixra.multiversion.gradle.stonecutter.tools.RenamesTool;
import org.gradle.api.Action;
import org.gradle.api.Project;

import javax.inject.Inject;

/**
 * API for Stonecutter tools (Intended for usage in stoncutter.build)
 */
public class StonecutterTools {

    private final Project project;

    private BuildTasksTool buildTasksTool;
    private RenamesTool renamesTool;

    @Inject
    public StonecutterTools(Project project) {
        this.project = project;
    }


    /**
     * multiversion-build gradle tasks group
     */
    public void buildTasks(Action<? super BuildTasksTool> action) {
        if (buildTasksTool == null) {
            BuildTasksTool buildTasks = project.getObjects().newInstance(BuildTasksTool.class);
            buildTasks.registerTasks(project.getTasks(), StonecutterHandler.nodes(project));
            this.buildTasksTool = buildTasks;
        }
        action.execute(buildTasksTool);
    }

    /**
     * Renames for imports, classes and texts
     */
    public void renames(Action<? super RenamesTool> action) {
        if (renamesTool == null) {
            RenamesTool renames = project.getObjects().newInstance(RenamesTool.class);
            StonecutterHandler.doRenames(project, renames::toList);
            this.renamesTool = renames;
        }
        action.execute(renamesTool);
    }

}
