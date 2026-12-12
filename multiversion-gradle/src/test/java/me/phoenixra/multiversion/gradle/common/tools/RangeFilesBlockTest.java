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
    private static final String OLD = "src/main/multiversion/1.20.1/p/C.java";
    private static final String CLASSES = "build/classes/java/main/p/";
    private static final String BLOCK = """
            multiversion {
                minecraftVersion = "%s"
                commonTools.rangeFiles { }
            }
            """;
    private static final String HANDS = "src/main/multiversion/1.20.1/p/Hands.java";
    // PlayerRenderer is AvatarRenderer from 1.21.9 on
    private static final String HANDS_IN_ITS_NAMES = """
            //? if >=1.20.1 <=1.21.1 {
            package p;

            import net.minecraft.client.renderer.entity.player.PlayerRenderer;

            class Hands {
                PlayerRenderer renderer;
            }
            //?}
            """;
    private static final String RENAMES = """
            multiversion {
                stonecutterTools.renames { }
            }
            """;
    @RegisterExtension
    final TestBuild build = new TestBuild();

    // p.C has a copy from 1.21.5 on in java, and one for 1.20.1-1.21.1 in multiversion, both written as code. The
    // second class in each tells which was compiled
    @BeforeEach
    void writeCopies() throws IOException {
        build.write("src/main/java/p/A.java", "package p;\n\npublic class A {\n}\n");
        build.write(IN_JAVA, """
                //? if >=1.21.5 {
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
                //?}
                """);
        build.write(OLD, """
                //? if >=1.20.1 <=1.21.1 {
                package p;

                public class C {
                    public static final String NAME = "old";
                }

                class CompiledOld {
                }
                //?}
                """);
    }

    @Test
    void aVersionCompilesTheCopiesOfItsRange() throws IOException {
        build.javaProject(BLOCK.formatted("26.3"), "compileJava").build();
        assertTrue(build.exists(CLASSES + "CompiledNew.class"));
        assertFalse(build.exists(CLASSES + "CompiledOld.class"));

        build.javaProject(BLOCK.formatted("1.20.6"), "compileJava").build();
        assertTrue(build.exists(CLASSES + "CompiledOld.class"));
        assertFalse(build.exists(CLASSES + "CompiledNew.class"));
    }

    @Test
    void withoutTheBlockAFolderOfMultiversionIsNotCompiled() throws IOException {
        build.javaProject("multiversion.minecraftVersion = \"1.20.6\"\n", "compileJava").build();
        assertTrue(build.exists(CLASSES + "CompiledNew.class"));
        assertFalse(build.exists(CLASSES + "CompiledOld.class"));
    }

    @Test
    void theSourcesJarHasTheCopyOfItsVersion() throws IOException {
        build.javaProject(BLOCK.formatted("1.20.6") + "java.withSourcesJar()\n", "sourcesJar").build();
        assertEquals(List.of("p/A.java", "p/C.java"), sourcesIn("build/libs").keySet().stream().toList());
        assertTrue(sourcesIn("build/libs").get("p/C.java").startsWith("//? if >=1.20.1 <=1.21.1 {"));
    }

    @Test
    void theTaskListsTheCopiesTheVersionCompiles() throws IOException {
        String output = build.javaProject(BLOCK.formatted("26.3"), "rangeFiles").build().getOutput();
        assertTrue(output.contains("Minecraft 26.3 compiles 1 of the 2 range files:"), output);
        assertTrue(output.contains("  java/p/C.java (1.21.5+)"), output);
    }

    @Test
    void twoCopiesForOneVersionStop() throws IOException {
        build.write("src/main/multiversion/1.20.6/p/C.java", "//? if >=1.20.6 <=26.3 {\npackage p;\n//?}\n");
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
        build.write("src/main/multiversion/1.21.9/p/D.java", "//? if =1.21.9 {\npackage p;\n//?}\n");
        String output = build.javaProject(BLOCK.formatted("26.3"), "compileJava").buildAndFail().getOutput();
        assertTrue(output.contains("multiversion/1.21.9/p/D.java (1.21.9): the build has no Minecraft 1.21.9."
                + " Its versions are 1.20.1, 1.21.1, 1.21.5, 26.3."), output);
    }

    @Test
    void aFileOfMultiversionWithoutItsRangeStops() throws IOException {
        build.write("src/main/multiversion/1.20.1/p/D.java", "package p;\n\nclass D {\n}\n");
        String output = build.javaProject(BLOCK.formatted("26.3"), "compileJava").buildAndFail().getOutput();
        assertTrue(output.contains("D.java: a file of multiversion is a copy, and starts with its range"), output);
    }

    @Test
    void theBlockNeedsTheMinecraftVersion() throws IOException {
        String output = build.javaProject("multiversion.commonTools.rangeFiles { }\n", "help").buildAndFail()
                .getOutput();
        assertTrue(output.contains("set multiversion.minecraftVersion above the rangeFiles"), output);
    }

    @Test
    void underStonecutterEveryVersionCompilesItsCopy() throws IOException {
        stonecutterBuild().withArguments("Refresh active project").build();
        stonecutterBuild().withArguments("compileJava").build();
        assertCompiled("1.20.1", "Old", "New");
        assertCompiled("1.21.5", "New", "Old");
        assertCompiled("26.3", "New", "Old");
    }

    @Test
    void aCopyForOneVersionIsWrittenWithAnEqualsSign() throws IOException {
        String single = "src/main/multiversion/1.21.5/p/E.java";
        build.write(single, "//? if =1.21.5 {\npackage p;\n\nclass CompiledSingle {\n}\n//?}\n");
        stonecutterBuild().withArguments("Refresh active project").build();
        assertTrue(build.read(single).endsWith("*///?}\n"), build.read(single));
        stonecutterBuild().withArguments("compileJava").build();
        assertTrue(build.exists("versions/1.21.5/" + CLASSES + "CompiledSingle.class"));
        assertFalse(build.exists("versions/1.20.1/" + CLASSES + "CompiledSingle.class"));
        assertFalse(build.exists("versions/26.3/" + CLASSES + "CompiledSingle.class"));
    }

    @Test
    void aRefreshCommentsOutTheCopiesOutsideTheActiveVersion() throws IOException {
        String inJava = build.read(IN_JAVA);
        stonecutterBuild().withArguments("Refresh active project").build();
        String old = build.read(OLD);
        assertTrue(old.startsWith("//? if >=1.20.1 <=1.21.1 {\n/*package p;"), old);
        assertTrue(old.endsWith("*///?}\n"), old);
        assertEquals(inJava, build.read(IN_JAVA));
    }

    @Test
    void aCopyInTheWrongFormStopsTheActiveVersionsCompile() throws IOException {
        String output = stonecutterBuild().withArguments(":26.3:compileJava").buildAndFail().getOutput();
        assertTrue(output.contains("multiversion/1.20.1/p/C.java (1.20.1-1.21.1) is outside Minecraft 26.3 but not"
                + " commented out."), output);
        assertTrue(output.contains("Run gradlew \"Refresh active project\" to give them the form of Minecraft 26.3."),
                output);
        // another version compiles what Stonecutter generated for it
        stonecutterBuild().withArguments(":1.20.1:compileJava").build();
        assertCompiled("1.20.1", "Old", "New");
    }

    @Test
    void aSwitchMovesNoFileAndComesBackByteForByte() throws IOException {
        stonecutterBuild().withArguments("Refresh active project").build();
        String inJava = build.read(IN_JAVA);
        String old = build.read(OLD);

        stonecutterBuild().withArguments("Set active project to 1.20.1").build();
        assertTrue(build.read(IN_JAVA).endsWith("*///?}\n"), build.read(IN_JAVA));
        assertTrue(build.read(OLD).startsWith("//? if >=1.20.1 <=1.21.1 {\npackage p;"), build.read(OLD));
        assertFalse(build.exists("src/main/multiversion/1.21.5"));
        stonecutterBuild().withArguments("compileJava").build();
        assertCompiled("1.20.1", "Old", "New");

        stonecutterBuild().withArguments("Reset active project").build();
        assertEquals(inJava, build.read(IN_JAVA));
        assertEquals(old, build.read(OLD));
    }

    @Test
    void eachVersionsSourcesJarHasItsCopy() throws IOException {
        stonecutterBuild().withArguments("Refresh active project").build();
        stonecutterBuild("0.10", "java.withSourcesJar()\n").withArguments("sourcesJar").build();
        assertEquals(List.of("p/A.java", "p/C.java"), sourcesOf("1.20.1").keySet().stream().toList());
        assertTrue(sourcesOf("1.20.1").get("p/C.java").startsWith("//? if >=1.20.1 <=1.21.1 {\npackage p;"));
        assertEquals(List.of("p/A.java", "p/C.java"), sourcesOf("26.3").keySet().stream().toList());
        assertTrue(sourcesOf("26.3").get("p/C.java").startsWith("//? if >=1.21.5 {\npackage p;"));
    }

    @Test
    void aFolderThatAppearsWhileTheBuildRunsStops() throws IOException {
        String output = stonecutterBuild("0.10", """
                tasks.register("newCopy") {
                    def copy = rootProject.file("src/main/multiversion/1.21.5/p/D.java")
                    doLast {
                        copy.parentFile.mkdirs()
                        copy.text = "//? if =1.21.5 {\\npackage p;\\n//?}\\n"
                    }
                }
                tasks.named("checkRangeFiles") { mustRunAfter "newCopy" }
                """).withArguments(":1.20.1:newCopy", ":1.20.1:compileJava").buildAndFail().getOutput();
        assertTrue(output.contains("multiversion/1.21.5 appeared after the build set up its source directories, so its"
                + " copies would be left out. Run the build again."), output);
    }

    @Test
    void anOlderStonecutterStops() throws IOException {
        String output = stonecutterBuild("0.9.8", "").withArguments("help").buildAndFail().getOutput();
        assertTrue(output.contains("rangeFiles { } needs Stonecutter 0.10 or newer, found: 0.9.8"), output);
    }

    // renamed while it is code, a copy is left alone as a comment: it keeps the names of where it was last active
    @Test
    void aCommentedCopyKeepsTheNamesOfTheVersionItWasLastActiveIn() throws IOException {
        build.write(HANDS, HANDS_IN_ITS_NAMES.replace("PlayerRenderer", "AvatarRenderer"));
        stonecutterBuild("0.10", "", RENAMES).withArguments("Refresh active project").build();
        assertTrue(build.read(HANDS).contains("    AvatarRenderer renderer;"), build.read(HANDS));

        stonecutterBuild("0.10", "", RENAMES).withArguments("Set active project to 1.20.1").build();
        assertEquals(HANDS_IN_ITS_NAMES, build.read(HANDS));
        stonecutterBuild("0.10", "", RENAMES).withArguments("Reset active project").build();
        String commented = build.read(HANDS);
        assertTrue(commented.endsWith("*///?}\n"), commented);
        assertTrue(commented.contains("    PlayerRenderer renderer;"), commented);
    }

    // the check before a switch reads code: a copy in its own names that a refresh is yet to comment out has to pass
    // it by. Once a comment, it comes back from a switch byte for byte
    @Test
    void aCopyInItsOwnNamesComesBackFromASwitch() throws IOException {
        build.write(HANDS, HANDS_IN_ITS_NAMES);
        String output = stonecutterBuild("0.10", "", RENAMES).withArguments("Refresh active project").buildAndFail()
                .getOutput();
        assertTrue(output.contains("would become: import net.minecraft.client.renderer.entity.player.AvatarRenderer;"),
                output);
        stonecutterBuild("0.10", "", RENAMES).withArguments("Refresh active project", "-x", "checkRenamesComeBack")
                .build();
        String commented = build.read(HANDS);
        assertTrue(commented.contains("    PlayerRenderer renderer;"), commented);

        stonecutterBuild("0.10", "", RENAMES).withArguments("Set active project to 1.20.1").build();
        assertEquals(HANDS_IN_ITS_NAMES, build.read(HANDS));
        stonecutterBuild("0.10", "", RENAMES).withArguments("Reset active project").build();
        assertEquals(commented, build.read(HANDS));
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
        return stonecutterBuild(stonecutter, more, "");
    }

    // and {@code controller} in stonecutter.gradle
    private GradleRunner stonecutterBuild(String stonecutter, String more, String controller) throws IOException {
        String active = build.exists("stonecutter.gradle") ? activeVersion() : "26.3";
        GradleRunner runner = build.stonecutterBuild(stonecutter, """
                versions("1.20.1", "1.21.5", "26.3")
                vcsVersion = "26.3"
                """, active, controller);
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
