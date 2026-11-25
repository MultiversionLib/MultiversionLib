package me.phoenixra.multiversion.gradle.common.tools;

import me.phoenixra.multiversion.gradle.TestBuild;
import org.gradle.testkit.runner.GradleRunner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RangeFilesBlockTest {
    private static final String IN_JAVA = "src/main/java/p/C.java";
    private static final String PARKED_OLD = "src/main/multiversion/1.20.1/p/C.java";
    private static final String PARKED_NEW = "src/main/multiversion/1.21.5/p/C.java";
    private static final String CLASSES = "build/classes/java/main/p/";
    private static final String BLOCK = """
            multiversion {
                minecraftVersion = "%s"
                commonTools.rangeFiles { }
            }
            """;
    // the parked copy as a switch to 1.20.1 leaves it
    private static final String OLD_IN_THE_FORM_OF_1_20_1 = """
            // #!MC-VERSION:: 1.20.1-1.21.1
            package p;

            public class C {
                //? if >=1.21 {
                /*public static final String NAME = "1.21.1";
                *///?} else {
                public static final String NAME = "1.20.1";
                //?}
            }

            class CompiledOld {
            }
            """;
    @RegisterExtension
    final TestBuild build = new TestBuild();

    // p.C has a copy from 1.21.5 on, in java while 26.3 is active, and a parked one for 1.20.1-1.21.1.
    // The second class in each tells which was compiled.
    @BeforeEach
    void writeCopies() throws IOException {
        build.write("src/main/java/p/A.java", "package p;\n\npublic class A {\n}\n");
        build.write(IN_JAVA, """
                // #!MC-VERSION:: 1.21.5+
                package p;

                public class C {
                    //? if >=26 {
                    public static final String NAME = "26.3";
                    //?} else {
                    /*public static final String NAME = "1.21.5";
                    *///?}
                }

                class CompiledNew {
                }
                """);
        build.write(PARKED_OLD, """
                // #!MC-VERSION:: 1.20.1-1.21.1
                package p;

                public class C {
                    //? if >=1.21 {
                    public static final String NAME = "1.21.1";
                    //?} else {
                    /*public static final String NAME = "1.20.1";
                    *///?}
                }

                class CompiledOld {
                }
                """);
    }

    @Test
    void theActiveVersionCompilesItsCopyInJavaAndNoParkedOne() throws IOException {
        build.write("src/main/multiversion/1.20.1/p/OnlyOld.java", """
                // #!MC-VERSION:: 1.20.1-1.21.1
                package p;

                class OnlyOld {
                    ATypeThatOnlyOldVersionsHave field;
                }
                """);
        build.javaProject(BLOCK.formatted("26.3"), "compileJava").build();
        assertTrue(build.exists(CLASSES + "CompiledNew.class"));
        assertFalse(build.exists(CLASSES + "CompiledOld.class"));
        assertFalse(build.exists(CLASSES + "OnlyOld.class"));
    }

    @Test
    void aCopyOutOfPlaceStopsAndNamesTheTaskThatMovesIt() throws IOException {
        String output = build.javaProject(BLOCK.formatted("1.20.6"), "compileJava").buildAndFail().getOutput();
        assertTrue(output.contains("java/p/C.java belongs in multiversion/1.21.5 while Minecraft 1.20.6 is active."),
                output);
        assertTrue(output.contains("multiversion/1.20.1/p/C.java belongs in java while Minecraft 1.20.6 is active."),
                output);
        assertTrue(output.contains("Run gradlew :arrangeRangeFiles to move them."), output);
    }

    @Test
    void arrangeMovesTheVersionsCopiesIntoJavaAndParksTheOthers() throws IOException {
        build.javaProject(BLOCK.formatted("1.20.6"), "arrangeRangeFiles").build();
        assertTrue(build.read(IN_JAVA).startsWith("// #!MC-VERSION:: 1.20.1-1.21.1"));
        assertTrue(build.read(PARKED_NEW).startsWith("// #!MC-VERSION:: 1.21.5+"));
        assertFalse(build.exists("src/main/multiversion/1.20.1"));
        build.runner("compileJava").build();
        assertTrue(build.exists(CLASSES + "CompiledOld.class"));
        assertFalse(build.exists(CLASSES + "CompiledNew.class"));
    }

    // the tasks are named in the other order, and a task that reads src/main without the range files runs too
    @Test
    void theMoveComesBeforeTheCompileOfTheSameRun() throws IOException {
        build.write("src/main/resources/notes.txt", "a resource");
        build.javaProject(BLOCK.formatted("1.20.6"), "build", "arrangeRangeFiles").build();
        assertTrue(build.exists(CLASSES + "CompiledOld.class"));
        assertFalse(build.exists(CLASSES + "CompiledNew.class"));
        assertTrue(build.exists("build/resources/main/notes.txt"));
    }

    @Test
    void theMoveComesBeforeTheSourcesJarOfTheSameRun() throws IOException {
        build.javaProject(BLOCK.formatted("1.20.6") + "java.withSourcesJar()\n", "sourcesJar", "arrangeRangeFiles")
                .build();
        assertTrue(sourcesIn("build/libs").get("p/C.java").startsWith("// #!MC-VERSION:: 1.20.1-1.21.1"));
    }

    @Test
    void withoutTheBlockAParkedCopyIsNotCompiled() throws IOException {
        build.javaProject("multiversion.minecraftVersion = \"1.20.6\"\n", "compileJava").build();
        assertTrue(build.exists(CLASSES + "CompiledNew.class"));
        assertFalse(build.exists(CLASSES + "CompiledOld.class"));
    }

    @Test
    void theTaskListsTheCopiesTheVersionCompiles() throws IOException {
        String output = build.javaProject(BLOCK.formatted("26.3"), "rangeFiles").build().getOutput();
        assertTrue(output.contains("Minecraft 26.3 compiles 1 of the 2 range files:"), output);
        assertTrue(output.contains("  java/p/C.java (1.21.5+)"), output);
    }

    @Test
    void twoCopiesForOneVersionStop() throws IOException {
        build.write("src/main/multiversion/1.20.6/p/C.java", "// #!MC-VERSION:: 1.20.6-26.3\npackage p;\n");
        String output = build.javaProject(BLOCK.formatted("26.3"), "compileJava").buildAndFail().getOutput();
        assertTrue(output.contains("Minecraft 26.3 would compile two copies: multiversion/1.20.6/p/C.java"
                + " (1.20.6-26.3) and java/p/C.java (1.21.5+)."), output);
    }

    @Test
    void aRangeWithAVersionTheBuildLacksStops() throws IOException {
        build.properties("""
                ["1.20.1"]
                loaders = ["fabric"]
                ["1.21.1"]
                loaders = ["fabric"]
                ["1.21.5"]
                loaders = ["fabric"]
                ["26.3"]
                loaders = ["fabric"]
                """);
        build.write("src/main/multiversion/1.21.9/p/D.java", "// #!MC-VERSION:: 1.21.9\npackage p;\n");
        String output = build.javaProject(BLOCK.formatted("26.3"), "compileJava").buildAndFail().getOutput();
        assertTrue(output.contains("multiversion/1.21.9/p/D.java (1.21.9): the build has no Minecraft 1.21.9."
                + " Its versions are 1.20.1, 1.21.1, 1.21.5, 26.3."), output);
    }

    @Test
    void aParkedFileWithoutItsRangeStops() throws IOException {
        build.write("src/main/multiversion/1.20.1/p/D.java", "package p;\n\nclass D {\n}\n");
        String output = build.javaProject(BLOCK.formatted("26.3"), "compileJava").buildAndFail().getOutput();
        assertTrue(output.contains("D.java: a parked file starts with its range"), output);
    }

    @Test
    void theBlockNeedsTheMinecraftVersion() throws IOException {
        String output = build.javaProject("multiversion.commonTools.rangeFiles { }\n", "help").buildAndFail()
                .getOutput();
        assertTrue(output.contains("set multiversion.minecraftVersion above the rangeFiles"), output);
    }

    @Test
    void underStonecutterEveryVersionCompilesItsCopy() throws IOException {
        stonecutterBuild().withArguments("compileJava").build();
        assertCompiled("1.20.1", "Old", "New");
        assertCompiled("1.21.5", "New", "Old");
        assertCompiled("26.3", "New", "Old");
    }

    @Test
    void anOlderStonecutterStops() throws IOException {
        String output = stonecutterBuild("0.9.8", "").withArguments("help").buildAndFail().getOutput();
        assertTrue(output.contains("rangeFiles { } needs Stonecutter 0.10 or newer, found: 0.9.8"), output);
    }

    @Test
    void aParkedCopyIsInTheSourcesJarUnderThePathOfItsClass() throws IOException {
        stonecutterBuild("0.10", "java.withSourcesJar()\n").withArguments("sourcesJar").build();
        assertEquals(List.of("p/A.java", "p/C.java"), sourcesOf("1.20.1").keySet().stream().toList());
        assertTrue(sourcesOf("1.20.1").get("p/C.java").startsWith("// #!MC-VERSION:: 1.20.1-1.21.1"));
        assertEquals(List.of("p/A.java", "p/C.java"), sourcesOf("26.3").keySet().stream().toList());
        assertTrue(sourcesOf("26.3").get("p/C.java").startsWith("// #!MC-VERSION:: 1.21.5+"));
    }

    @Test
    void aParkingFolderThatAppearsWhileTheBuildRunsStops() throws IOException {
        String output = stonecutterBuild("0.10", """
                tasks.register("newCopy") {
                    def copy = rootProject.file("src/main/multiversion/1.21.5/p/D.java")
                    doLast {
                        copy.parentFile.mkdirs()
                        copy.text = "// #!MC-VERSION:: 1.21.5"
                    }
                }
                tasks.named("checkRangeFiles") { mustRunAfter "newCopy" }
                """).withArguments(":1.20.1:newCopy", ":1.20.1:compileJava").buildAndFail().getOutput();
        assertTrue(output.contains("multiversion/1.21.5 appeared after the build set up its source directories, so its"
                + " copies would be left out. Run the build again."), output);
    }

    @Test
    void aSwitchMovesTheCopiesAndRewritesThemAll() throws IOException {
        stonecutterBuild().withArguments("Set active project to 1.20.1").build();
        String inJava = build.read(IN_JAVA);
        assertTrue(inJava.startsWith("// #!MC-VERSION:: 1.20.1-1.21.1"), inJava);
        assertTrue(inJava.contains("/*public static final String NAME = \"1.21.1\";"), inJava);
        String parked = build.read(PARKED_NEW);
        assertTrue(parked.contains("/*public static final String NAME = \"26.3\";"), parked);
        assertFalse(build.exists(PARKED_OLD));
        stonecutterBuild().withArguments("compileJava").build();
        assertCompiled("1.20.1", "Old", "New");
        assertCompiled("26.3", "New", "Old");
    }

    @Test
    void aSwitchAndBackPutsEveryCopyBack() throws IOException {
        stonecutterBuild().withArguments("Refresh active project").build();
        String inJava = build.read(IN_JAVA);
        String parked = build.read(PARKED_OLD);
        stonecutterBuild().withArguments("Set active project to 1.20.1").build();
        assertTrue(build.exists(PARKED_NEW));
        stonecutterBuild().withArguments("Reset active project").build();
        assertEquals(inJava, build.read(IN_JAVA));
        assertEquals(parked, build.read(PARKED_OLD));
        assertFalse(build.exists("src/main/multiversion/1.21.5"));
    }

    // p.B's old copy leaves the parking folder that p.C's old copy stays in. A developer's Gradle keeps what it knows
    // of a folder between builds, and a test build does with --watch-fs: the build after the move must not look for
    // p.B where it was
    @Test
    void theNextBuildFindsTheCopiesWhereTheMoveLeftThem() throws IOException {
        String oldB = "src/main/multiversion/1.20.1/p/B.java";
        build.write("src/main/java/p/B.java", "// #!MC-VERSION:: 26.3+\npackage p;\n\nclass B {\n}\n");
        build.write(oldB, "// #!MC-VERSION:: 1.20.1-1.21.5\npackage p;\n\nclass B {\n}\n");
        stonecutterBuild().withArguments("--watch-fs", "Set active project to 1.21.5").build();
        assertTrue(build.read("src/main/java/p/B.java").startsWith("// #!MC-VERSION:: 1.20.1-1.21.5"));
        assertFalse(build.exists(oldB));
        assertTrue(build.exists(PARKED_OLD));
        stonecutterBuild().withArguments("--watch-fs", "Reset active project").build();
        assertTrue(build.read("src/main/java/p/B.java").startsWith("// #!MC-VERSION:: 26.3+"));
        assertTrue(build.read(oldB).startsWith("// #!MC-VERSION:: 1.20.1-1.21.5"));
        stonecutterBuild().withArguments("--watch-fs", "compileJava").build();
        assertCompiled("1.20.1", "Old", "New");
    }

    @Test
    void theActiveVersionKeepsTheParkedFoldersOutOfItsSourceDirectories() throws IOException {
        String output = build.javaProject(BLOCK.formatted("26.3") + """
                tasks.register("sourceDirectories") {
                    def directories = sourceSets.main.java.srcDirs*.name
                    doLast { println "java source directories: " + directories }
                }
                """, "sourceDirectories").build().getOutput();
        assertTrue(output.contains("java source directories: [java]"), output);
    }

    @Test
    void aRefreshRewritesTheParkedCopiesToo() throws IOException {
        String formOfTheActiveVersion = build.read(PARKED_OLD);
        build.write(PARKED_OLD, OLD_IN_THE_FORM_OF_1_20_1);
        stonecutterBuild().withArguments("Refresh active project").build();
        assertEquals(formOfTheActiveVersion, build.read(PARKED_OLD));
    }

    @Test
    void aCopyThatMovedIsStillRewritten() throws IOException {
        String formOfTheActiveVersion = build.read(PARKED_OLD);
        Files.delete(build.dir().resolve(PARKED_OLD));
        build.write("src/main/multiversion/1.21.1/p/C.java", OLD_IN_THE_FORM_OF_1_20_1);
        stonecutterBuild().withArguments("Refresh active project").build();
        assertEquals(formOfTheActiveVersion, build.read(PARKED_OLD));
        // the same text once more, where the copy is now: it isn't the file Gradle saw in the other folder
        build.write(PARKED_OLD, OLD_IN_THE_FORM_OF_1_20_1);
        stonecutterBuild().withArguments("Refresh active project").build();
        assertEquals(formOfTheActiveVersion, build.read(PARKED_OLD));
        assertFalse(build.exists("src/main/multiversion/1.21.1"));
    }

    private void assertCompiled(String version, String compiled, String left) {
        String classes = "versions/" + version + "/" + CLASSES;
        assertTrue(build.exists(classes + "Compiled" + compiled + ".class"), version);
        assertFalse(build.exists(classes + "Compiled" + left + ".class"), version);
    }

    private Map<String, String> sourcesOf(String version) throws IOException {
        return sourcesIn("versions/" + version + "/build/libs");
    }

    // the Java files in the sources jar that is in a folder, by path
    private Map<String, String> sourcesIn(String libs) throws IOException {
        Map<String, String> sources = new TreeMap<>();
        try (Stream<Path> jars = Files.list(build.dir().resolve(libs))) {
            Path jar = jars.filter(file -> file.toString().endsWith("-sources.jar")).findFirst().orElseThrow();
            try (ZipFile zip = new ZipFile(jar.toFile())) {
                for (ZipEntry entry : zip.stream().filter(entry -> entry.getName().endsWith(".java")).toList()) {
                    String text = new String(zip.getInputStream(entry).readAllBytes(), StandardCharsets.UTF_8);
                    assertNull(sources.put(entry.getName(), text), entry.getName() + " is in the jar twice");
                }
            }
        }
        return sources;
    }

    private GradleRunner stonecutterBuild() throws IOException {
        return stonecutterBuild("0.10", "");
    }

    // Stonecutter's tree with the root as its only branch: every version project applies the plugin and the block,
    // and what follows in {@code more}
    private GradleRunner stonecutterBuild(String stonecutter, String more) throws IOException {
        String active = build.exists("stonecutter.gradle") ? activeVersion() : "26.3";
        GradleRunner runner = build.stonecutterBuild(stonecutter, """
                versions("1.20.1", "1.21.5", "26.3")
                vcsVersion = "26.3"
                """, active, "");
        build.write("build.gradle", """
                plugins {
                    id "java"
                    id "me.phoenixra.multiversion"
                }
                multiversion {
                    minecraftVersion = stonecutter.current.version
                    commonTools.rangeFiles { }
                }
                """ + more);
        return runner;
    }

    // a second run must not write stonecutter.gradle back to its first active version
    private String activeVersion() throws IOException {
        String script = build.read("stonecutter.gradle");
        int start = script.indexOf("stonecutter.active \"") + "stonecutter.active \"".length();
        return script.substring(start, script.indexOf('"', start));
    }
}
