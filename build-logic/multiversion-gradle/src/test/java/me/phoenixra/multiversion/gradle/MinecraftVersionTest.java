package me.phoenixra.multiversion.gradle;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MinecraftVersionTest {

    @Test
    void comparesVersionsPartByPart() {
        assertTrue(McVersionInfo.compare("1.21.10", "1.21.9") > 0);
        assertTrue(McVersionInfo.compare("26.1", "1.21.11") > 0);
        assertEquals(0, McVersionInfo.compare("1.21", "1.21.0"));
    }
}