package me.phoenixra.multiversion.gradle.common.framework;

import groovy.json.JsonSlurper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;

/**
 * The lists the plugin carries in its jar, in multiversion/: what Minecraft renamed, version by version.
 */
public final class BuiltInLists {
    private BuiltInLists() {
    }

    /**
     * The entries of a list, each with its keys and their texts
     */
    @SuppressWarnings("unchecked")
    public static List<Map<String, String>> read(String fileName) {
        try (InputStream json = BuiltInLists.class.getResourceAsStream("/multiversion/" + fileName)) {
            if (json == null) {
                throw new IllegalStateException("The plugin's jar has no multiversion/" + fileName);
            }
            return (List<Map<String, String>>) new JsonSlurper().parse(json, "UTF-8");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
