package me.phoenixra.multiversion.gradle.common.framework;

import me.phoenixra.multiversion.gradle.common.framework.version.McVersionInfo;
import me.phoenixra.multiversion.gradle.common.framework.version.ModLoaderType;
import me.phoenixra.multiversion.gradle.common.framework.version.VersionRecord;
import org.gradle.api.GradleException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PropertiesFileTest {
    private static final String FILE = "multiversion.properties.toml: ";
    private static final String NEEDS_LOADERS = " needs its loaders, such as loaders = [\"fabric\"]: every table is "
            + "a Minecraft version's record";

    @Test
    void aKnownVersionGetsThePluginsFacts() {
        VersionRecord record = PropertiesFile.parse("""
                ["1.21.1"]
                loaders = ["fabric", "forge"]
                """).record("1.21.1");
        assertEquals(McVersionInfo.getOrThrow("1.21.1"), record.info());
        assertEquals(List.of(ModLoaderType.FABRIC, ModLoaderType.FORGE), record.loaders());
        assertEquals(Map.of("java_version", "21", "resource_pack_format", "34", "data_pack_format", "48",
                "obfuscated", "true"), record.properties());
    }

    @Test
    void aRecordChangesAFact() {
        VersionRecord record = PropertiesFile.parse("""
                ["1.21.1"]
                loaders = ["fabric"]
                java_version = 25
                obfuscated = false
                """).record("1.21.1");
        assertEquals(new McVersionInfo("1.21.1", 25, 34, 48, false), record.info());
        assertEquals("25", record.properties().get("java_version"));
        assertEquals("34", record.properties().get("resource_pack_format"));
        assertEquals("false", record.properties().get("obfuscated"));
    }

    @Test
    void aVersionThePluginDoesNotKnowStatesItsFacts() {
        VersionRecord record = PropertiesFile.parse("""
                ["27.1"]
                loaders = ["fabric"]
                java_version = 25
                resource_pack_format = 101
                data_pack_format = 125
                obfuscated = false
                """).record("27.1");
        assertEquals(new McVersionInfo("27.1", 25, 101, 125, false), record.info());
        assertEquals(FILE + "[\"27.1\"]: the plugin has no facts for Minecraft 27.1 yet, so the record must give "
                + "resource_pack_format, data_pack_format", stops("""
                ["27.1"]
                loaders = ["fabric"]
                java_version = 25
                obfuscated = false
                """));
    }

    @Test
    void aRecordsPropertyWinsOverTheModWideOne() {
        PropertiesFile file = PropertiesFile.parse("""
                mod_id = "example"
                fabric_loader_version = "0.16.14"

                ["1.21.1"]
                loaders = ["fabric"]
                forge_version = "52.1.16"

                ["1.21.10"]
                loaders = ["fabric"]
                fabric_loader_version = "0.17.3"
                """);
        assertEquals(Map.of("mod_id", "example", "fabric_loader_version", "0.16.14"), file.properties());
        Map<String, String> older = file.record("1.21.1").properties();
        assertEquals("example", older.get("mod_id"));
        assertEquals("0.16.14", older.get("fabric_loader_version"));
        assertEquals("52.1.16", older.get("forge_version"));
        Map<String, String> newer = file.record("1.21.10").properties();
        assertEquals("0.17.3", newer.get("fabric_loader_version"));
        assertNull(newer.get("forge_version"));
    }

    @Test
    void aValueReadsAsText() {
        PropertiesFile file = PropertiesFile.parse("""
                level = 17
                ratio = 1.5
                flag = true

                ["1.21.1"]
                loaders = []
                level = 21
                """);
        assertEquals(Map.of("level", "17", "ratio", "1.5", "flag", "true"), file.properties());
        assertEquals("21", file.record("1.21.1").properties().get("level"));
        assertEquals(List.of(), file.record("1.21.1").loaders());
    }

    @Test
    void versionsComeInTheFilesOrder() {
        PropertiesFile file = PropertiesFile.parse("""
                ["26.3"]
                loaders = ["fabric", "neoforge"]

                ["1.20.1"]
                loaders = ["fabric", "forge"]

                ["1.21.10"]
                loaders = ["forge", "neoforge"]

                ["1.21.3"]
                loaders = ["fabric"]
                """);
        assertEquals(List.of("26.3", "1.20.1", "1.21.10", "1.21.3"), file.versions());
        assertEquals(List.of("26.3", "1.20.1", "1.21.3"), file.versionsFor(ModLoaderType.FABRIC));
        assertEquals(List.of("26.3", "1.21.10"), file.versionsFor(ModLoaderType.NEOFORGE));
    }

    @Test
    void aVersionWithoutARecordStops() {
        PropertiesFile file = PropertiesFile.parse("""
                ["1.20.1"]
                loaders = ["fabric"]

                ["1.21.1"]
                loaders = ["fabric"]
                """);
        assertEquals(FILE + "no record for Minecraft 1.19, [\"1.19\"]. It has 1.20.1, 1.21.1",
                assertThrows(GradleException.class, () -> file.record("1.19")).getMessage());
    }

    @Test
    void aSyntaxErrorNamesItsLine() {
        String message = stops("""
                mod_id = "example"
                mod_name =
                """);
        assertTrue(message.startsWith(FILE) && message.contains("line 2"), message);
    }

    @Test
    void aFileNeedsARecord() {
        assertEquals(FILE + "no version has a record, [\"<version>\"]", stops("mod_id = \"example\"\n"));
    }

    // Stonecutter's file had a [targets] table of loaders, and version tables without them
    @Test
    void stonecuttersLayoutStops() {
        assertEquals(FILE + "[\"targets\"]" + NEEDS_LOADERS, stops("""
                [targets]
                "1.21.1" = ["fabric"]

                ["1.21.1"]
                java_version = 21
                """));
    }

    @Test
    void aRecordNeedsItsLoaders() {
        String needs = FILE + "[\"1.21.1\"]" + NEEDS_LOADERS;
        assertEquals(needs, stops("""
                ["1.21.1"]
                forge_version = "52.1.16"
                """));
        assertEquals(needs, stops("""
                ["1.21.1"]
                loaders = "fabric"
                """));
        String unknown = stops("""
                ["1.21.1"]
                loaders = ["fabric", "neoforg"]
                """);
        assertTrue(unknown.startsWith(FILE + "[\"1.21.1\"]: ") && unknown.contains("neoforg"), unknown);
    }

    // without quotes TOML reads the dots as nested tables: 1, 21, 1
    @Test
    void aVersionGoesInQuotes() {
        assertEquals(FILE + "[\"1\"]" + NEEDS_LOADERS, stops("""
                [1.21.1]
                loaders = ["fabric"]
                """));
    }

    @Test
    void aFactOfAnotherKindStops() {
        assertEquals(FILE + "[\"1.21.1\"]: java_version must be a whole number", stops("""
                ["1.21.1"]
                loaders = ["fabric"]
                java_version = "21"
                """));
        assertEquals(FILE + "[\"1.21.1\"]: resource_pack_format must be a whole number", stops("""
                ["1.21.1"]
                loaders = ["fabric"]
                resource_pack_format = 34.5
                """));
        assertEquals(FILE + "[\"1.21.1\"]: obfuscated must be true or false", stops("""
                ["1.21.1"]
                loaders = ["fabric"]
                obfuscated = "no"
                """));
    }

    @Test
    void thePluginsNamesBelongInARecord() {
        for (String line : List.of("java_version = 21", "obfuscated = false", "loaders = [\"fabric\"]")) {
            String name = line.substring(0, line.indexOf(' '));
            assertEquals(FILE + name + " belongs in a version's record, [\"<version>\"]", stops(line + """

                    ["1.21.1"]
                    loaders = ["fabric"]
                    """));
        }
    }

    @Test
    void aPropertyIsAStringANumberOrTrueOrFalse() {
        String record = """

                ["1.21.1"]
                loaders = ["fabric"]
                """;
        assertEquals(FILE + "mod_tags must be a string, a number or true/false",
                stops("mod_tags = [\"a\", \"b\"]\n" + record));
        for (String line : List.of("mod_tags = [\"a\", \"b\"]", "released = 2024-06-13", "extra = { a = 1 }")) {
            String name = line.substring(0, line.indexOf(' '));
            assertEquals(FILE + "[\"1.21.1\"]: " + name + " must be a string, a number or true/false",
                    stops(record + line + "\n"));
        }
    }

    @Test
    void readsTheFile(@TempDir Path dir) throws IOException {
        Path file = dir.resolve(PropertiesFile.NAME);
        Files.writeString(file, """
                ["1.21.1"]
                loaders = ["fabric"]
                """);
        assertEquals(List.of("1.21.1"), PropertiesFile.read(file).versions());
        String message = assertThrows(GradleException.class, () -> PropertiesFile.read(dir.resolve("missing.toml")))
                .getMessage();
        assertTrue(message.startsWith("Can't read ") && message.endsWith("missing.toml"), message);
    }

    private static String stops(String toml) {
        return assertThrows(GradleException.class, () -> PropertiesFile.parse(toml)).getMessage();
    }
}
