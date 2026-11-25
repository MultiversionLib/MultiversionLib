package me.phoenixra.multiversion.gradle;

import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class TestBuildTest {
    private static Path folderOfTheFirstTest;

    @RegisterExtension
    final TestBuild build = new TestBuild();

    @Test
    @Order(1)
    void aTestStartsWithAnEmptyFolderOfItsOwn() throws IOException {
        folderOfTheFirstTest = build.dir();
        try (Stream<Path> files = Files.list(build.dir())) {
            assertEquals(List.of(), files.toList());
        }
        // left in the folder, for the test below
        build.write("a/b.txt", "text");
    }

    @Test
    @Order(2)
    void theFolderIsDeletedAfterItsTest() {
        assumeTrue(folderOfTheFirstTest != null, "runs after the test above");
        assertNotEquals(folderOfTheFirstTest, build.dir());
        assertFalse(Files.exists(folderOfTheFirstTest));
    }

    @Test
    void aBuildThatIsNotRegisteredSaysSo() {
        IllegalStateException failure = assertThrows(IllegalStateException.class,
                () -> new TestBuild().write("a.txt", ""));
        assertTrue(failure.getMessage().contains("@RegisterExtension"), failure.getMessage());
    }

    @Test
    void aReadOnlyFileIsDeletedToo() throws Exception {
        TestBuild other = started(Duration.ofSeconds(5));
        assertTrue(other.write("a.txt", "").toFile().setWritable(false));
        other.afterEach(null);
        assertFalse(Files.exists(other.dir()));
    }

    // Windows doesn't delete a file somebody has open, as Gradle's daemon has for a moment after a build.
    // Elsewhere such a file is deleted at once, and there is nothing to wait for.
    @Test
    @EnabledOnOs(OS.WINDOWS)
    void aFileHeldForAMomentIsWaitedFor() throws Exception {
        TestBuild other = started(Duration.ofSeconds(5));
        RandomAccessFile held = new RandomAccessFile(other.write(".gradle/cache.lock", "").toFile(), "rw");
        AtomicBoolean released = new AtomicBoolean();
        Thread holder = new Thread(() -> {
            try {
                Thread.sleep(300);
                released.set(true);
                held.close();
            } catch (IOException | InterruptedException e) {
                throw new IllegalStateException(e);
            }
        });
        holder.start();
        other.afterEach(null);
        assertTrue(released.get(), "the deletion did not wait for the file");
        assertFalse(Files.exists(other.dir()));
        holder.join();
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void aFileHeldForTooLongStopsAndIsNamed() throws Exception {
        TestBuild other = started(Duration.ofMillis(100));
        Path file = other.write(".gradle/cache.lock", "");
        try (RandomAccessFile held = new RandomAccessFile(file.toFile(), "rw")) {
            IOException failure = assertThrows(IOException.class, () -> other.afterEach(null));
            // the file, without the folders that stay because of it
            assertTrue(failure.getMessage().endsWith("after 100 ms somebody still holds " + file),
                    failure.getMessage());
        }
        other.afterEach(null);
        assertFalse(Files.exists(other.dir()));
    }

    @Test
    void aFolderTheTestDeletedItselfIsNotMissed() throws Exception {
        TestBuild other = started(Duration.ofMillis(100));
        Files.delete(other.dir());
        other.afterEach(null);
    }

    /** A build with its folder, as a test gets one, but with this test deciding when the folder is deleted. */
    private static TestBuild started(Duration patience) throws IOException {
        TestBuild other = new TestBuild(patience);
        other.beforeEach(null);
        return other;
    }
}
