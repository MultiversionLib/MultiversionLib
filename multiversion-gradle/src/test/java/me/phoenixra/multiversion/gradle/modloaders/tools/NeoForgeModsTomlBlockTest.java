package me.phoenixra.multiversion.gradle.modloaders.tools;

import me.phoenixra.multiversion.gradle.TestBuild;
import org.gradle.testkit.runner.BuildResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NeoForgeModsTomlBlockTest {
    @RegisterExtension
    final TestBuild build = new TestBuild();

    @BeforeEach
    void writeModsToml() throws IOException {
        build.write("src/main/resources/META-INF/neoforge.mods.toml", "modId = \"neoforge\"\ntype = \"required\"\n");
    }

    @ParameterizedTest
    @CsvSource({
            "1.20.2, mods.toml, neoforge.mods.toml, mandatory = true",
            "1.20.4, mods.toml, neoforge.mods.toml, type = \"required\"",
            "1.21.1, neoforge.mods.toml, mods.toml, type = \"required\""
    })
    void theBlockWritesTheVersionsMetadata(String version, String toml, String notToml, String dependency)
            throws IOException {
        build.javaProject("""
                multiversion {
                    minecraftVersion = "%s"
                    modLoaderTools.neoForgeModsToml { }
                }
                """.formatted(version), "processResources").build();
        assertFalse(build.exists("build/resources/main/META-INF/" + notToml));
        assertEquals("modId = \"neoforge\"\n" + dependency + "\n", build.read("build/resources/main/META-INF/" + toml));
    }

    @Test
    void applyToWritesAnotherCopyTaskAndEachTaskOnce() throws IOException {
        build.write("src/apijar/META-INF/neoforge.mods.toml", "type = \"required\"\n");
        build.javaProject("""
                multiversion.minecraftVersion = "1.20.2"
                def api = tasks.register("processApiResources", Sync) {
                    from "src/apijar"
                    into layout.buildDirectory.dir("apijar")
                }
                multiversion {
                    modLoaderTools.neoForgeModsToml {
                        applyTo(api)
                        applyTo(tasks.named("processResources"))
                    }
                }
                """, "processApiResources", "processResources").build();
        assertEquals("mandatory = true\n", build.read("build/apijar/META-INF/mods.toml"));
        assertEquals("modId = \"neoforge\"\nmandatory = true\n", build.read("build/resources/main/META-INF/mods.toml"));
    }

    @Test
    void aModsTomlInTheSourcesStopsTheBuild() throws IOException {
        build.write("src/main/resources/META-INF/mods.toml", "modId = \"neoforge\"\n");
        BuildResult result = build.javaProject("""
                multiversion {
                    minecraftVersion = "26.3"
                    modLoaderTools.neoForgeModsToml { }
                }
                """, "processResources").buildAndFail();
        assertTrue(result.getOutput().contains("name it neoforge.mods.toml,"), result.getOutput());
    }
}
