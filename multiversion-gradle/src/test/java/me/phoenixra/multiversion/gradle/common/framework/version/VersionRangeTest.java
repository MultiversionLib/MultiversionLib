package me.phoenixra.multiversion.gradle.common.framework.version;

import org.gradle.api.GradleException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VersionRangeTest {
    @Test
    void bothEndsAreInside() {
        VersionRange range = VersionRange.parse("1.20.1-1.21.1");
        for (String inside : new String[]{"1.20.1", "1.20.6", "1.21", "1.21.1"}) {
            assertTrue(range.contains(inside), inside);
        }
        for (String outside : new String[]{"1.20", "1.21.3", "26.3"}) {
            assertFalse(range.contains(outside), outside);
        }
    }

    @Test
    void anOpenRangeHasNoEnd() {
        VersionRange range = VersionRange.parse("1.21.5+");
        assertTrue(range.contains("1.21.5"));
        assertTrue(range.contains("26.3"));
        assertFalse(range.contains("1.21.4"));
    }

    @Test
    void oneVersionIsARangeOfItsOwn() {
        VersionRange range = VersionRange.parse("26.2");
        assertTrue(range.contains("26.2"));
        assertFalse(range.contains("26.1.2"));
        assertFalse(range.contains("26.3"));
    }

    @Test
    void versionsCompareByNumberNotAsText() {
        assertTrue(VersionRange.parse("1.21.3-1.21.10").contains("1.21.8"));
        assertFalse(VersionRange.parse("1.21.10+").contains("1.21.3"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"1.20.1-1.21.1", "1.21.5+", "26.2"})
    void aRangeWritesItselfAsItWasNamed(String name) {
        assertEquals(name, VersionRange.parse(name).toString());
    }

    @Test
    void theBoundsAreTheVersionsARangeNames() {
        assertEquals(List.of("1.20.1", "1.21.1"), VersionRange.parse("1.20.1-1.21.1").bounds());
        assertEquals(List.of("1.21.5"), VersionRange.parse("1.21.5+").bounds());
        assertEquals(List.of("26.2"), VersionRange.parse("26.2").bounds());
    }

    @ParameterizedTest
    @ValueSource(strings = {"latest", "26", "1.20.1-", "1.21.5++", "+1.21.5", "1.20.1-1.21.1-26.3", "1.20.1 - 1.21.1"})
    void aNameThatIsNoRangeStops(String name) {
        GradleException stop = assertThrows(GradleException.class, () -> VersionRange.parse(name));
        assertTrue(stop.getMessage().startsWith(name + " is not a version range."), stop.getMessage());
    }

    @Test
    void aRangeThatEndsBeforeItStartsStops() {
        GradleException stop = assertThrows(GradleException.class, () -> VersionRange.parse("1.21.1-1.20.1"));
        assertEquals("1.21.1-1.20.1 is not a version range: 1.20.1 is before 1.21.1.", stop.getMessage());
    }
}
