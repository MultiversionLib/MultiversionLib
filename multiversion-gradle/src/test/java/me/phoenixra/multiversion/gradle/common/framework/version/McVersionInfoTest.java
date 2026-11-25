package me.phoenixra.multiversion.gradle.common.framework.version;

import org.gradle.api.GradleException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class McVersionInfoTest {

    @Test
    void comparesVersionsPartByPart() {
        assertTrue(McVersionInfo.compare("1.21.10", "1.21.9") > 0);
        assertTrue(McVersionInfo.compare("26.1", "1.21.11") > 0);
        assertEquals(0, McVersionInfo.compare("1.21", "1.21.0"));
    }

    // a snapshot or a pre-release has no place among the releases: every tool that compares versions says so
    @Test
    void whatIsNoReleaseStopsWithItsName() {
        for (String version : new String[]{"1.21.2-pre1", "25w14a", "1.21.x", "soon", ""}) {
            GradleException failure = assertThrows(GradleException.class, () -> McVersionInfo.compare("26.3", version),
                    version);
            assertTrue(failure.getMessage().startsWith("\"" + version + "\" is not a release version of Minecraft."),
                    failure.getMessage());
        }
        assertTrue(assertThrows(GradleException.class, () -> McVersionInfo.compare("1.21.2-pre1", "26.3")).getMessage()
                .startsWith("\"1.21.2-pre1\" is not a release version"));
    }

    // Minecraft runs on Java 17 up to 1.20.4, on 21 from 1.20.5 and on 25 from 26.1
    @Test
    void everyKnownVersionHasItsJava() {
        for (McVersionInfo minecraft : McVersionInfo.known()) {
            String version = minecraft.version();
            int java = McVersionInfo.compare(version, "1.20.5") < 0 ? 17 : McVersionInfo.compare(version, "26.1") < 0 ? 21 : 25;
            assertEquals(java, minecraft.javaVersion(), version);
        }
    }

    @Test
    void findsOnlyTheVersionsItKnows() {
        assertEquals(McVersionInfo.getOrThrow("1.21.1"), McVersionInfo.getOrNull("1.21.1"));
        assertNull(McVersionInfo.getOrNull("27.1"));
    }
}
