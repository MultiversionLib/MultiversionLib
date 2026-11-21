package me.phoenixra.multiversion.gradle.stonecutter;
import me.phoenixra.multiversion.gradle.stonecutter.tools.RenamesTool;
import org.gradle.api.Action;
import org.gradle.api.Project;

import javax.inject.Inject;

/**
 * API for Stonecutter tools
 */
public class StonecutterTools {

    private final Project project;
    private RenamesTool renamesTool;

    @Inject
    public StonecutterTools(Project project) {
        this.project = project;
    }


    public void renames(Action<? super RenamesTool> action) {
        if (renamesTool == null) {
            RenamesTool renames = project.getObjects().newInstance(RenamesTool.class);
            StonecutterHandler.doRenames(project, renames::toList);
            this.renamesTool = renames;
        }
        action.execute(renamesTool);
    }
}
