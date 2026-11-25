package me.phoenixra.multiversion.gradle;

import me.phoenixra.multiversion.gradle.common.framework.PropertiesFile;
import org.gradle.api.GradleException;
import org.gradle.api.Project;
import org.gradle.api.provider.Provider;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

public class ProjectProperties {
    private final Project project;
    private final Provider<String> minecraftVersion;
    private final @Nullable PropertiesFile file;

    public ProjectProperties(Project project, Provider<String> minecraftVersion, @Nullable PropertiesFile file) {
        this.project = project;
        this.minecraftVersion = minecraftVersion;
        this.file = file;
    }

    public String get(String name) {
        String value = getOrNull(name);
        if (value == null) {
            String version = minecraftVersion.getOrNull();
            throw new GradleException(PropertiesFile.NAME + ": no " + name + (version == null
                    ? " at the top level, and " + project + " has no Minecraft version"
                    : " for Minecraft " + version));
        }
        return value;
    }

    public @Nullable String getOrNull(String name) {
        return values().get(name);
    }

    public void expose() {
        values().forEach(project.getExtensions().getExtraProperties()::set);
    }

    private Map<String, String> values() {
        if (file == null) {
            throw new GradleException("multiversion.properties needs " + PropertiesFile.NAME
                    + ": apply the plugin me.phoenixra.multiversion.settings in the settings script");
        }
        String version = minecraftVersion.getOrNull();
        return version == null ? file.properties() : file.record(version).properties();
    }
}