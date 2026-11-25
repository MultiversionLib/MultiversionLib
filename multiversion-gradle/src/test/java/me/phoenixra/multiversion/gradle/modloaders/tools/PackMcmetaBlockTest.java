package me.phoenixra.multiversion.gradle.modloaders.tools;

import me.phoenixra.multiversion.gradle.TestBuild;
import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.TaskOutcome;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PackMcmetaBlockTest {
    // A build's own task needs the class, as Visor's visor.loader.gradle imports it
    private static final List<String> TASK_CLASS = List.of(PackMcmetaTool.class.getName());

    @RegisterExtension
    final TestBuild build = new TestBuild();

    @Test
    void theBlockPutsPackMcmetaIntoTheResources() throws IOException {
        build.javaProject("""
                multiversion {
                    minecraftVersion = "1.21.11"
                    modLoaderTools.packMcmeta {
                        description = "Test mod"
                    }
                }
                """, "processResources").build();
        String json = build.read("build/resources/main/pack.mcmeta");
        assertTrue(json.contains("\"description\": \"Test mod\""), json);
        assertTrue(json.contains("\"pack_format\": 75"), json);
    }

    @Test
    void applyToPutsTheSamePackMcmetaIntoAnotherCopyTask() throws IOException {
        build.javaProject("""
                multiversion.minecraftVersion = "1.21.11"
                def api = tasks.register("processApiResources", Sync) {
                    into layout.buildDirectory.dir("apijar")
                }
                multiversion {
                    modLoaderTools.packMcmeta {
                        description = "Test mod"
                        applyTo(api)
                    }
                }
                """, "processApiResources").build();
        String json = build.read("build/apijar/pack.mcmeta");
        assertTrue(json.contains("\"description\": \"Test mod\""), json);
    }

    @Test
    void aBuildRegistersItsOwnTaskForAJarWithAnotherDescription() throws IOException {
        build.javaProject(TASK_CLASS, """
                multiversion.minecraftVersion = "1.21.11"
                tasks.register("generateApiPackMcmeta", PackMcmetaTool.Generate) {
                    packDescription = "Test API"
                }
                """, "generateApiPackMcmeta").build();
        String json = build.read("build/generated/multiversion/generateApiPackMcmeta/pack.mcmeta");
        assertTrue(json.contains("\"description\": \"Test API\""), json);
        assertTrue(json.contains("\"pack_format\": 75"), json);
    }

    @Test
    void aTasksOwnVersionWinsOverTheProjects() throws IOException {
        build.javaProject(TASK_CLASS, """
                multiversion.minecraftVersion = "1.21.11"
                tasks.register("generateOldPackMcmeta", PackMcmetaTool.Generate) {
                    minecraftVersion = "1.20.1"
                    packDescription = "Test API"
                }
                """, "generateOldPackMcmeta").build();
        String json = build.read("build/generated/multiversion/generateOldPackMcmeta/pack.mcmeta");
        assertTrue(json.contains("\"pack_format\": 15"), json);
    }

    // the task takes the formats as inputs, so Gradle runs it again when the file changes one
    @Test
    void aFactTheFileChangesReachesPackMcmeta() throws IOException {
        String file = """
                ["1.21.11"]
                loaders = ["forge"]
                resource_pack_format = %d
                """;
        build.properties(file.formatted(76)).javaProject("""
                multiversion {
                    minecraftVersion = "1.21.11"
                    modLoaderTools.packMcmeta {
                        description = "Test mod"
                    }
                }
                """, "processResources").build();
        String json = build.read("build/resources/main/pack.mcmeta");
        assertTrue(json.contains("\"pack_format\": 76"), json);
        assertEquals(TaskOutcome.UP_TO_DATE, build.runner("processResources").build().task(":generatePackMcmeta").getOutcome());

        build.properties(file.formatted(77));
        BuildResult changed = build.runner("processResources").build();
        assertEquals(TaskOutcome.SUCCESS, changed.task(":generatePackMcmeta").getOutcome());
        json = build.read("build/resources/main/pack.mcmeta");
        assertTrue(json.contains("\"pack_format\": 77"), json);
    }

    // a version only the file knows: the task takes its formats from the record, not from the plugin's table
    @Test
    void aVersionOnlyTheFileKnowsGetsItsPackMcmeta() throws IOException {
        build.properties("""
                ["27.1"]
                loaders = ["forge"]
                java_version = 25
                resource_pack_format = 101
                data_pack_format = 125
                obfuscated = false
                """).javaProject("""
                multiversion {
                    minecraftVersion = "27.1"
                    modLoaderTools.packMcmeta {
                        description = "Test mod"
                    }
                }
                """, "processResources").build();
        String json = build.read("build/resources/main/pack.mcmeta");
        assertTrue(json.contains("\"pack_format\": 101"), json);
        assertTrue(json.contains("\"max_format\": 125"), json);
    }

    @Test
    void withoutTheBlockThereIsNoTask() throws IOException {
        BuildResult result = build.javaProject("multiversion.minecraftVersion = \"1.21.11\"\n", "tasks", "--all")
                .build();
        assertFalse(result.getOutput().contains("generatePackMcmeta"), result.getOutput());
    }
}
