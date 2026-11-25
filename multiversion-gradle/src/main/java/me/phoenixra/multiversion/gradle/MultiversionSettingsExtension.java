package me.phoenixra.multiversion.gradle;

import me.phoenixra.multiversion.gradle.common.framework.version.ModLoaderType;
import me.phoenixra.multiversion.gradle.common.framework.PropertiesFile;

import javax.inject.Inject;
import java.util.LinkedHashSet;
import java.util.Set;


public class MultiversionSettingsExtension {
    private final PropertiesFile file;

    @Inject
    public MultiversionSettingsExtension(PropertiesFile file) {
        this.file = file;
    }

    public Set<String> getVersions() {
        return new LinkedHashSet<>(file.versions());
    }

    public Set<String> versionsFor(ModLoaderType modLoader) {
        return new LinkedHashSet<>(file.versionsFor(modLoader));
    }
}