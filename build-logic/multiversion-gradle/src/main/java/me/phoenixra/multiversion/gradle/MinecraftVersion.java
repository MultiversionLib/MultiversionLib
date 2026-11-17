package me.phoenixra.multiversion.gradle;

import org.gradle.api.GradleException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * @param obfuscated Whether Minecraft sources are obfuscated and require remapping (before 26.1)
 */
public record MinecraftVersion(String version, int resourcePackFormat, int dataPackFormat, boolean obfuscated) {
    private static final Map<String, MinecraftVersion> KNOWN = new LinkedHashMap<>();

    static {
        add("1.20.1", 15, 15, true);
        add("1.20.2", 18, 18, true);
        add("1.20.4", 22, 26, true);
        add("1.20.6", 32, 41, true);
        add("1.21.1", 34, 48, true);
        add("1.21.3", 42, 57, true);
        add("1.21.4", 46, 61, true);
        add("1.21.5", 55, 71, true);
        add("1.21.8", 64, 81, true);
        add("1.21.10", 69, 88, true);
        add("1.21.11", 75, 94, true);
        add("26.1.2", 84, 101, false);
        add("26.2", 88, 107, false);
        add("26.3", 97, 121, false);
    }

    private static void add(String version, int resourcePackFormat, int dataPackFormat, boolean obfuscated) {
        KNOWN.put(version, new MinecraftVersion(version, resourcePackFormat, dataPackFormat, obfuscated));
    }


    public static MinecraftVersion of(String version) {
        MinecraftVersion known = KNOWN.get(version);
        if (known == null) {
            throw new GradleException("The multiversion plugin doesn't know Minecraft " + version + " yet. It knows "
                    + String.join(", ", KNOWN.keySet()) + ".");
        }
        return known;
    }

    @Override
    public String toString() {
        return "Minecraft " + version;
    }
}
