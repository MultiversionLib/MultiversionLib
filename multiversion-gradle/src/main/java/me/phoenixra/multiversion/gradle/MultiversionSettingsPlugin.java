package me.phoenixra.multiversion.gradle;

import me.phoenixra.multiversion.gradle.common.framework.PropertiesFile;
import org.gradle.api.Plugin;
import org.gradle.api.initialization.Settings;
import org.gradle.api.invocation.Gradle;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;


public class MultiversionSettingsPlugin implements Plugin<@NotNull Settings> {
    @Override
    public void apply(Settings settings) {
        PropertiesFile file = PropertiesFile.read(settings.getRootDir().toPath().resolve(PropertiesFile.NAME));
        settings.getGradle().getExtensions().add(PropertiesFile.class, "multiversionProperties", file);
        settings.getExtensions().create("multiversion", MultiversionSettingsExtension.class, file);
    }

    public static @Nullable PropertiesFile propertiesOf(Gradle gradle) {
        return gradle.getExtensions().findByType(PropertiesFile.class);
    }
}