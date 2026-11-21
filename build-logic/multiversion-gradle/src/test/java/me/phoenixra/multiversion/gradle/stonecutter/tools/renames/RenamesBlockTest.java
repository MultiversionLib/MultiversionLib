package me.phoenixra.multiversion.gradle.stonecutter.tools.renames;

import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.GradleRunner;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RenamesBlockTest {
    @TempDir
    Path project;

    @ParameterizedTest
    @ValueSource(strings = {"0.9.8", "0.10"})
    void stonecutterGetsMinecraftsRenamesThenTheBuildsOwn(String stonecutter) throws IOException {
        Path names = write("src/main/java/Names.java", """
                // net.minecraft.util.Util Lcom/mojang/renderpearl/api/pipeline/PrimitiveTopology; NewName
                """);
        stonecutterBuild(stonecutter, """
                multiversion {
                    stonecutterTools.renames {
                        clazz("1.21", "com.example.OldName", "com.example.NewName")
                    }
                }
                """).withArguments("Set active project to 1.20.1").build();
        assertEquals("""
                // net.minecraft.Util Lcom/mojang/blaze3d/vertex/VertexFormat$Mode; OldName
                """, Files.readString(names));
    }

    @Test
    void theBlockBelongsInStonecutterGradle() throws IOException {
        write("settings.gradle", "rootProject.name = \"test\"\n");
        write("build.gradle", """
                plugins {
                    id "me.phoenixra.multiversion"
                }
                multiversion {
                    stonecutterTools.renames {
                    }
                }
                """);
        BuildResult result = GradleRunner.create()
                .withProjectDir(project.toFile())
                .withPluginClasspath()
                .withArguments("help")
                .buildAndFail();
        assertTrue(result.getOutput().contains("renames { } goes in stonecutter.gradle"), result.getOutput());
    }

    // A Stonecutter build of 1.20.1 and 26.3, on 26.3, with the plugin applied in stonecutter.gradle. It loads the plugin's
    // jar from buildSrc, as Visor does: the classes TestKit injects can't see the build's Stonecutter.
    private GradleRunner stonecutterBuild(String stonecutter, String configuration) throws IOException {
        boolean old = stonecutter.startsWith("0.9.");
        write("buildSrc/build.gradle", """
                plugins {
                    id "java"
                }
                dependencies {
                    implementation files("%s")
                }
                """.formatted(System.getProperty("multiversion.jar").replace('\\', '/')));
        write("settings.gradle", """
                pluginManagement {
                    repositories {
                        maven { url = "https://maven.kikugie.dev/releases" }
                        gradlePluginPortal()
                    }
                }
                plugins {
                    id "dev.kikugie.stonecutter" version "%s"
                }
                rootProject.name = "test"
                stonecutter {
                    %s
                    create(rootProject) {
                        versions("1.20.1", "26.3")
                        vcsVersion = "26.3"
                    }
                }
                """.formatted(stonecutter, old ? "kotlinController = false" : ""));
        write("stonecutter.gradle", """
                plugins {
                    %s
                    id "me.phoenixra.multiversion"
                }
                stonecutter.active "26.3"
                """.formatted(old ? "id \"dev.kikugie.stonecutter\"" : "") + configuration);
        write("build.gradle", """
                plugins {
                    id "java"
                }
                """);
        return GradleRunner.create()
                .withProjectDir(project.toFile());
    }

    private Path write(String path, String text) throws IOException {
        Path file = project.resolve(path);
        Files.createDirectories(file.getParent());
        return Files.writeString(file, text);
    }
}