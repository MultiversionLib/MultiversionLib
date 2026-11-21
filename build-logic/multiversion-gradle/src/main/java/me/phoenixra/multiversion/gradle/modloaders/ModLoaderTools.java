package me.phoenixra.multiversion.gradle.modloaders;

import me.phoenixra.multiversion.gradle.modloaders.tools.packmcmeta.GeneratePackMcmeta;
import me.phoenixra.multiversion.gradle.modloaders.tools.packmcmeta.PackMcmetaInfo;
import org.gradle.api.Action;
import org.gradle.api.Project;
import org.gradle.language.jvm.tasks.ProcessResources;

import javax.inject.Inject;

public class ModLoaderTools {
    private final Project project;
    private PackMcmetaInfo mcPackTaskInfo;

    @Inject
    public ModLoaderTools(Project project) {
        this.project = project;
    }

    /**
     * Writes the mod's pack.mcmeta into processResources.
     */
    public void packMcmeta(Action<? super PackMcmetaInfo> action) {
        if (mcPackTaskInfo == null) {
            PackMcmetaInfo mcPackInfo = project.getObjects().newInstance(PackMcmetaInfo.class);

            var task = project.getTasks().register("generatePackMcmeta", GeneratePackMcmeta.class,
                    generate -> generate.getPackDescription().set(mcPackInfo.getDescription()));
            project.getPluginManager().withPlugin("java", java -> project.getTasks()
                    .named("processResources", ProcessResources.class, resources -> resources.from(task)));

            mcPackTaskInfo = mcPackInfo;
        }
        action.execute(mcPackTaskInfo);
    }
}
