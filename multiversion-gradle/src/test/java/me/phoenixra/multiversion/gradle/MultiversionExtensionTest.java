package me.phoenixra.multiversion.gradle;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertTrue;

class MultiversionExtensionTest {
    // the facts of the project's version, of a version the plugin doesn't know, and of one the file doesn't have
    private static final String SCRIPT = """
            multiversion.minecraftVersion = "1.21.3"
            def info = multiversion.minecraftInfo
            println "facts ${info.javaVersion} ${info.resourcePackFormat} ${info.dataPackFormat} ${info.obfuscated}"
            """;

    @RegisterExtension
    final TestBuild build = new TestBuild();

    @Test
    void aRecordsFactsReachMinecraftInfo() throws IOException {
        build.properties("""
                ["1.21.3"]
                loaders = ["fabric"]
                resource_pack_format = 43

                ["27.1"]
                loaders = ["fabric"]
                java_version = 25
                resource_pack_format = 101
                data_pack_format = 125
                obfuscated = false
                """);
        String output = build.javaProject(SCRIPT + """
                println "others ${multiversion.getMinecraftInfoOf("27.1").dataPackFormat} ${multiversion.getMinecraftInfoOf("1.20.1").resourcePackFormat}"
                """, "help").build().getOutput();
        assertTrue(output.contains("facts 21 43 57 true"), output);
        assertTrue(output.contains("others 125 15"), output);
    }

    @Test
    void withoutTheSettingsPluginTheFactsAreThePlugins() throws IOException {
        String output = build.javaProject(SCRIPT, "help").build().getOutput();
        assertTrue(output.contains("facts 21 42 57 true"), output);
    }
}
