package me.phoenixra.multiversion.gradle;

import me.phoenixra.multiversion.gradle.modloaders.tools.packmcmeta.GeneratePackMcmeta;
import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.jetbrains.annotations.NotNull;


public class MultiversionPlugin implements Plugin<@NotNull Project> {
    @Override
    public void apply(Project project) {
        var multiversion = project.getExtensions().create("multiversion",
                MultiversionExtension.class,
                project
        );
        project.getTasks().withType(GeneratePackMcmeta.class)
                .configureEach(
                        task -> task.getMinecraftVersion()
                                .convention(multiversion.getMinecraftVersion())
                );
    }

}
