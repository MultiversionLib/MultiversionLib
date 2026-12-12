package me.phoenixra.multiversion.gradle.common.tools;

import me.phoenixra.multiversion.gradle.MultiversionPlugin;
import me.phoenixra.multiversion.gradle.common.tools.datafolders.DataFolderRecord;
import me.phoenixra.multiversion.gradle.common.tools.datafolders.DataFoldersList;
import org.gradle.api.Project;
import org.gradle.testfixtures.ProjectBuilder;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DataFoldersToolTest {
    private final DataFoldersTool tool = toolOfANewProject();

    private static DataFoldersTool toolOfANewProject() {
        Project project = ProjectBuilder.builder().build();
        project.getPluginManager().apply(MultiversionPlugin.class);
        return project.getObjects().newInstance(DataFoldersTool.class);
    }

    @Test
    void theBuildsOwnFoldersComeAfterMinecraftsAndContinueThem() {
        tool.folder("27.1", "recipe", "crafting_recipe");
        DataFoldersList folders = tool.toList();

        String newest = "data/test/crafting_recipe/a.json";
        assertEquals("data/test/recipes/a.json", folders.pathIn(newest, "1.20.1"));
        assertEquals("data/test/recipe/a.json", folders.pathIn(newest, "26.4"));
        assertEquals(newest, folders.pathIn(newest, "27.1"));
    }

    @Test
    void withoutTheBuiltInOnlyTheBuildsOwnAreLeft() {
        tool.getIncludeBuiltIn().set(false);
        tool.folder("1.21", "things", "thing");

        List<DataFolderRecord> folders = new ArrayList<>();
        tool.toList().forEach(folders::add);
        assertEquals(List.of(new DataFolderRecord("1.21", "things", "thing")), folders);
    }
}