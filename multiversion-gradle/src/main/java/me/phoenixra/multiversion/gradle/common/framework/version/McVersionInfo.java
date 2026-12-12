package me.phoenixra.multiversion.gradle.common.framework.version;

import org.gradle.api.GradleException;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * @param javaVersion The Java version Minecraft runs on
 * @param obfuscated Whether Minecraft sources are obfuscated and require remapping (before 26.1)
 */
public record McVersionInfo(String version, int javaVersion, int resourcePackFormat, int dataPackFormat,
                            boolean obfuscated) {
    private static final Map<String, McVersionInfo> KNOWN = new LinkedHashMap<>();

    static {
        add("1.20.1", 17, 15, 15, true);
        add("1.20.2", 17, 18, 18, true);
        add("1.20.4", 17, 22, 26, true);
        add("1.20.6", 21, 32, 41, true);
        add("1.21.1", 21, 34, 48, true);
        add("1.21.3", 21, 42, 57, true);
        add("1.21.4", 21, 46, 61, true);
        add("1.21.5", 21, 55, 71, true);
        add("1.21.8", 21, 64, 81, true);
        add("1.21.10", 21, 69, 88, true);
        add("1.21.11", 21, 75, 94, true);
        add("26.1.2", 25, 84, 101, false);
        add("26.2", 25, 88, 107, false);
        add("26.3", 25, 97, 121, false);
        add("26.4", 25, 104, 129, false);
    }

    private static void add(String version, int javaVersion, int resourcePackFormat, int dataPackFormat,
                            boolean obfuscated) {
        KNOWN.put(version, new McVersionInfo(version, javaVersion, resourcePackFormat, dataPackFormat, obfuscated));
    }


    public static McVersionInfo getOrThrow(String version) {
        McVersionInfo known = KNOWN.get(version);
        if (known == null) {
            throw new GradleException("The multiversion plugin doesn't know Minecraft " + version + " yet. It knows "
                    + String.join(", ", KNOWN.keySet()) + ".");
        }
        return known;
    }
    public static @Nullable McVersionInfo getOrNull(String version) {
        return KNOWN.get(version);
    }


    public static Collection<McVersionInfo> known() {
        return Collections.unmodifiableCollection(KNOWN.values());
    }


    public static int compare(String a, String b) {
        int[] x = numbers(a), y = numbers(b);
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int d = Integer.compare(i < x.length ? x[i] : 0, i < y.length ? y[i] : 0);
            if (d != 0) {
                return d;
            }
        }
        return 0;
    }

    public static int[] numbers(String version) {
        String[] parts = version.split("\\.");
        int[] numbers = new int[parts.length];
        try {
            for (int i = 0; i < parts.length; i++) {
                numbers[i] = Integer.parseInt(parts[i]);
            }
        } catch (NumberFormatException e) {
            throw new GradleException("\"" + version + "\" is not a release version of Minecraft. The multiversion plugin"
                    + " does not support non-release versions yet");
        }
        return numbers;
    }

    @Override
    public String toString() {
        return "Minecraft " + version;
    }
}
