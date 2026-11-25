package me.phoenixra.multiversion.gradle;

import org.gradle.testkit.runner.GradleRunner;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

import java.io.File;
import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * A throwaway build in a folder of its own, for Gradle TestKit. A test class keeps one in a field with
 * {@code @RegisterExtension}: every test then starts with a new, empty folder, deleted after the test.
 */
public final class TestBuild implements BeforeEachCallback, AfterEachCallback {
    /** How long the folder's deletion waits for a file somebody still holds: far longer than Gradle holds one. */
    private static final Duration PATIENCE = Duration.ofSeconds(10);
    private static final long PAUSE_MILLIS = 20;

    private final Duration patience;
    private Path dir;

    public TestBuild() {
        this(PATIENCE);
    }

    TestBuild(Duration patience) {
        this.patience = patience;
    }

    @Override
    public void beforeEach(ExtensionContext context) throws IOException {
        dir = Files.createTempDirectory("multiversion-test-");
    }

    /**
     * Deletes the folder. Gradle's daemon keeps its cache of plugin ids open up to 200 ms after writing to it, so a
     * build that ends sooner returns with two files of its {@code .gradle} folder still held, and Windows doesn't
     * delete a held file. JUnit's own temp folder fails the test then. Here what can't be deleted is tried again,
     * until it is gone or the patience runs out.
     */
    @Override
    public void afterEach(ExtensionContext context) throws IOException, InterruptedException {
        if (dir == null) {
            return;
        }
        long start = System.nanoTime();
        Map<Path, IOException> held = deleteWhatItCan();
        while (!held.isEmpty()) {
            if (System.nanoTime() - start > patience.toNanos()) {
                IOException failure = new IOException("Can't delete the build's folder: after " + patience.toMillis()
                        + " ms somebody still holds " + namesOf(held.keySet()));
                held.values().forEach(failure::addSuppressed);
                throw failure;
            }
            Thread.sleep(PAUSE_MILLIS);
            held = deleteWhatItCan();
        }
    }

    /** One pass over the folder: what could not be deleted, with the reason. Nothing when the folder is gone. */
    private Map<Path, IOException> deleteWhatItCan() throws IOException {
        Map<Path, IOException> held = new LinkedHashMap<>();
        if (Files.notExists(dir)) {
            return held;
        }
        Files.walkFileTree(dir, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) {
                return delete(file);
            }

            @Override
            public FileVisitResult visitFileFailed(Path file, IOException failure) {
                held.put(file, failure);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path folder, IOException failure) {
                return delete(folder);
            }

            private FileVisitResult delete(Path path) {
                try {
                    Files.delete(path);
                } catch (AccessDeniedException failure) {
                    // a read-only file is one reason: writable, the next pass deletes it
                    path.toFile().setWritable(true);
                    held.put(path, failure);
                } catch (IOException failure) {
                    held.put(path, failure);
                }
                return FileVisitResult.CONTINUE;
            }
        });
        return held;
    }

    /** The held paths, without the folders that only stay because something in them does. */
    private static String namesOf(Set<Path> held) {
        return held.stream()
                .filter(path -> held.stream().noneMatch(other -> !other.equals(path) && other.startsWith(path)))
                .map(Path::toString).collect(Collectors.joining(", "));
    }

    /** The build's folder. */
    public Path dir() {
        if (dir == null) {
            throw new IllegalStateException("The build has no folder yet: its field needs @RegisterExtension");
        }
        return dir;
    }

    public Path write(String path, String text) throws IOException {
        Path file = dir().resolve(path);
        Files.createDirectories(file.getParent());
        return Files.writeString(file, text);
    }

    public String read(String path) throws IOException {
        return Files.readString(dir().resolve(path));
    }

    public boolean exists(String path) {
        return Files.exists(dir().resolve(path));
    }

    /**
     * Gives the build a multiversion.properties.toml, and a settings script that applies the settings plugin. Before
     * stonecutterBuild, whose settings script then applies it too.
     */
    public TestBuild properties(String toml) throws IOException {
        write("multiversion.properties.toml", toml);
        write("settings.gradle", """
                plugins {
                    id "me.phoenixra.multiversion.settings"
                }
                rootProject.name = "test"
                """);
        return this;
    }

    /** A java project that applies the plugin, with {@code script} after its plugins block. */
    public GradleRunner javaProject(String script, String... arguments) throws IOException {
        return javaProject(List.of(), script, arguments);
    }

    /** The same, with the classes the script imports: an import comes before the plugins block. */
    public GradleRunner javaProject(List<String> imports, String script, String... arguments) throws IOException {
        StringBuilder text = new StringBuilder();
        imports.forEach(name -> text.append("import ").append(name).append('\n'));
        write("build.gradle", text.append("""
                plugins {
                    id "java"
                    id "me.phoenixra.multiversion"
                }
                """).append(script).toString());
        return runner(arguments);
    }

    /** The build, with the plugin under test on its classpath. */
    public GradleRunner runner(String... arguments) throws IOException {
        if (!exists("settings.gradle")) {
            write("settings.gradle", "rootProject.name = \"test\"\n");
        }
        return GradleRunner.create().withProjectDir(dir().toFile()).withPluginClasspath().withArguments(arguments);
    }

    /**
     * A Stonecutter build on {@code stonecutter} (0.9.8 or 0.10): {@code tree} is the body of its
     * {@code create(rootProject)}, and its stonecutter.gradle applies the plugin, makes {@code active} active, then runs
     * {@code configuration}. It loads the plugin's jar from buildSrc, as Visor does: the classes TestKit injects can't
     * see the build's Stonecutter. A branch's build.gradle is the test's to write; the root's is a java project.
     * A build with a multiversion.properties.toml also applies the settings plugin, from the same jar on the settings
     * script's own classpath: buildSrc is built after the settings script runs.
     */
    public GradleRunner stonecutterBuild(String stonecutter, String tree, String active, String configuration)
            throws IOException {
        boolean old = stonecutter.startsWith("0.9.");
        write("buildSrc/build.gradle", """
                plugins {
                    id "java"
                }
                dependencies {
                    implementation files("%s")
                }
                """.formatted(jar()));
        boolean properties = exists("multiversion.properties.toml");
        write("settings.gradle", """
                pluginManagement {
                    repositories {
                        maven { url = "https://maven.kikugie.dev/releases" }
                        gradlePluginPortal()
                    }
                }
                %s
                plugins {
                    id "dev.kikugie.stonecutter" version "%s"
                }
                %s
                rootProject.name = "test"
                stonecutter {
                    %s
                    centralScript = "build.gradle"
                    create(rootProject) {
                %s
                    }
                }
                """.formatted(properties ? "buildscript { dependencies { classpath files(\"" + jar() + "\") } }" : "",
                stonecutter, properties ? "apply plugin: \"me.phoenixra.multiversion.settings\"" : "",
                old ? "kotlinController = false" : "", tree.indent(8)));
        write("stonecutter.gradle", """
                plugins {
                    %s
                    id "me.phoenixra.multiversion"
                }
                stonecutter.active "%s"
                """.formatted(old ? "id \"dev.kikugie.stonecutter\"" : "", active) + configuration);
        write("build.gradle", """
                plugins {
                    id "java"
                }
                """);
        return GradleRunner.create().withProjectDir(dir().toFile());
    }

    private static String jar() {
        return System.getProperty("multiversion.jar").replace(File.separatorChar, '/');
    }
}
