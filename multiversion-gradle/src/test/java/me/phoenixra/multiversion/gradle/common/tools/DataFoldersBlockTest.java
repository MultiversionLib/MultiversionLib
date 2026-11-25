package me.phoenixra.multiversion.gradle.common.tools;

import me.phoenixra.multiversion.gradle.TestBuild;
import org.gradle.testkit.runner.BuildResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DataFoldersBlockTest {
    @RegisterExtension
    final TestBuild build = new TestBuild();

    @BeforeEach
    void writeData() throws IOException {
        build.write("src/main/resources/data/test/recipe/a.json", "{}");
        build.write("src/main/resources/data/test/tags/item/b.json", "{}");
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
}
