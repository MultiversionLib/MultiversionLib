package me.phoenixra.multiversion.gradle;

import org.gradle.api.DefaultTask;
import org.gradle.api.file.ProjectLayout;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

import javax.inject.Inject;
import java.io.IOException;
import java.nio.file.Files;

/**
 * Writes a mod's pack.mcmeta for a Minecraft version
 */
@DisableCachingByDefault(because = "Writes one small file")
public abstract class GeneratePackMcmeta extends DefaultTask {
    @Input
    public abstract Property<String> getMinecraftVersion();

    @Input
    public abstract Property<String> getPackDescription();

    @OutputFile
    public abstract RegularFileProperty getOutputFile();

    @Inject
    public GeneratePackMcmeta(ProjectLayout layout) {
        getOutputFile().convention(layout.getBuildDirectory().file("generated/multiversion/" + getName() + "/pack.mcmeta"));
    }

    @TaskAction
    public void generate() throws IOException {
        MinecraftVersion minecraft = MinecraftVersion.of(getMinecraftVersion().get());
        Files.writeString(getOutputFile().get().getAsFile().toPath(), PackMcmeta.json(minecraft, getPackDescription().get()));
    }
}
