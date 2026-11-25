package me.phoenixra.multiversion.gradle.stonecutter.tools;

import me.phoenixra.multiversion.gradle.TestBuild;
import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.GradleRunner;
import org.gradle.testkit.runner.TaskOutcome;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RenamesBlockTest {
    private static final String TREE = """
            versions("1.20.1", "26.3")
            vcsVersion = "26.3"
            """;
    // the build's own rename, of a class the test's sources declare themselves
    private static final String BLOCK = """
            multiversion {
                stonecutterTools.renames {
                    clazz("1.21", "p.OldName", "p.NewName")
                }
            }
            """;
    private static final String GENERATE = ":1.20.1:stonecutterGenerate";

    @RegisterExtension
    final TestBuild build = new TestBuild();

    @Test
    void aSwitchGivesTheSourcesTheVersionsNamesAndASwitchBackTheirOwn() throws IOException {
        String newest = """
                package q;

                import p.NewName;
                import net.minecraft.util.Util;
                import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
                import com.mojang.renderpearl.api.vertex.VertexFormat;

                // a note keeps its names: OldName, NewName, com.mojang.blaze3d.vertex.VertexFormat.Mode
                class Names {
                    NewName name;
                    //? if >=1.21 {
                    Util util;
                    //?}
                    NewName after;
                    VertexFormat format;
                    PrimitiveTopology mode;
                    String descriptor = "Lcom/mojang/renderpearl/api/pipeline/PrimitiveTopology;";
                }
                """;
        Path names = build.write("src/main/java/q/Names.java", newest);
        // no import here: the full name follows the version, the bare word stays
        Path lang = build.write("src/main/resources/lang.json", "{\"NewName\": \"p.NewName\"}\n");
        GradleRunner runner = build.stonecutterBuild("0.10", TREE, "26.3", BLOCK);

        runner.withArguments("Set active project to 1.20.1").build();
        assertEquals("""
                package q;

                import p.OldName;
                import net.minecraft.Util;
                import com.mojang.blaze3d.vertex.VertexFormat.Mode;
                import com.mojang.blaze3d.vertex.VertexFormat;

                // a note keeps its names: OldName, NewName, com.mojang.blaze3d.vertex.VertexFormat.Mode
                class Names {
                    OldName name;
                    //? if >=1.21 {
                    /*Util util;
                    *///?}
                    OldName after;
                    VertexFormat format;
                    VertexFormat.Mode mode;
                    String descriptor = "Lcom/mojang/blaze3d/vertex/VertexFormat$Mode;";
                }
                """, Files.readString(names));
        assertEquals("{\"NewName\": \"p.OldName\"}\n", Files.readString(lang));

        runner.withArguments("Reset active project").build();
        assertEquals(newest, Files.readString(names));
        assertEquals("{\"NewName\": \"p.NewName\"}\n", Files.readString(lang));
    }

    @Test
    void aBlockThatIsOffKeepsItsNames() throws IOException {
        String newest = """
                package q;

                import p.NewName;

                class Blocks {
                    NewName now;
                    //? if <1.21 {
                    /*OldName before = new p.OldName();
                    *///?}
                    //? if >=1.21 {
                    NewName after = new p.NewName();
                    //?}
                }
                """;
        String oldest = """
                package q;

                import p.OldName;

                class Blocks {
                    OldName now;
                    //? if <1.21 {
                    OldName before = new p.OldName();
                    //?}
                    //? if >=1.21 {
                    /*NewName after = new p.NewName();
                    *///?}
                }
                """;
        String widener = """
                accessible class p/NewName
                #? if <1.21 {
                #accessible field p/OldName old Lp/OldName;
                #?}
                """;
        Path blocks = build.write("src/main/java/q/Blocks.java", newest);
        Path resource = build.write("src/main/resources/mod.accesswidener", widener);
        GradleRunner runner = build.stonecutterBuild("0.10", TREE, "26.3", BLOCK);

        runner.withArguments(GENERATE).build();
        assertEquals(oldest, build.read("versions/1.20.1/build/generated/stonecutter/main/java/q/Blocks.java"));
        assertEquals(newest, Files.readString(blocks));

        runner.withArguments("Set active project to 1.20.1").build();
        assertEquals(oldest, Files.readString(blocks));
        assertEquals("""
                accessible class p/OldName
                #? if <1.21 {
                accessible field p/OldName old Lp/OldName;
                #?}
                """, Files.readString(resource));

        runner.withArguments("Reset active project").build();
        assertEquals(newest, Files.readString(blocks));
        assertEquals(widener, Files.readString(resource));
    }

    @Test
    void aBlockThatWasOnInAnotherVersionComesBackInThatVersionsNames() throws IOException {
        String newest = """
                package q;

                class Span {
                    //? if <26 {
                    /*p.OldName before;
                    *///?}
                }
                """;
        Path span = build.write("src/main/java/q/Span.java", newest);
        GradleRunner runner = build.stonecutterBuild("0.10", """
                versions("1.20.1", "1.21.1", "26.3")
                vcsVersion = "26.3"
                """, "26.3", BLOCK);

        runner.withArguments("Set active project to 1.20.1").build();
        runner.withArguments("Reset active project").build();
        assertEquals(newest, Files.readString(span));

        runner.withArguments("Set active project to 1.21.1").build();
        assertEquals(newest.replace("/*p.OldName before;\n    *///?}", "p.NewName before;\n    //?}"),
                Files.readString(span));
        runner.withArguments("Reset active project").build();
        assertEquals(newest.replace("p.OldName", "p.NewName"), Files.readString(span));
    }

    // someone works on 1.20.1 for a while: what they write there, in its names, goes back to the newest ones
    @Test
    void codeWrittenOnAnOldVersionComesBackInTheNewestNames() throws IOException {
        build.write("src/main/java/q/Kept.java", "package q;\n\nclass Kept {\n}\n");
        GradleRunner runner = build.stonecutterBuild("0.10", TREE, "26.3", BLOCK);
        runner.withArguments("Set active project to 1.20.1").build();
        Path fix = build.write("src/main/java/q/Fix.java", """
                package q;

                import net.minecraft.client.gui.GuiGraphics;
                import net.minecraft.client.player.Input;
                import p.OldName;

                class Fix {
                    OldName name;
                    Input input;
                    GuiGraphics graphics;
                }
                """);

        runner.withArguments("Reset active project").build();
        assertEquals("""
                package q;

                import net.minecraft.client.gui.GuiGraphicsExtractor;
                import net.minecraft.client.player.ClientInput;
                import p.NewName;

                class Fix {
                    NewName name;
                    ClientInput input;
                    GuiGraphicsExtractor graphics;
                }
                """, Files.readString(fix));
    }

    @Test
    void everyVersionCompilesWithItsOwnNames() throws IOException {
        build.write("src/main/java/p/Names.java", """
                package p;

                class NewName {
                }

                class User {
                    NewName name;
                }
                """);
        build.stonecutterBuild("0.10", TREE, "26.3", BLOCK).withArguments(":1.20.1:compileJava", ":26.3:compileJava")
                .build();

        assertTrue(build.exists("versions/1.20.1/build/classes/java/main/p/OldName.class"));
        assertFalse(build.exists("versions/1.20.1/build/classes/java/main/p/NewName.class"));
        assertTrue(build.exists("versions/26.3/build/classes/java/main/p/NewName.class"));
    }

    @Test
    void theRenamesAreAnInputOfTheGenerateTask() throws IOException {
        build.write("src/main/java/p/Names.java", "package p;\n\nclass NewName {\n}\n");
        GradleRunner runner = build.stonecutterBuild("0.10", TREE, "26.3", BLOCK);
        assertEquals(TaskOutcome.SUCCESS, runner.withArguments(GENERATE).build().task(GENERATE).getOutcome());
        assertEquals(TaskOutcome.UP_TO_DATE, runner.withArguments(GENERATE).build().task(GENERATE).getOutcome());

        build.write("stonecutter.gradle", build.read("stonecutter.gradle").replace("p.OldName", "p.OlderName"));
        assertEquals(TaskOutcome.SUCCESS, runner.withArguments(GENERATE).build().task(GENERATE).getOutcome());
        assertEquals("package p;\n\nclass OlderName {\n}\n",
                build.read("versions/1.20.1/build/generated/stonecutter/main/java/p/Names.java"));
    }

    @Test
    void twoImportedClassesOfOneShortNameStopAndNameTheFile() throws IOException {
        build.write("src/main/java/q/Both.java", """
                package q;

                import p.NewName;
                import other.OldName;

                class Both {
                    NewName name;
                }
                """);
        String output = build.stonecutterBuild("0.10", TREE, "26.3", BLOCK).withArguments(GENERATE).buildAndFail()
                .getOutput().replace('\\', '/');

        // the file to fix is the source, not the copy Stonecutter generated from it
        assertTrue(output.contains("/src/main/java/q/Both.java: This source imports two classes that share a short name:"
                + " p.NewName (p.OldName before 1.21) and other.OldName."), output);
        assertFalse(output.contains("/generated/stonecutter/main/java/q/Both.java: This source"), output);
    }

    // both builds give Loom their access widener this way: a file of no source set, so no generate task writes it.
    // Stonecutter's own process knows no renames, so the build asks the plugin
    @Test
    void aFileOfNoSourceSetIsProcessedAndRenamedForItsVersion() throws IOException {
        build.write("extra/mod.accesswidener", """
                accessWidener\tv1\tofficial
                accessible class com/mojang/renderpearl/api/pipeline/PrimitiveTopology
                accessible class p/NewName
                #? if <1.21 {
                #accessible field p/OldName old Lp/OldName;
                #?} else {
                accessible field p/NewName now Lp/NewName;
                #?}
                """);
        GradleRunner runner = build.stonecutterBuild("0.10", TREE, "26.3", BLOCK);
        build.write("build.gradle", """
                plugins {
                    id "java"
                    id "me.phoenixra.multiversion"
                }
                def widener = multiversion.commonTools.processFile(rootProject.file("extra/mod.accesswidener"),
                        "build/mod.accesswidener")
                assert widener == file("build/mod.accesswidener")
                """);
        runner.withArguments("help").build();

        assertEquals("""
                accessWidener\tv1\tnamed
                accessible class com/mojang/blaze3d/vertex/VertexFormat$Mode
                accessible class p/OldName
                #? if <1.21 {
                accessible field p/OldName old Lp/OldName;
                #?} else {
                #accessible field p/NewName now Lp/NewName;
                #?}
                """, build.read("versions/1.20.1/build/mod.accesswidener"));
        assertEquals(build.read("extra/mod.accesswidener"), build.read("versions/26.3/build/mod.accesswidener"));
        // a second configuration gives the same files
        runner.withArguments("help").build();
        assertTrue(build.read("versions/1.20.1/build/mod.accesswidener").contains("accessible class p/OldName\n"));
    }

    @Test
    void aFileIsProcessedOnlyInAProjectOfAStonecutterVersion() throws IOException {
        build.write("mod.accesswidener", "accessWidener\tv1\tofficial\n");
        String output = build.javaProject("""
                multiversion.commonTools.processFile(file("mod.accesswidener"), "build/mod.accesswidener")
                """, "help").buildAndFail().getOutput();

        assertTrue(output.contains("processFile is for a project of a Stonecutter version"), output);
    }

    // the step after Stonecutter renames a text once, also when the task runs again over its own result
    @Test
    void aTextIsRenamedOnceInAGeneratedSource() throws IOException {
        build.write("src/main/resources/names.json", "{\"key\": \"marker\"}\n");
        String block = """
                multiversion {
                    stonecutterTools.renames {
                        text("1.21", "old marker", "marker")
                    }
                }
                """;
        GradleRunner runner = build.stonecutterBuild("0.10", TREE, "26.3", block);
        runner.withArguments(GENERATE).build();
        runner.withArguments(GENERATE, "--rerun-tasks").build();

        assertEquals("{\"key\": \"old marker\"}\n",
                build.read("versions/1.20.1/build/generated/stonecutter/main/resources/names.json"));
    }

    @Test
    void anOlderStonecutterStops() throws IOException {
        String output = build.stonecutterBuild("0.9.8", TREE, "26.3", BLOCK).withArguments("help").buildAndFail()
                .getOutput();

        assertTrue(output.contains("renames { } needs Stonecutter 0.10 or newer, and this build has 0.9.8."), output);
    }

    // code with an old name next to the new one would come back with the new one: the switch stops before it
    // copies anything. A note with the old name is no reason to stop
    @Test
    void aSwitchThatWouldChangeASourceOnTheWayBackStopsFirst() throws IOException {
        String text = """
                package q;

                import p.NewName;

                class Mixed {
                    // was OldName before 1.21
                    OldName before;
                    NewName name;
                }
                """;
        Path mixed = build.write("src/main/java/q/Mixed.java", text);
        GradleRunner runner = build.stonecutterBuild("0.10", TREE, "26.3", BLOCK);
        String output = runner.withArguments("Set active project to 1.20.1").buildAndFail().getOutput().replace('\\', '/');

        assertTrue(output.contains("Switch to Minecraft 1.20.1 stopped"), output);
        assertTrue(output.contains("/src/main/java/q/Mixed.java"), output);
        assertTrue(output.contains("line 7: OldName before;"), output);
        assertTrue(output.contains("would become: NewName before;"), output);
        assertFalse(output.contains("line 6:"), output);
        assertEquals(text, Files.readString(mixed));
        assertTrue(build.read("stonecutter.gradle").contains("stonecutter.active \"26.3\""));

        // with the note alone the same switch goes through, and the note is as it was
        build.write("src/main/java/q/Mixed.java", text.replace("    OldName before;\n", ""));
        runner.withArguments("Set active project to 1.20.1").build();
        assertTrue(Files.readString(mixed).contains("    // was OldName before 1.21\n    OldName name;\n"));
    }

    // no branch is switched when a source of another branch would not come back
    @Test
    void aSwitchStopsForEveryBranchWhenOneWouldChange() throws IOException {
        String sound = "package q;\n\nimport p.NewName;\n\nclass Sound {\n    NewName name;\n}\n";
        Path api = build.write("api/src/main/java/q/Sound.java", sound);
        build.write("core/src/main/java/r/Note.java",
                "package r;\n\nclass Note {\n    Object was = p.OldName.class;\n    Object now = p.NewName.class;\n}\n");
        build.write("api/build.gradle", "plugins {\n    id \"java\"\n}\n");
        build.write("core/build.gradle", "plugins {\n    id \"java\"\n}\n");
        GradleRunner runner = build.stonecutterBuild("0.10", """
                branch("api") { versions("1.20.1", "26.3") }
                branch("core") { versions("1.20.1", "26.3") }
                vcsVersion = "26.3"
                """, "26.3", BLOCK);

        String output = runner.withArguments("Set active project to 1.20.1").buildAndFail().getOutput();
        assertTrue(output.contains("would become: Object was = p.NewName.class;"), output);
        assertEquals(sound, Files.readString(api));

        // without the mixed names the same switch goes through, in both branches
        build.write("core/src/main/java/r/Note.java", "package r;\n\nclass Note {\n}\n");
        runner.withArguments("Set active project to 1.20.1").build();
        assertEquals(sound.replace("NewName", "OldName"), Files.readString(api));
    }

    // Visor's NeoForge branch has no 1.20.1: a branch without the version switched to keeps its sources, so on the
    // way back they are in other names than the rest. That is no reason to stop
    @Test
    void aBranchWithoutTheVersionSwitchedToDoesNotStopTheSwitchBack() throws IOException {
        String sound = "package q;\n\nimport p.NewName;\n\nclass Sound {\n    NewName name;\n}\n";
        Path core = build.write("core/src/main/java/q/Sound.java", sound);
        Path neo = build.write("neo/src/main/java/q/Sound.java", sound);
        build.write("core/build.gradle", "plugins {\n    id \"java\"\n}\n");
        build.write("neo/build.gradle", "plugins {\n    id \"java\"\n}\n");
        GradleRunner runner = build.stonecutterBuild("0.10", """
                branch("core") { versions("1.20.1", "26.3") }
                branch("neo") { versions("26.3") }
                vcsVersion = "26.3"
                """, "26.3", BLOCK);

        runner.withArguments("Set active project to 1.20.1").build();
        assertEquals(sound.replace("NewName", "OldName"), Files.readString(core));
        assertEquals(sound, Files.readString(neo));
        runner.withArguments("Reset active project").build();
        assertEquals(sound, Files.readString(core));
        assertEquals(sound, Files.readString(neo));
    }

    // the mod has a class of its own named as the renamed one was: the sources of its package can't use both by
    // their short names
    @Test
    void aClassOfTheSourcesOwnPackageWithThatShortNameStopsAndNamesTheFile() throws IOException {
        build.write("src/main/java/q/OldName.java", "package q;\n\nclass OldName {\n}\n");
        build.write("src/main/java/q/Both.java", """
                package q;

                import p.NewName;

                class Both {
                    OldName mine;
                    NewName theirs;
                }
                """);
        String output = build.stonecutterBuild("0.10", TREE, "26.3", BLOCK).withArguments(GENERATE).buildAndFail()
                .getOutput().replace('\\', '/');

        assertTrue(output.contains("/src/main/java/q/Both.java: This source uses two classes that share a short name:"
                + " p.NewName (p.OldName before 1.21) and q.OldName, a class of its own package."), output);
    }

    // of two names that start at one place the longer is taken, whatever the order the build declares them in
    @Test
    void aNestedClassDeclaredAfterItsOuterClassIsStillFoundFirst() throws IOException {
        Path names = build.write("src/main/resources/names.txt", "p.Thing p.Thing.Piece Lp/Thing$Piece;\n");
        GradleRunner runner = build.stonecutterBuild("0.10", TREE, "26.3", """
                multiversion {
                    stonecutterTools.renames {
                        includeBuiltIn = false
                        clazz("1.21", "o.Thing", "p.Thing")
                        clazz("1.21", 'o.Thing$Part', 'p.Thing$Piece')
                    }
                }
                """);

        runner.withArguments("Set active project to 1.20.1").build();
        assertEquals("o.Thing o.Thing.Part Lo/Thing$Part;\n", Files.readString(names));
        runner.withArguments("Reset active project").build();
        assertEquals("p.Thing p.Thing.Piece Lp/Thing$Piece;\n", Files.readString(names));
    }

    @Test
    void aNestedClassWrittenWithADotGetsAWarning() throws IOException {
        String output = build.stonecutterBuild("0.10", TREE, "26.3", """
                multiversion {
                    stonecutterTools.renames {
                        clazz("1.21", "a.Outer.Mode", "b.Topology")
                    }
                }
                """).withArguments("help").build().getOutput();

        assertTrue(output.contains("clazz(\"1.21\", \"a.Outer.Mode\", \"b.Topology\"): a.Outer.Mode reads as the class"
                + " Mode in the package a.Outer. If Mode is nested in the class Outer, write a.Outer$Mode"), output);
    }

    @Test
    void aRenameTheBlockCanNotTakeStopsWhereItIsDeclared() throws IOException {
        String output = build.stonecutterBuild("0.10", TREE, "26.3", """
                multiversion {
                    stonecutterTools.renames {
                        text("1.21", "gone", "")
                    }
                }
                """).withArguments("help").buildAndFail().getOutput();

        assertTrue(output.contains("text(\"1.21\", \"gone\", \"\"): a rename needs both names."), output);
    }

    @Test
    void aVersionOfTheBuildThatIsNoReleaseStopsWithItsName() throws IOException {
        String output = build.stonecutterBuild("0.10", """
                versions("1.20.1", "1.21.2-pre1", "26.3")
                vcsVersion = "26.3"
                """, "26.3", BLOCK).withArguments("help").buildAndFail().getOutput();

        assertTrue(output.contains("\"1.21.2-pre1\" is not a release version of Minecraft."), output);
    }

    @Test
    void theBlockBelongsInStonecutterGradle() throws IOException {
        build.write("build.gradle", """
                plugins {
                    id "me.phoenixra.multiversion"
                }
                multiversion {
                    stonecutterTools.renames {
                    }
                }
                """);
        BuildResult result = build.runner("help").buildAndFail();
        assertTrue(result.getOutput().contains("renames { } goes in stonecutter.gradle"), result.getOutput());
    }
}
