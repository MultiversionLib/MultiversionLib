package me.phoenixra.multiversion.gradle.common.tools;

import me.phoenixra.multiversion.gradle.common.framework.version.VersionRange;
import me.phoenixra.multiversion.gradle.common.tools.RangeFilesTool.Copy;
import org.gradle.api.GradleException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RangeFilesToolTest {
    private static final Copy NEW = new Copy("java", "p/C.java", VersionRange.parse("1.21.5+"), false);
    private static final Copy OLD = new Copy("multiversion/1.20.1", "p/C.java", VersionRange.parse("1.20.1-1.21.1"),
            true);

    @Test
    void theFirstLineDeclaresTheRangeAsStonecutterReadsIt() {
        assertEquals(VersionRange.parse("1.20.1-1.21.1"), RangeFilesTool.rangeIn("//? if >=1.20.1 <=1.21.1 {"));
        assertEquals(VersionRange.parse("1.21.5+"), RangeFilesTool.rangeIn("//? if >=1.21.5 {"));
        assertEquals(VersionRange.parse("26.2"), RangeFilesTool.rangeIn("//? if =26.2 {"));
        for (String other : List.of("package p;", "//? if fabric {", "//? if <1.21 {", "//? if <=1.21.1 {",
                "//? if >=1.20.1 <=1.21.1", "//? if >=1.20.1 >=1.21 {", "//? if =26.2 >=1.21 {",
                "// #!MC-VERSION:: 1.20.1-1.21.1")) {
            assertNull(RangeFilesTool.rangeIn(other), other);
        }
    }

    @Test
    void aRangeThatEndsBeforeItStartsStops(@TempDir Path dir) throws IOException {
        Path copy = write(dir, "C.java", "//? if >=1.21.1 <=1.20.1 {\npackage p;\n//?}\n");
        GradleException stop = assertThrows(GradleException.class, () -> RangeFilesTool.rangeOf(copy));
        assertTrue(stop.getMessage().contains("C.java: 1.21.1-1.20.1 is not a version range"), stop.getMessage());
    }

    @Test
    void theCopiesAreTheFilesOfJavaWithARangeAndEveryFileOfMultiversion(@TempDir Path dir) throws IOException {
        write(dir, "java/p/A.java", "package p;\n");
        write(dir, "java/p/C.java", "//? if >=1.21.5 {\npackage p;\n//?}\n");
        write(dir, "multiversion/1.20.1/p/C.java", "//? if >=1.20.1 <=1.21.1 {\n/*package p;\n*///?}\n");
        assertEquals(List.of(OLD, NEW), RangeFilesTool.copiesIn(dir.toFile()));
        write(dir, "multiversion/1.20.1/p/D.java", "package p;\n");
        GradleException stop = assertThrows(GradleException.class, () -> RangeFilesTool.copiesIn(dir.toFile()));
        assertTrue(stop.getMessage().contains("D.java: a file of multiversion is a copy, and starts with its range"),
                stop.getMessage());
    }

    @Test
    void aCopyIsOneBlockFromItsFirstLineToItsLast(@TempDir Path dir) throws IOException {
        Path nested = write(dir, "a/C.java", """
                //? if >=1.21.5 {
                class C {
                    //? if >=26 {
                    int now;
                    //?} else {
                    /*int before;
                    *///?}
                }
                //?}
                """);
        assertFalse(RangeFilesTool.isCommented(nested));
        for (String text : List.of(
                "//? if >=1.21.5 {\nclass C {\n}\n//?}\nclass D {\n}\n",
                "//? if >=1.21.5 {\nclass C {\n}\n//?} else {\n/*class C {\n}\n*///?}\n",
                "//? if >=1.21.5 {\nclass C {\n}\n")) {
            Path copy = write(dir, "b/C.java", text);
            GradleException stop = assertThrows(GradleException.class, () -> RangeFilesTool.isCommented(copy), text);
            assertTrue(stop.getMessage().contains("C.java: a copy "), stop.getMessage());
        }
    }

    @Test
    void theFoldersAreTheFoldersOfMultiversion(@TempDir Path dir) throws IOException {
        assertEquals(List.of(), RangeFilesTool.foldersIn(dir.toFile()));
        write(dir, "multiversion/1.21.5/p/C.java", "//? if >=1.21.5 {\npackage p;\n//?}\n");
        write(dir, "multiversion/1.20.1/p/C.java", "//? if >=1.20.1 <=1.21.1 {\npackage p;\n//?}\n");
        write(dir, "multiversion/notes.txt", "not a folder");
        assertEquals(List.of("1.20.1", "1.21.5"), RangeFilesTool.foldersIn(dir.toFile()));
    }

    @Test
    void aCopyInAFolderTheBuildDidNotSetUpIsAProblem() {
        assertEquals(List.of(), RangeFilesTool.lateFolders(List.of(OLD, NEW), List.of("1.20.1")));
        assertEquals(List.of("multiversion/1.20.1 appeared after the build set up its source directories, so its"
                        + " copies would be left out. Run the build again."),
                RangeFilesTool.lateFolders(List.of(OLD, NEW), List.of("1.21.5")));
    }

    @Test
    void aVersionCompilesOneCopyOfAClass() {
        assertEquals(List.of(), RangeFilesTool.problems(List.of(OLD, NEW), "1.20.6", null));
        Copy wide = new Copy("multiversion/1.20.1", "p/C.java", VersionRange.parse("1.20.1-26.3"), true);
        assertEquals(List.of("Minecraft 1.21.5 would compile two copies: multiversion/1.20.1/p/C.java (1.20.1-26.3)"
                        + " and java/p/C.java (1.21.5+)."),
                RangeFilesTool.problems(List.of(wide, NEW), "1.21.5", null));
    }

    @Test
    void aRangeWithAVersionTheBuildLacksIsAProblem() {
        Copy copy = new Copy("java", "p/C.java", VersionRange.parse("1.21.9+"), false);
        assertEquals(List.of("java/p/C.java (1.21.9+): the build has no Minecraft 1.21.9."
                        + " Its versions are 1.21.5, 26.3."),
                RangeFilesTool.problems(List.of(copy), "26.3", List.of("1.21.5", "26.3")));
    }

    // under Stonecutter the active version's copy is code, and every other copy a comment
    @Test
    void theActiveFormHasTheVersionsCopyAsCodeAndTheOthersCommented() {
        assertEquals(List.of(), RangeFilesTool.wrongForms(List.of(OLD, NEW), "26.3"));
        assertEquals(List.of("multiversion/1.20.1/p/C.java (1.20.1-1.21.1) is for Minecraft 1.20.6 but commented out.",
                        "java/p/C.java (1.21.5+) is outside Minecraft 1.20.6 but not commented out."),
                RangeFilesTool.wrongForms(List.of(OLD, NEW), "1.20.6"));
    }

    @Test
    void theListNamesTheCopiesAVersionCompiles() {
        assertEquals("""
                Minecraft 1.20.6 compiles 1 of the 2 range files:
                  multiversion/1.20.1/p/C.java (1.20.1-1.21.1)""",
                RangeFilesTool.describe(List.of(OLD, NEW), "1.20.6"));
    }

    private static Path write(Path dir, String path, String text) throws IOException {
        Path file = dir.resolve(path);
        Files.createDirectories(file.getParent());
        return Files.writeString(file, text);
    }
}
