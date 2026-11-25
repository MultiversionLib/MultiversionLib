package me.phoenixra.multiversion.gradle.common.framework;

import me.phoenixra.multiversion.gradle.common.framework.version.McVersionInfo;
import me.phoenixra.multiversion.gradle.common.framework.version.ModLoaderType;
import me.phoenixra.multiversion.gradle.common.framework.version.VersionRecord;
import org.gradle.api.GradleException;
import org.tomlj.Toml;
import org.tomlj.TomlArray;
import org.tomlj.TomlParseResult;
import org.tomlj.TomlTable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;


public final class PropertiesFile {
    public static final String NAME = "multiversion.properties.toml";
    private static final List<String> FACTS =
            List.of("java_version", "resource_pack_format", "data_pack_format", "obfuscated");

    private final Map<String, String> properties = new LinkedHashMap<>();
    private final Map<String, VersionRecord> records = new LinkedHashMap<>();


    private PropertiesFile(Map<String, Object> content) {
        content.forEach((name, value) -> {
            if (value instanceof TomlTable) {
                return;
            }
            if (isPluginKey(name)) {
                throw stop(name + " belongs in a version's record, " + header("<version>"));
            }
            properties.put(name, text(name, value));
        });
        content.forEach((version, value) -> {
            if (value instanceof TomlTable record) {
                records.put(version, readRecord(version, record.toMap()));
            }
        });
        if (records.isEmpty()) {
            throw stop("no version has a record, " + header("<version>"));
        }
    }

    public Map<String, String> properties() {
        return Collections.unmodifiableMap(properties);
    }

    public List<String> versions() {
        return List.copyOf(records.keySet());
    }

    public List<String> versionsFor(ModLoaderType loader) {
        return versions().stream().filter(version -> records.get(version).loaders().contains(loader)).toList();
    }

    public VersionRecord record(String version) {
        VersionRecord record = records.get(version);
        if (record == null) {
            throw stop("no record for Minecraft " + version + ", " + header(version) + ". It has "
                    + String.join(", ", records.keySet()));
        }
        return record;
    }



    private VersionRecord readRecord(String version, Map<String, Object> table) {
        List<ModLoaderType> loaders = loaders(version, table.get("loaders"));
        McVersionInfo info = facts(version, table);
        Map<String, String> all = new LinkedHashMap<>(properties);
        table.forEach((name, value) -> {
            if (!isPluginKey(name)) {
                all.put(name, text(header(version) + ": " + name, value));
            }
        });
        all.put("java_version", String.valueOf(info.javaVersion()));
        all.put("resource_pack_format", String.valueOf(info.resourcePackFormat()));
        all.put("data_pack_format", String.valueOf(info.dataPackFormat()));
        all.put("obfuscated", String.valueOf(info.obfuscated()));
        return new VersionRecord(info, loaders, Collections.unmodifiableMap(all));
    }

    private static McVersionInfo facts(String version, Map<String, Object> record) {
        McVersionInfo known = McVersionInfo.getOrNull(version);
        if (known == null) {
            List<String> missing = FACTS.stream().filter(fact -> !record.containsKey(fact)).toList();
            if (!missing.isEmpty()) {
                throw stop(header(version) + ": the plugin has no facts for Minecraft " + version
                        + " yet, so the record must give " + String.join(", ", missing));
            }
            known = new McVersionInfo(version, 0, 0, 0, false);
        }
        return new McVersionInfo(version,
                whole(version, record, "java_version", known.javaVersion()),
                whole(version, record, "resource_pack_format", known.resourcePackFormat()),
                whole(version, record, "data_pack_format", known.dataPackFormat()),
                flag(version, record, "obfuscated", known.obfuscated()));
    }

    private static int whole(String version, Map<String, Object> record, String fact, int builtIn) {
        if (record.getOrDefault(fact, (long) builtIn) instanceof Long number) {
            return Math.toIntExact(number);
        }
        throw stop(header(version) + ": " + fact + " must be a whole number");
    }

    private static boolean flag(String version, Map<String, Object> record, String fact, boolean builtIn) {
        if (record.getOrDefault(fact, builtIn) instanceof Boolean flag) {
            return flag;
        }
        throw stop(header(version) + ": " + fact + " must be true or false");
    }

    private static List<ModLoaderType> loaders(String version, Object value) {
        if (!(value instanceof TomlArray ids)) {
            throw stop(header(version) + " needs its loaders, such as loaders = [\"fabric\"]: every table is a"
                    + " Minecraft version's record");
        }
        List<ModLoaderType> loaders = new ArrayList<>();
        for (Object id : ids.toList()) {
            try {
                loaders.add(ModLoaderType.of(String.valueOf(id)));
            } catch (GradleException e) {
                throw stop(header(version) + ": " + e.getMessage());
            }
        }
        return List.copyOf(loaders);
    }

    private static String text(String name, Object value) {
        if (value instanceof String || value instanceof Long || value instanceof Double || value instanceof Boolean) {
            return value.toString();
        }
        throw stop(name + " must be a string, a number or true/false");
    }

    private static boolean isPluginKey(String name) {
        return name.equals("loaders") || FACTS.contains(name);
    }

    private static String header(String version) {
        return "[\"" + version + "\"]";
    }

    private static GradleException stop(String message) {
        return new GradleException(NAME + ": " + message);
    }



    public static PropertiesFile read(Path file) {
        try {
            return parse(Files.readString(file));
        } catch (IOException e) {
            throw new GradleException("Can't read " + file, e);
        }
    }

    public static PropertiesFile parse(String toml) {
        TomlParseResult result = Toml.parse(toml);
        if (result.hasErrors()) {
            throw stop(result.errors().get(0).toString());
        }
        return new PropertiesFile(result.toMap());
    }
}