package me.phoenixra.multiversion.gradle.common.tools;

import me.phoenixra.multiversion.gradle.TestBuild;
import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.GradleRunner;
import org.gradle.testkit.runner.TaskOutcome;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RecipeFormsBlockTest {
    private static final String RECIPE = """
            {
                "type": "minecraft:crafting_shaped",
                "pattern": ["S", "S"],
                "key": {"S": "minecraft:stick"},
                "result": {"id": "test:a", "count": 1}
            }
            """;
    private static final String UNLOCK = """
            {
                "parent": "minecraft:recipes/root",
                "criteria": {"has_the_recipe": {"trigger": "minecraft:recipe_unlocked",
                                                "conditions": {"recipes": "test:a"}}},
                "rewards": {"recipes": ["test:a"]}
            }
            """;

    @RegisterExtension
    final TestBuild build = new TestBuild();

    @BeforeEach
    void writeData() throws IOException {
        build.write("src/main/resources/data/test/recipe/a.json", RECIPE);
        build.write("src/main/resources/data/test/advancement/recipes/a.json", UNLOCK);
    }

    private static String block(String version) {
        return """
                multiversion {
                    minecraftVersion = "%s"
                    commonTools.dataFolders { }
                    commonTools.recipeForms { }
                }
                """.formatted(version);
    }

    @Test
    void theBlockWritesTheVersionsForms() throws IOException {
        build.javaProject(block("1.20.1"), "processResources").build();
        String recipe = build.read("build/resources/main/data/test/recipes/a.json");
        assertTrue(recipe.contains("\"S\": {\n            \"item\": \"minecraft:stick\"\n        }"), recipe);
        assertTrue(recipe.contains("\"item\": \"test:a\""), recipe);
        String unlock = build.read("build/resources/main/data/test/advancements/recipes/a.json");
        assertTrue(unlock.contains("\"recipe\": \"test:a\""), unlock);
    }

    @Test
    void theNewestVersionReadsTheFilesAsWritten() throws IOException {
        build.javaProject(block("26.3"), "processResources").build();
        assertEquals(RECIPE, build.read("build/resources/main/data/test/recipe/a.json"));
        assertEquals(UNLOCK, build.read("build/resources/main/data/test/advancement/recipes/a.json"));
    }

    @Test
    void withoutTheBlockTheFormsStayAsWritten() throws IOException {
        build.javaProject(block("1.20.1").replace("commonTools.recipeForms { }", ""), "processResources").build();
        assertEquals(RECIPE, build.read("build/resources/main/data/test/recipes/a.json"));
    }

    @Test
    void anOldFormInTheSourcesStopsTheBuild() throws IOException {
        build.write("src/main/resources/data/test/recipe/a.json", RECIPE.replace("\"id\"", "\"item\""));
        BuildResult result = build.javaProject(block("26.3"), "processResources").buildAndFail();
        assertTrue(result.getOutput().contains("data/test/recipe/a.json: write the result's item as \"id\", as"
                + " Minecraft 1.20.5 does."), result.getOutput());
    }

    @Test
    void theFormsAreAnInputOfTheCopy() throws IOException {
        GradleRunner runner = build.javaProject(block("1.21.1").replace("commonTools.dataFolders { }", ""),
                "processResources");
        assertEquals(TaskOutcome.SUCCESS, runner.build().task(":processResources").getOutcome());
        assertEquals(TaskOutcome.UP_TO_DATE, runner.build().task(":processResources").getOutcome());

        build.javaProject(block("1.21.3").replace("commonTools.dataFolders { }", ""));
        assertEquals(TaskOutcome.SUCCESS, runner.build().task(":processResources").getOutcome());
        assertEquals(RECIPE, build.read("build/resources/main/data/test/recipe/a.json"));
    }

    // the filter takes its path and version through Gradle's map of properties, which the cache keeps
    @Test
    void theConfigurationCacheKeepsTheForms() throws IOException {
        GradleRunner runner = build.javaProject(block("1.20.1"), "processResources", "--configuration-cache");
        runner.build();
        build.write("src/main/resources/data/test/recipe/b.json", RECIPE);
        BuildResult reused = runner.build();

        assertTrue(reused.getOutput().contains("Reusing configuration cache"), reused.getOutput());
        String recipe = build.read("build/resources/main/data/test/recipes/b.json");
        assertTrue(recipe.contains("\"item\": \"test:a\""), recipe);
    }
}
