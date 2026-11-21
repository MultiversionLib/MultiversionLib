package me.phoenixra.multiversion.gradle.modloaders.tools.packmcmeta;

import org.gradle.api.provider.Property;
import org.jetbrains.annotations.NotNull;

/**
 * The mod's pack.mcmeta.
 */
public interface PackMcmetaInfo {
    Property<@NotNull String> getDescription();
}
