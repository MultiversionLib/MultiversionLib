package me.phoenixra.multiversion.gradle.common.tools;

import me.phoenixra.multiversion.gradle.common.framework.ResourcesTool;
import me.phoenixra.multiversion.gradle.common.tools.recipeforms.RecipeForms;
import me.phoenixra.multiversion.gradle.common.tools.recipeforms.RecipeFormsFilter;
import org.gradle.api.Project;
import org.gradle.api.provider.Provider;
import org.gradle.api.tasks.AbstractCopyTask;

import javax.inject.Inject;
import java.util.Map;


public abstract class RecipeFormsTool extends ResourcesTool {

    @Inject
    public RecipeFormsTool(Project project) {
        super(project);
    }

    @Override
    protected void configureCopy(AbstractCopyTask copy, Provider<String> minecraftVersion) {
        copy.getInputs().property("multiversion.recipeForms", minecraftVersion.map(RecipeForms::signature));
        copy.filesMatching("data/*/**", file -> {
            String path = file.getRelativeSourcePath().getPathString();
            if (RecipeForms.kindOf(path) != null) {
                file.filter(Map.of("path", path, "version", minecraftVersion.get()), RecipeFormsFilter.class);
            }
        });
    }
}
