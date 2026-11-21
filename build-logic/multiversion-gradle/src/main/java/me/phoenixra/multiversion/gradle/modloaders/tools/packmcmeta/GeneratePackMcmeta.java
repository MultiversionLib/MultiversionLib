package me.phoenixra.multiversion.gradle.modloaders.tools.packmcmeta;

import me.phoenixra.multiversion.gradle.McVersionInfo;
import org.gradle.api.DefaultTask;
import org.gradle.api.file.ProjectLayout;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;
import org.jetbrains.annotations.NotNull;

import javax.inject.Inject;
import java.io.IOException;
import java.nio.file.Files;

/**
 * Writes a mod's pack.mcmeta for a Minecraft version
 */
@DisableCachingByDefault(because = "Writes one small file")
public abstract class GeneratePackMcmeta extends DefaultTask {

    private static final int LAST_FORMAT_WITHOUT_MINOR = 64;

    @Input
    public abstract Property<@NotNull String> getMinecraftVersion();

    @Input
    public abstract Property<@NotNull String> getPackDescription();

    @OutputFile
    public abstract RegularFileProperty getOutputFile();

    @Inject
    public GeneratePackMcmeta(ProjectLayout layout) {
        getOutputFile().convention(layout.getBuildDirectory().file("generated/multiversion/" + getName() + "/pack.mcmeta"));
    }

    @TaskAction
    public void generate() throws IOException {
        McVersionInfo minecraft = McVersionInfo.of(getMinecraftVersion().get());
        Files.writeString(getOutputFile().get().getAsFile().toPath(), buildJson(minecraft, getPackDescription().get()));
    }



    // Weird thing: pack.mcmeta here is for both resource and data pack,
    // although they have different versioning, but in pack.mcmeta no separation for that...
    // Package-private: For JUnit tests
    static String buildJson(McVersionInfo minecraft, String description) {
        StringBuilder json = new StringBuilder()
                .append("{\n")
                .append("  \"pack\": {\n")
                .append("    \"description\": ").append(quote(description)).append(",\n")
                .append("    \"pack_format\": ").append(minecraft.resourcePackFormat());
        if (minecraft.resourcePackFormat() > LAST_FORMAT_WITHOUT_MINOR) {
            int newest = Math.max(minecraft.resourcePackFormat(), minecraft.dataPackFormat());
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
