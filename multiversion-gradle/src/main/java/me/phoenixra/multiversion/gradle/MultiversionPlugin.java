package me.phoenixra.multiversion.gradle;

import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.jetbrains.annotations.NotNull;


public class MultiversionPlugin implements Plugin<@NotNull Project> {
    @Override
    public void apply(Project project) {
        project.getExtensions().create("multiversion",
                MultiversionExtension.class,
                project
        );
    }

}
