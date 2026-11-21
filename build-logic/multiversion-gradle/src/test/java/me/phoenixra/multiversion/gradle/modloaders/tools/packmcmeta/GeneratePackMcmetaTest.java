package me.phoenixra.multiversion.gradle.modloaders.tools.packmcmeta;

import me.phoenixra.multiversion.gradle.McVersionInfo;
import me.phoenixra.multiversion.gradle.modloaders.tools.packmcmeta.GeneratePackMcmeta;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GeneratePackMcmetaTest {

    @Test
    void writesTheExpectedJsonForEveryKnownVersion() throws IOException {
        StringBuilder actual = new StringBuilder();
        for (McVersionInfo minecraft : McVersionInfo.known()) {
            actual.append("== ").append(minecraft.version()).append('\n')
                    .append(GeneratePackMcmeta.buildJson(minecraft, "Probe mod"));
        }
        assertEquals(expected(), actual.toString());
    }

    @Test
    void escapesTheDescription() {
        String json = GeneratePackMcmeta.buildJson(McVersionInfo.of("1.21.11"),
                "quote \" backslash \\ line\nbreak\ttab \u0001 emoji \uD83D\uDE00");
        assertTrue(json.contains(
                "\"description\": \"quote \\\" backslash \\\\ line\\nbreak\\ttab \\u0001 emoji \uD83D\uDE00\""), json);
    }

    private static String expected() throws IOException {
        try (InputStream in = GeneratePackMcmetaTest.class.getResourceAsStream("/test/pack-mcmeta.txt")) {
            // Windows line endings fix
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
        }
    }
}