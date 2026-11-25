package me.phoenixra.multiversion.gradle.stonecutter.tools;

import me.phoenixra.multiversion.gradle.stonecutter.tools.renames.RenameRecord;
import me.phoenixra.multiversion.gradle.stonecutter.tools.renames.RenamesList;
import org.gradle.testfixtures.ProjectBuilder;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RenamesToolTest {
    private final RenamesTool tool = ProjectBuilder.builder().build().getObjects().newInstance(RenamesTool.class);

    @Test
    void theBuildsOwnRenamesComeAfterMinecraftsAndContinueThem() {
        tool.clazz("27.1", "com.mojang.renderpearl.api.pipeline.PrimitiveTopology", "com.example.Topology");
        RenamesList renames = tool.toList();

        assertEquals("com.mojang.blaze3d.vertex.VertexFormat.Mode", renames.apply("com.example.Topology", "1.20.1"));
        assertEquals("com.example.Topology", renames.apply("com.mojang.blaze3d.vertex.VertexFormat.Mode", "27.1"));
    }

    @Test
    void withoutTheBuiltInOnlyTheBuildsOwnAreLeft() {
        tool.getIncludeBuiltIn().set(false);
        tool.text("1.21", "old text", "new text");

        List<RenameRecord> renames = new ArrayList<>();
        tool.toList().forEach(renames::add);
        assertEquals(List.of(new RenameRecord(RenameRecord.Type.TEXT, "1.21", "old text", "new text")), renames);
    }
}
