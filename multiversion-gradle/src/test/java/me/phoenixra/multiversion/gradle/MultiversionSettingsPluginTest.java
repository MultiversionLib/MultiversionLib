package me.phoenixra.multiversion.gradle;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MultiversionSettingsPluginTest {
    private static final String FILE = """
            mod_id = "example"
            loader_version = "1.0"

            ["1.20.1"]
            loaders = ["fabric"]

            ["1.21.3"]
            loaders = ["fabric", "forge"]
            loader_version = "2.0"
            only_here = "x"

            ["1.21.10"]
            loaders = ["forge"]
            """;
    // what a node reads: a property, one only 1.21.3 has, and a fact
    private static final String NODE = """
            plugins {
                id "me.phoenixra.multiversion"
            }
            multiversion.minecraftVersion = stonecutter.current.version
            def properties = multiversion.properties
            println "node ${path}: ${properties.get("loader_version")} ${properties.getOrNull("only_here")} java ${multiversion.minecraftInfo.javaVersion}"
            """;

    @RegisterExtension
    final TestBuild build = new TestBuild();

    @Test
    void theSettingsScriptReadsTheVersions() throws IOException {
        String output = settings(FILE, """
                println "versions " + multiversion.versions
                println "forge " + multiversion.versionsFor("forge")
                """).runner("help").build().getOutput();
        assertTrue(output.contains("versions [1.20.1, 1.21.3, 1.21.10]"), output);
        assertTrue(output.contains("forge [1.21.3, 1.21.10]"), output);
    }

    @Test
    void aLoaderThePluginDoesNotKnowStops() throws IOException {
        String output = settings(FILE, "multiversion.versionsFor(\"quilt\")\n").runner("help").buildAndFail().getOutput();
        assertTrue(output.contains("'quilt'") && output.contains("ModLoaderType"), output);
    }

    @Test
    void theFileIsNeeded() throws IOException {
        settings(FILE, "");
        Files.delete(build.dir().resolve("multiversion.properties.toml"));
        String output = build.runner("help").buildAndFail().getOutput();
        assertTrue(output.contains("Can't read") && output.contains("multiversion.properties.toml"), output);
    }

    @Test
    void aMistakeInTheFileStopsTheBuild() throws IOException {
        String output = settings("""
                ["1.21.3"]
                forge_version = "53.1.12"
                """, "").runner("help").buildAndFail().getOutput();
        assertTrue(output.contains("multiversion.properties.toml: [\"1.21.3\"] needs its loaders"), output);
    }

    // the settings script loads the jar itself and the nodes get it from buildSrc, as in Visor
    @ParameterizedTest
    @ValueSource(strings = {"0.9.8", "0.10"})
    void stonecuttersBranchesComeFromTheFile(String stonecutter) throws IOException {
        build.properties(FILE);
        build.write("api/build.gradle", NODE);
        build.write("forge/build.gradle", NODE);
        String output = build.stonecutterBuild(stonecutter, """
                branch("api") { versions(multiversion.versions) }
                branch("forge") { versions(multiversion.versionsFor("forge")) }
                vcsVersion = "1.21.10"
                """, "1.21.10", "println \"controller: ${multiversion.properties.get(\"mod_id\")}\"\n")
                .withArguments("help").build().getOutput();
        assertTrue(output.contains("node :api:1.20.1: 1.0 null java 17"), output);
        assertTrue(output.contains("node :api:1.21.3: 2.0 x java 21"), output);
        assertTrue(output.contains("node :api:1.21.10: 1.0 null java 21"), output);
        assertTrue(output.contains("node :forge:1.21.3: 2.0 x java 21"), output);
        assertTrue(output.contains("node :forge:1.21.10: 1.0 null java 21"), output);
        assertFalse(output.contains("node :forge:1.20.1"), output);
        assertTrue(output.contains("controller: example"), output);
    }

    private TestBuild settings(String toml, String script) throws IOException {
        build.properties(toml);
        build.write("settings.gradle", build.read("settings.gradle") + script);
        return build;
    }
}
