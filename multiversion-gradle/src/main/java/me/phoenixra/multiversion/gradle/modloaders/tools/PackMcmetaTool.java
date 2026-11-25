package me.phoenixra.multiversion.gradle.modloaders.tools;

import me.phoenixra.multiversion.gradle.common.framework.version.McVersionInfo;
import me.phoenixra.multiversion.gradle.MultiversionExtension;
import me.phoenixra.multiversion.gradle.common.framework.ResourcesTool;
import org.gradle.api.DefaultTask;
import org.gradle.api.Project;
import org.gradle.api.file.ProjectLayout;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.provider.Provider;
import org.gradle.api.tasks.AbstractCopyTask;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.TaskProvider;
import org.gradle.work.DisableCachingByDefault;
import org.jetbrains.annotations.NotNull;
import java.util.function.Function;

import javax.inject.Inject;
import java.io.IOException;
import java.nio.file.Files;

/**
 * The mod's pack.mcmeta (forge, neoforge)
 */
public abstract class PackMcmetaTool extends ResourcesTool {
    private static final int LAST_FORMAT_WITHOUT_MINOR = 64;
    private final TaskProvider<Generate> generate;

    @Inject
    public PackMcmetaTool(Project project) {
        super(project);
        Property<String> description = getDescription();
        generate = project.getTasks().register("generatePackMcmeta", Generate.class,
                task -> task.getPackDescription().set(description));
    }

    public abstract Property<@NotNull String> getDescription();

    @Override
    protected void configureCopy(AbstractCopyTask copy, Provider<String> minecraftVersion) {
        copy.from(generate);
    }


    @DisableCachingByDefault(because = "Writes one small file")
    public abstract static class Generate extends DefaultTask {

        @Input
        public abstract Property<@NotNull String> getMinecraftVersion();
        @Input
        public abstract Property<@NotNull Integer> getResourcePackFormat();
        @Input
        public abstract Property<@NotNull Integer> getDataPackFormat();


        @Input
        public abstract Property<@NotNull String> getPackDescription();

        @OutputFile
        public abstract RegularFileProperty getOutputFile();

        @Inject
        public Generate(ProjectLayout layout) {
            getOutputFile().convention(layout.getBuildDirectory().file("generated/multiversion/" + getName() + "/pack.mcmeta"));
            MultiversionExtension multiversion = getProject().getExtensions().findByType(MultiversionExtension.class);
            if (multiversion != null) {
                getMinecraftVersion().convention(multiversion.getMinecraftVersion());
            }
            Function<String, McVersionInfo> facts =
                    multiversion == null ? McVersionInfo::getOrThrow : multiversion::getMinecraftInfoOf;
            getResourcePackFormat().convention(
                    getMinecraftVersion().map(version -> facts.apply(version).resourcePackFormat()));
            getDataPackFormat().convention(
                    getMinecraftVersion().map(version -> facts.apply(version).dataPackFormat()));
        }

        @TaskAction
        public void generate() throws IOException {
            Files.writeString(getOutputFile().get().getAsFile().toPath(),
                    buildJson(getResourcePackFormat().get(), getDataPackFormat().get(), getPackDescription().get()));
        }
    }

    // Weird thing: pack.mcmeta here is for both resource and data pack,
    // although they have different versioning, but in pack.mcmeta no separation for that...
    // Package-private: For JUnit tests
    static String buildJson(int resourcePackFormat, int dataPackFormat, String description)  {
        StringBuilder json = new StringBuilder()
                .append("{\n")
                .append("  \"pack\": {\n")
                .append("    \"description\": ").append(quote(description)).append(",\n")
                .append("    \"pack_format\": ").append(resourcePackFormat);
        if (resourcePackFormat > LAST_FORMAT_WITHOUT_MINOR) {
            int newest = Math.max(resourcePackFormat, dataPackFormat);
            json.append(",\n    \"supported_formats\": [").append(LAST_FORMAT_WITHOUT_MINOR).append(", ").append(newest)
                    .append("],\n    \"min_format\": ").append(LAST_FORMAT_WITHOUT_MINOR)
                    .append(",\n    \"max_format\": ").append(newest);
        }
        return json.append("\n  }\n}\n").toString();
    }

    private static String quote(String text) {
        StringBuilder quoted = new StringBuilder("\"");
        for (char c : text.toCharArray()) {
            switch (c) {
                case '"' -> quoted.append("\\\"");
                case '\\' -> quoted.append("\\\\");
                case '\n' -> quoted.append("\\n");
                case '\r' -> quoted.append("\\r");
                case '\t' -> quoted.append("\\t");
                default -> {
                    if (c < 0x20) {
                        quoted.append(String.format("\\u%04x", (int) c));
                    } else {
                        quoted.append(c);
                    }
                }
            }
        }
        return quoted.append('"').toString();
    }
}