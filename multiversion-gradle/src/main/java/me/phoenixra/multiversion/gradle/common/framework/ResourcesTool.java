package me.phoenixra.multiversion.gradle.common.framework;

import me.phoenixra.multiversion.gradle.MultiversionExtension;
import org.gradle.api.Project;
import org.gradle.api.provider.Provider;
import org.gradle.api.tasks.AbstractCopyTask;
import org.gradle.api.tasks.TaskProvider;
import org.gradle.language.jvm.tasks.ProcessResources;

import java.util.HashSet;
import java.util.Set;



public abstract class ResourcesTool {
    private final Provider<String> minecraftVersion;
    private final Set<String> tasks = new HashSet<>();

    protected ResourcesTool(Project project) {
        minecraftVersion = project.getExtensions().getByType(MultiversionExtension.class).getMinecraftVersion();
    }

    public static <T extends ResourcesTool> T create(Project project, Class<T> type) {
        T tool = project.getObjects().newInstance(type);
        project.getPluginManager().withPlugin("java",
                java -> tool.applyTo(project.getTasks().named("processResources", ProcessResources.class)));
        return tool;
    }


    public void applyTo(TaskProvider<? extends AbstractCopyTask> task) {
        if (tasks.add(task.getName())) {
            task.configure(copy -> configureCopy(copy, minecraftVersion));
        }
    }

    protected abstract void configureCopy(AbstractCopyTask copy, Provider<String> minecraftVersion);
}