package me.phoenixra.multiversion.gradle.common.tools;

import me.phoenixra.multiversion.gradle.common.framework.version.VersionRange;
import me.phoenixra.multiversion.gradle.common.tools.RangeFilesTool.Copy;
import me.phoenixra.multiversion.gradle.common.tools.RangeFilesTool.Move;
import org.gradle.api.GradleException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RangeFilesToolTest {
    private static final Copy NEW = new Copy("java", "p/C.java", VersionRange.parse("1.21.5+"));
    private static final Copy OLD = new Copy("multiversion/1.20.1", "p/C.java", VersionRange.parse("1.20.1-1.21.1"));

    @Test
    void theFirstLineDeclaresTheRange(@TempDir Path dir) throws IOException {
        Path copy = Files.writeString(dir.resolve("C.java"), "// #!MC-VERSION:: 1.20.1-1.21.1\npackage p;\n");
        assertEquals(VersionRange.parse("1.20.1-1.21.1"), RangeFilesTool.rangeOf(copy));
        Path plain = Files.writeString(dir.resolve("A.java"), "package p;\n// #!MC-VERSION:: 1.20.1-1.21.1\n");
        assertNull(RangeFilesTool.rangeOf(plain));
    }

    @Test
    void aFirstLineThatIsNoRangeStops(@TempDir Path dir) throws IOException {
        Path copy = Files.writeString(dir.resolve("C.java"), "// #!MC-VERSION:: latest\npackage p;\n");
        GradleException stop = assertThrows(GradleException.class, () -> RangeFilesTool.rangeOf(copy));
        assertTrue(stop.getMessage().contains("C.java: latest is not a version range."), stop.getMessage());
    }

    @Test
    void theCopiesAreTheOnesInJavaWithARangeAndEveryParkedFile(@TempDir Path dir) throws IOException {
        write(dir, "java/p/A.java", "package p;\n");
        write(dir, "java/p/C.java", "// #!MC-VERSION:: 1.21.5+\npackage p;\n");
        write(dir, "multiversion/1.20.1/p/C.java", "// #!MC-VERSION:: 1.20.1-1.21.1\npackage p;\n");
        assertEquals(List.of(OLD, NEW), RangeFilesTool.copiesIn(dir.toFile()));
        write(dir, "multiversion/1.20.1/p/D.java", "package p;\n");
        GradleException stop = assertThrows(GradleException.class, () -> RangeFilesTool.copiesIn(dir.toFile()));
        assertTrue(stop.getMessage().contains("D.java: a parked file starts with its range"), stop.getMessage());
    }

    @Test
    void theParkingFoldersAreTheFoldersOfMultiversion(@TempDir Path dir) throws IOException {
        assertEquals(List.of(), RangeFilesTool.parkingFolders(dir.toFile()));
        write(dir, "multiversion/1.21.5/p/C.java", "// #!MC-VERSION:: 1.21.5+\npackage p;\n");
        write(dir, "multiversion/1.20.1/p/C.java", "// #!MC-VERSION:: 1.20.1-1.21.1\npackage p;\n");
        write(dir, "multiversion/notes.txt", "not a folder");
        assertEquals(List.of("1.20.1", "1.21.5"), RangeFilesTool.parkingFolders(dir.toFile()));
    }

    @Test
    void aParkedCopyInAFolderTheBuildDidNotSetUpIsAProblem() {
        assertEquals(List.of(), RangeFilesTool.lateFolders(List.of(OLD, NEW), List.of("1.20.1")));
        assertEquals(List.of("multiversion/1.20.1 appeared after the build set up its source directories, so its"
                        + " copies would be left out. Run the build again."),
                RangeFilesTool.lateFolders(List.of(OLD, NEW), List.of("1.21.5")));
    }

    @Test
    void theActiveVersionsCopiesGoIntoJavaAndTheOthersAreParked() {
        assertEquals(List.of(), RangeFilesTool.arrangement(List.of(OLD, NEW), "26.3"));
        assertEquals(List.of(new Move("p/C.java", "java", "multiversion/1.21.5"),
                        new Move("p/C.java", "multiversion/1.20.1", "java")),
                RangeFilesTool.arrangement(List.of(OLD, NEW), "1.20.6"));
    }

    @Test
    void aParkedCopyBelongsInTheFolderOfItsFirstVersion() {
        Copy astray = new Copy("multiversion/1.21.1", "p/C.java", OLD.range());
        assertEquals(List.of(new Move("p/C.java", "multiversion/1.21.1", "multiversion/1.20.1")),
                RangeFilesTool.arrangement(List.of(astray, NEW), "26.3"));
    }

    @Test
    void twoCopiesForTheActiveVersionStop() {
        Copy wide = new Copy("multiversion/1.20.1", "p/C.java", VersionRange.parse("1.20.1-1.21.5"));
        GradleException stop = assertThrows(GradleException.class,
                () -> RangeFilesTool.arrangement(List.of(wide, NEW), "1.21.5"));
        assertTrue(stop.getMessage().endsWith("would both be java/p/C.java: Minecraft 1.21.5 is inside both ranges."),
                stop.getMessage());
    }

    @Test
    void aVersionThatIsNotActiveOnlyAsksForOneCopyOfAClass() {
        assertEquals(List.of(), RangeFilesTool.problems(List.of(OLD, NEW), "1.20.6", false, null));
        Copy wide = new Copy("multiversion/1.20.1", "p/C.java", VersionRange.parse("1.20.1-1.21.5"));
        assertEquals(List.of("Minecraft 1.21.5 would compile two copies: multiversion/1.20.1/p/C.java (1.20.1-1.21.5)"
                        + " and java/p/C.java (1.21.5+)."),
                RangeFilesTool.problems(List.of(wide, NEW), "1.21.5", false, null));
    }

    @Test
    void theActiveVersionAlsoAsksForEveryCopyInItsPlace() {
        assertEquals(List.of(), RangeFilesTool.problems(List.of(OLD, NEW), "26.3", true, null));
        assertEquals(List.of("java/p/C.java belongs in multiversion/1.21.5 while Minecraft 1.20.6 is active.",
                        "multiversion/1.20.1/p/C.java belongs in java while Minecraft 1.20.6 is active."),
                RangeFilesTool.problems(List.of(OLD, NEW), "1.20.6", true, null));
    }

    @Test
    void aRangeWithAVersionTheBuildLacksIsAProblem() {
        Copy copy = new Copy("java", "p/C.java", VersionRange.parse("1.21.9+"));
        assertEquals(List.of("java/p/C.java (1.21.9+): the build has no Minecraft 1.21.9."
                        + " Its versions are 1.21.5, 26.3."),
                RangeFilesTool.problems(List.of(copy), "26.3", true, List.of("1.21.5", "26.3")));
    }

    @Test
    void theListNamesTheCopiesAVersionCompiles() {
        assertEquals("""
                Minecraft 1.20.6 compiles 1 of the 2 range files:
                  multiversion/1.20.1/p/C.java (1.20.1-1.21.1)""",
                RangeFilesTool.describe(List.of(OLD, NEW), "1.20.6"));
    }

    private static void write(Path dir, String path, String text) throws IOException {
        Path file = dir.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);
    }
}
