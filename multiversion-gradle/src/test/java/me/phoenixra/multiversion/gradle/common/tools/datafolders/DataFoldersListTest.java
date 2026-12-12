package me.phoenixra.multiversion.gradle.common.tools.datafolders;

import org.gradle.api.GradleException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DataFoldersListTest {
    private final DataFoldersList builtIn = DataFoldersList.builtInList();

    @Test
    void versionsBefore1_21GetThePluralNames() {
        List<DataFolderRecord> of1_21 = new ArrayList<>();
        builtIn.forEach(folder -> {
            if (folder.since().equals("1.21")) {
                of1_21.add(folder);
            }
        });
        assertEquals(13, of1_21.size());
        for (DataFolderRecord folder : of1_21) {
            assertEquals(folder.newPath() + "s", folder.oldPath());
            String path = "data/test/" + folder.newPath() + "/a/b.json";
            assertEquals("data/test/" + folder.oldPath() + "/a/b.json", builtIn.pathIn(path, "1.20.6"));
            assertEquals(path, builtIn.pathIn(path, "1.21.1"));
        }
    }

    // 26.3 gave the configured features and carvers, and their tags, the names their types had
    @Test
    void versionsBefore26_3GetTheConfiguredFeaturesAndCarvers() {
        for (String folder : List.of("worldgen/feature", "worldgen/carver", "tags/worldgen/feature",
                "tags/worldgen/carver")) {
            String path = "data/test/" + folder + "/a.json";
            String configured = path.replace("/feature/", "/configured_feature/").replace("/carver/", "/configured_carver/");
            assertEquals(configured, builtIn.pathIn(path, "1.20.1"));
            assertEquals(configured, builtIn.pathIn(path, "26.2"));
            assertEquals(path, builtIn.pathIn(path, "26.3"));
            assertEquals(path, builtIn.pathIn(path, "26.4"));
        }
    }

    @Test
    void otherFoldersStayAsWritten() {
        for (String path : List.of("data/test/worldgen/structure/a.json", "data/test/recipe_book/a.json",
                "data/test/tags/worldgen/biome/a.json", "data/test/tags/items_extra/a.json",
                "data/test/worldgen/placed_feature/a.json", "data/test/a.json", "data/a.json",
                "assets/test/recipe/a.json", "assets/test/recipes/a.json")) {
            assertEquals(path, builtIn.pathIn(path, "1.20.1"));
        }
    }

    @Test
    void anOldNameInTheSourcesStopsTheBuild() {
        for (String version : List.of("1.20.1", "26.3")) {
            assertMessage("data/test/tags/items/a.json: name the folder tags/item, as Minecraft 1.21 does.",
                    () -> builtIn.pathIn("data/test/tags/items/a.json", version));
        }
        assertMessage("name the folder worldgen/feature, as Minecraft 26.3 does.",
                () -> builtIn.pathIn("data/test/worldgen/configured_feature/a.json", "26.2"));
    }

    // the sources use the last name, and each version its own
    @Test
    void aFolderRenamedTwiceHasTheNameOfEachVersion() {
        DataFoldersList folders = new DataFoldersList();
        folders.folder("1.21", "things", "thing");
        folders.folder("26.1", "thing", "item_thing");
        assertNamesOfAFolderRenamedTwice(folders);
    }

    @Test
    void renamesDeclaredOutOfOrderFollowTheirVersions() {
        DataFoldersList folders = new DataFoldersList();
        folders.folder("26.1", "thing", "item_thing");
        folders.folder("1.21", "things", "thing");
        assertNamesOfAFolderRenamedTwice(folders);
    }

    private static void assertNamesOfAFolderRenamedTwice(DataFoldersList folders) {
        String newest = "data/t/item_thing/a.json";
        assertEquals("data/t/things/a.json", folders.pathIn(newest, "1.20.1"));
        assertEquals("data/t/thing/a.json", folders.pathIn(newest, "1.21.1"));
        assertEquals(newest, folders.pathIn(newest, "26.1.2"));
        for (String old : List.of("things", "thing")) {
            assertMessage("name the folder item_thing, as Minecraft 26.1 does.",
                    () -> folders.pathIn("data/t/" + old + "/a.json", "1.21.1"));
        }
    }

    // as 26.3 did with the features: the types make room, then the configured ones move in
    @Test
    void aFolderThatTakesTheNameOfAnotherComesAfterItsRename() {
        DataFoldersList folders = new DataFoldersList();
        folders.folder("26.3", "kind", "kind_type");
        folders.folder("26.3", "configured_kind", "kind");

        assertEquals("data/t/configured_kind/a.json", folders.pathIn("data/t/kind/a.json", "26.2"));
        assertEquals("data/t/kind/a.json", folders.pathIn("data/t/kind_type/a.json", "26.2"));
        assertEquals("data/t/kind/a.json", folders.pathIn("data/t/kind/a.json", "26.3"));
        assertEquals("data/t/kind_type/a.json", folders.pathIn("data/t/kind_type/a.json", "26.3"));
        assertMessage("name the folder kind, as Minecraft 26.3 does.",
                () -> folders.pathIn("data/t/configured_kind/a.json", "26.3"));
    }

    // as RenderPipeline did: 26.3 moved it, 26.4 moved it back
    @Test
    void aNameGivenBackIsTheNewestAgain() {
        DataFoldersList folders = new DataFoldersList();
        folders.folder("26.3", "thing", "moved_thing");
        folders.folder("26.4", "moved_thing", "thing");

        assertEquals("data/t/thing/a.json", folders.pathIn("data/t/thing/a.json", "26.2"));
        assertEquals("data/t/moved_thing/a.json", folders.pathIn("data/t/thing/a.json", "26.3"));
        assertEquals("data/t/thing/a.json", folders.pathIn("data/t/thing/a.json", "26.4"));
        assertMessage("name the folder thing, as Minecraft 26.4 does.",
                () -> folders.pathIn("data/t/moved_thing/a.json", "26.4"));
    }

    @Test
    void theSignatureChangesWithTheVersionAndTheFolders() {
        DataFoldersList folders = DataFoldersList.builtInList();
        String before = folders.signature("1.20.6");
        assertNotEquals(before, folders.signature("1.21.1"));

        folders.folder("1.21", "things", "thing");
        assertNotEquals(before, folders.signature("1.20.6"));
        assertTrue(folders.signature("1.20.6").contains("folder(\"1.21\", \"things\", \"thing\")"));
    }

    @Test
    void aFolderTheListCanNotTakeStopsWhereItIsDeclared() {
        DataFoldersList folders = new DataFoldersList();
        assertMessage("folder(\"1.21-pre1\", \"things\", \"thing\"): \"1.21-pre1\" is not a release version",
                () -> folders.folder("1.21-pre1", "things", "thing"));
        for (String path : List.of("", "/things", "things/", "tags//item", "../things", "tags\\item")) {
            assertMessage(": write a folder as its path inside data/<namespace>/, as in tags/item.",
                    () -> folders.folder("1.21", path, "thing"));
        }
        assertMessage("folder(\"1.21\", \"thing\", \"thing\"): the old and the new folder are the same.",
                () -> folders.folder("1.21", "thing", "thing"));
        assertFalse(folders.iterator().hasNext());
    }

    private static void assertMessage(String part, Executable executable) {
        GradleException e = assertThrows(GradleException.class, executable);
        assertTrue(e.getMessage().contains(part), e.getMessage());
    }
}
