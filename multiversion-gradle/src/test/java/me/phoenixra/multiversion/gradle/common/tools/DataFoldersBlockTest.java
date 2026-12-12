package me.phoenixra.multiversion.gradle.common.tools;

import me.phoenixra.multiversion.gradle.TestBuild;
import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.GradleRunner;
import org.gradle.testkit.runner.TaskOutcome;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DataFoldersBlockTest {
    private static final String OWN_FOLDER = """
            multiversion {
                minecraftVersion = "1.20.6"
                commonTools.dataFolders {
                    folder("1.21", "things", "thing")
                }
            }
            """;

    @RegisterExtension
    final TestBuild build = new TestBuild();

    @BeforeEach
    void writeData() throws IOException {
        build.write("src/main/resources/data/test/recipe/a.json", "{}");
        build.write("src/main/resources/data/test/tags/item/b.json", "{}");
        build.write("src/main/resources/data/test/thing/c.json", "{}");
    }

    @ParameterizedTest
    @CsvSource({
            "1.20.6, recipes, tags/items, recipe",
            "1.21.1, recipe, tags/item, recipes"
    })
    void theBlockWritesTheVersionsFolders(String version, String recipes, String itemTags, String notRecipes)
            throws IOException {
        build.javaProject("""
                multiversion {
                    minecraftVersion = "%s"
                    commonTools.dataFolders { }
                }
                """.formatted(version), "processResources").build();
        assertTrue(build.exists("build/resources/main/data/test/" + recipes + "/a.json"));
        assertTrue(build.exists("build/resources/main/data/test/" + itemTags + "/b.json"));
        assertFalse(build.exists("build/resources/main/data/test/" + notRecipes + "/a.json"));
    }

    @Test
    void withoutTheBlockTheFoldersStayAsWritten() throws IOException {
        build.javaProject("multiversion.minecraftVersion = \"1.20.6\"\n", "processResources").build();
        assertTrue(build.exists("build/resources/main/data/test/recipe/a.json"));
        assertFalse(build.exists("build/resources/main/data/test/recipes/a.json"));
    }

    @Test
    void anOldNameInTheSourcesStopsTheBuild() throws IOException {
        build.write("src/main/resources/data/test/recipes/c.json", "{}");
        BuildResult result = build.javaProject("""
                multiversion {
                    minecraftVersion = "26.3"
                    commonTools.dataFolders { }
                }
                """, "processResources").buildAndFail();
        assertTrue(result.getOutput().contains("name the folder recipe,"), result.getOutput());
    }

    @Test
    void theBuildsOwnFolderJoinsMinecrafts() throws IOException {
        build.javaProject(OWN_FOLDER, "processResources").build();
        assertTrue(build.exists("build/resources/main/data/test/things/c.json"));
        assertTrue(build.exists("build/resources/main/data/test/recipes/a.json"));
    }

    @Test
    void withoutTheBuiltInOnlyTheBuildsOwnFolderMoves() throws IOException {
        build.javaProject(OWN_FOLDER.replace("folder(", "includeBuiltIn = false\n        folder("),
                "processResources").build();
        assertTrue(build.exists("build/resources/main/data/test/things/c.json"));
        assertTrue(build.exists("build/resources/main/data/test/recipe/a.json"));
        assertFalse(build.exists("build/resources/main/data/test/recipes/a.json"));
    }

    // a script that makes the copy task before the block: the folders are read when the task runs
    @Test
    void aFolderDeclaredAfterTheTaskWasMadeStillCounts() throws IOException {
        build.javaProject("tasks.processResources { }\n" + OWN_FOLDER, "processResources").build();
        assertTrue(build.exists("build/resources/main/data/test/things/c.json"));
    }

    @Test
    void theFoldersAreAnInputOfTheCopy() throws IOException {
        GradleRunner runner = build.javaProject(OWN_FOLDER.replace("folder(\"1.21\", \"things\", \"thing\")", ""),
                "processResources");
        assertEquals(TaskOutcome.SUCCESS, runner.build().task(":processResources").getOutcome());
        assertEquals(TaskOutcome.UP_TO_DATE, runner.build().task(":processResources").getOutcome());

        build.javaProject(OWN_FOLDER);
        assertEquals(TaskOutcome.SUCCESS, runner.build().task(":processResources").getOutcome());
        assertTrue(build.exists("build/resources/main/data/test/things/c.json"));
    }

    // the list is made when the cache is stored, and comes back with it
    @Test
    void theConfigurationCacheKeepsTheFolders() throws IOException {
        GradleRunner runner = build.javaProject(OWN_FOLDER, "processResources", "--configuration-cache");
        runner.build();
        build.write("src/main/resources/data/test/thing/d.json", "{}");
        BuildResult reused = runner.build();

        assertTrue(reused.getOutput().contains("Reusing configuration cache"), reused.getOutput());
        assertTrue(build.exists("build/resources/main/data/test/things/d.json"));
        assertTrue(build.exists("build/resources/main/data/test/recipes/a.json"));
    }

    @Test
    void aFolderTheBlockCanNotTakeStopsWhereItIsDeclared() throws IOException {
        String output = build.javaProject(OWN_FOLDER.replace("\"things\"", "\"/things\""), "help").buildAndFail()
                .getOutput();
        assertTrue(output.contains("folder(\"1.21\", \"/things\", \"thing\"): write a folder as its path"), output);
    }
}
