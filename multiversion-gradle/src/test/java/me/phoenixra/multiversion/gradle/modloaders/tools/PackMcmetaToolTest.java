package me.phoenixra.multiversion.gradle.modloaders.tools;

import me.phoenixra.multiversion.gradle.common.framework.version.McVersionInfo;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PackMcmetaToolTest {

    @Test
    void writesTheExpectedJsonForEveryKnownVersion() throws IOException {
        StringBuilder actual = new StringBuilder();
        for (McVersionInfo minecraft : McVersionInfo.known()) {
            actual.append("== ").append(minecraft.version()).append('\n')
                    .append(PackMcmetaTool.buildJson(minecraft.resourcePackFormat(), minecraft.dataPackFormat(), "Probe mod"));
        }
        assertEquals(expected(), actual.toString());
    }

    @Test
    void escapesTheDescription() {
        String json = PackMcmetaTool.buildJson(75, 94,
                "quote \" backslash \\ line\nbreak\ttab \u0001 emoji \uD83D\uDE00");
        assertTrue(json.contains(
                "\"description\": \"quote \\\" backslash \\\\ line\\nbreak\\ttab \\u0001 emoji \uD83D\uDE00\""), json);
    }

    private static String expected() throws IOException {
        try (InputStream in = PackMcmetaToolTest.class.getResourceAsStream("/test/pack-mcmeta.txt")) {
            // Windows line endings fix
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
        }
    }
}