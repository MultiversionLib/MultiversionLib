package me.phoenixra.multiversion.gradle.modloaders.tools.packmcmeta;

import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.GradleRunner;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PackMcmetaBlockTest {
    @TempDir
    Path project;

    @Test
    void theBlockPutsPackMcmetaIntoTheResources() throws IOException {
        build("""
                multiversion {
                    minecraftVersion = "1.21.11"
                    modLoaderTools.packMcmeta {
                        description = "Test mod"
                    }
                }
                """, "processResources");
        String json = Files.readString(project.resolve("build/resources/main/pack.mcmeta"));
        assertTrue(json.contains("\"description\": \"Test mod\""), json);
        assertTrue(json.contains("\"pack_format\": 75"), json);
    }

    @Test
    void withoutTheBlockThereIsNoTask() throws IOException {
        BuildResult result = build("""
                multiversion.minecraftVersion = "1.21.11"
                """, "tasks", "--all");
        assertFalse(result.getOutput().contains("generatePackMcmeta"), result.getOutput());
    }

    private BuildResult build(String configuration, String... arguments) throws IOException {
        Files.writeString(project.resolve("settings.gradle"), "rootProject.name = \"test\"\n");
        Files.writeString(project.resolve("build.gradle"), """
                plugins {
                    id "java"
                    id "me.phoenixra.multiversion"
                }
                """ + configuration);
        return GradleRunner.create()
                .withProjectDir(project.toFile())
                .withPluginClasspath()
                .withArguments(arguments)
                .build();
    }
}
