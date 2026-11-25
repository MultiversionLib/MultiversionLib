package me.phoenixra.multiversion.gradle.common.tools;

import org.gradle.api.GradleException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DataFoldersToolTest {

    @Test
    void versionsBefore1_21GetThePluralNames() {
        for (String folder : DataFoldersTool.RENAMED) {
            String path = "data/test/" + folder + "/a/b.json";
            assertEquals("data/test/" + folder + "s/a/b.json", DataFoldersTool.pathIn(path, "1.20.6"));
            assertEquals(path, DataFoldersTool.pathIn(path, "1.21.1"));
        }
    }

    @Test
    void otherFoldersStayAsWritten() {
        for (String path : List.of("data/test/worldgen/structure/a.json", "data/test/recipe_book/a.json",
                "data/test/tags/worldgen/biome/a.json", "data/test/a.json", "data/a.json")) {
            assertEquals(path, DataFoldersTool.pathIn(path, "1.20.1"));
        }
    }

    @Test
    void anOldNameInTheSourcesStopsTheBuild() {
        for (String version : List.of("1.20.1", "26.3")) {
            GradleException e = assertThrows(GradleException.class,
                    () -> DataFoldersTool.pathIn("data/test/tags/items/a.json", version));
            assertTrue(e.getMessage().contains("name the folder tags/item,"), e.getMessage());
        }
    }
}