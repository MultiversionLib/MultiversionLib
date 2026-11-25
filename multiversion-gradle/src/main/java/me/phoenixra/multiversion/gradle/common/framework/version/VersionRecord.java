package me.phoenixra.multiversion.gradle.common.framework.version;

import java.util.List;
import java.util.Map;

/**
 * A Minecraft version's record in multiversion.properties.toml.
 *
 * @param info       The version's facts
 * @param loaders    The loaders supported
 * @param properties The properties for this version
 */
public record VersionRecord(McVersionInfo info, List<ModLoaderType> loaders, Map<String, String> properties) {
}