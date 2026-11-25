package me.phoenixra.multiversion.gradle.stonecutter.tools;

import me.phoenixra.multiversion.gradle.TestBuild;
import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.GradleRunner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BuildTasksBlockTest {
    // api on three versions, fabric on one: fabric's own task stands for Visor's buildAndCollect
    private static final String TREE = """
            branch("api") { versions("1.20.1", "1.21.3", "1.21.10") }
            branch("fabric") { versions("1.21.3") }
            vcsVersion = "1.21.10"
            """;

    @RegisterExtension
    final TestBuild build = new TestBuild();

    @BeforeEach
    void writeBranches() throws IOException {
        build.write("api/build.gradle", """
                plugins {
                    id "java"
                }
                """);
        build.write("fabric/build.gradle", """
                plugins {
                    id "java"
                }
                tasks.register("buildAndCollect")
                """);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0.9.8", "0.10"})
    void everyVersionGetsATaskInTheGroup(String stonecutter) throws IOException {
        String output = stonecutterBuild(stonecutter, "buildTasks { }")
                .withArguments("tasks", "--group", "build-multiversion").build().getOutput();
        for (String version : new String[]{"1.20.1", "1.21.3", "1.21.10"}) {
            assertTrue(output.contains(version + " - Builds every branch for Minecraft " + version), output);
        }
        assertTrue(output.contains("buildAll - Builds every branch for every Minecraft version"), output);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0.9.8", "0.10"})
    void eachNodeRunsItsBranchsTask(String stonecutter) throws IOException {
        String output = stonecutterBuild(stonecutter, """
                buildTasks {
                    defaultTask = "check"
                    branchTask("fabric", "buildAndCollect")
                }
                """).withArguments("1.21.3", "--dry-run").build().getOutput();
        assertTrue(output.contains(":api:1.21.3:check SKIPPED"), output);
        assertTrue(output.contains(":fabric:1.21.3:buildAndCollect SKIPPED"), output);
        assertFalse(output.contains(":api:1.20.1:"), output);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0.9.8", "0.10"})
    void buildAllRunsBuildInEveryNode(String stonecutter) throws IOException {
        String output = stonecutterBuild(stonecutter, "buildTasks { }")
                .withArguments("buildAll", "--dry-run").build().getOutput();
        for (String node : new String[]{":api:1.20.1", ":api:1.21.3", ":api:1.21.10", ":fabric:1.21.3"}) {
            assertTrue(output.contains(node + ":build SKIPPED"), output);
        }
    }

    @Test
    void aBranchTheTreeLacksStopsTheBuild() throws IOException {
        BuildResult result = stonecutterBuild("0.10", """
                buildTasks {
                    branchTask("forge", "check")
                }
                """).withArguments("1.20.1", "--dry-run").buildAndFail();
        assertTrue(result.getOutput().contains("Stonecutter's tree has no branch forge. It has api, fabric."),
                result.getOutput());
    }

    @Test
    void theBlockBelongsInStonecutterGradle() throws IOException {
        build.write("build.gradle", """
                plugins {
                    id "me.phoenixra.multiversion"
                }
                multiversion {
                    stonecutterTools.buildTasks {
                    }
                }
                """);
        BuildResult result = build.runner("help").buildAndFail();
        assertTrue(result.getOutput().contains("buildTasks { } goes in stonecutter.gradle"), result.getOutput());
    }

    private GradleRunner stonecutterBuild(String stonecutter, String block) throws IOException {
        return build.stonecutterBuild(stonecutter, TREE, "1.21.10", "multiversion {\n    stonecutterTools." + block + "}\n");
    }
}
