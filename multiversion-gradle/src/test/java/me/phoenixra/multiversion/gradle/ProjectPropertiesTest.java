package me.phoenixra.multiversion.gradle;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ProjectPropertiesTest {
    private static final String FILE = """
            mod_id = "example"
            loader_version = "1.0"

            ["1.21.3"]
            loaders = ["fabric"]
            loader_version = "2.0"
            only_here = "x"
            """;

    @RegisterExtension
    final TestBuild build = new TestBuild();

    @BeforeEach
    void writeProperties() throws IOException {
        build.properties(FILE);
    }

    @Test
    void aProjectReadsItsVersionsProperties() throws IOException {
        String output = build.javaProject("""
                multiversion.minecraftVersion = "1.21.3"
                def properties = multiversion.properties
                println "read " + [properties.get("mod_id"), properties.get("loader_version"), properties.get("only_here"),
                                   properties.get("java_version"), properties.getOrNull("absent")]
                """, "help").build().getOutput();
        assertTrue(output.contains("read [example, 2.0, x, 21, null]"), output);
    }

    @Test
    void aNameTheFileLacksStops() throws IOException {
        String output = build.javaProject("""
                multiversion.minecraftVersion = "1.21.3"
                multiversion.properties.get("absent")
                """, "help").buildAndFail().getOutput();
        assertTrue(output.contains("multiversion.properties.toml: no absent for Minecraft 1.21.3"), output);
    }

    @Test
    void aProjectWithoutAVersionReadsTheModWideOnes() throws IOException {
        String output = build.javaProject("""
                def properties = multiversion.properties
                println "read " + [properties.get("loader_version"), properties.getOrNull("only_here")]
                properties.get("only_here")
                """, "help").buildAndFail().getOutput();
        assertTrue(output.contains("read [1.0, null]"), output);
        assertTrue(output.contains("multiversion.properties.toml: no only_here at the top level, and root project 'test' "
                + "has no Minecraft version"), output);
    }

    @Test
    void exposeMakesThemProjectProperties() throws IOException {
        String output = build.javaProject("""
                multiversion.minecraftVersion = "1.21.3"
                multiversion.properties.expose()
                println "exposed ${mod_id} ${loader_version} ${only_here} ${java_version} ${findProperty("absent")}"
                println "as ${java_version.getClass().simpleName}"
                """, "help").build().getOutput();
        assertTrue(output.contains("exposed example 2.0 x 21 null"), output);
        assertTrue(output.contains("as String"), output);
    }

    @Test
    void theFirstReadSettlesTheVersion() throws IOException {
        String output = build.javaProject("""
                multiversion.properties.get("mod_id")
                multiversion.minecraftVersion = "1.21.3"
                """, "help").buildAndFail().getOutput();
        assertTrue(output.contains("property 'minecraftVersion' is final"), output);
    }

    @Test
    void withoutTheSettingsPluginPropertiesStop() throws IOException {
        build.write("settings.gradle", "rootProject.name = \"test\"\n");
        String output = build.javaProject("multiversion.properties.get(\"mod_id\")\n", "help").buildAndFail().getOutput();
        assertTrue(output.contains("apply the plugin me.phoenixra.multiversion.settings in the settings script"), output);
    }
}
