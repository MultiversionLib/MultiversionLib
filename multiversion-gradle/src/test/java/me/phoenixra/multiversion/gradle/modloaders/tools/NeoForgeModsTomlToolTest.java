package me.phoenixra.multiversion.gradle.modloaders.tools;

import org.gradle.api.GradleException;
import org.junit.jupiter.api.Test;

import static me.phoenixra.multiversion.gradle.modloaders.tools.NeoForgeModsTomlTool.fileNameIn;
import static me.phoenixra.multiversion.gradle.modloaders.tools.NeoForgeModsTomlTool.lineIn;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class NeoForgeModsTomlToolTest {

    @Test
    void theFileIsModsTomlBefore1_20_5() {
        assertEquals("mods.toml", fileNameIn("1.20.4"));
        assertEquals("neoforge.mods.toml", fileNameIn("1.20.6"));
    }

    @Test
    void aDependencysTypeIsMandatoryBefore1_20_4() {
        assertEquals("mandatory = true", lineIn("type = \"required\"", "1.20.2"));
        assertEquals("  mandatory = false # later", lineIn("  type='optional' # later", "1.20.2"));
        assertEquals("type = \"required\"", lineIn("type = \"required\"", "1.20.4"));
        assertEquals("modId = \"neoforge\"", lineIn("modId = \"neoforge\"", "1.20.2"));
    }

    @Test
    void mandatoryInTheSourcesStopsTheBuild() {
        assertThrows(GradleException.class, () -> lineIn("mandatory = true", "26.3"));
    }

    @Test
    void aTypeOlderVersionsLackStopsTheBuild() {
        assertThrows(GradleException.class, () -> lineIn("type = \"incompatible\"", "1.20.2"));
        assertEquals("type = \"incompatible\"", lineIn("type = \"incompatible\"", "1.20.4"));
    }
}