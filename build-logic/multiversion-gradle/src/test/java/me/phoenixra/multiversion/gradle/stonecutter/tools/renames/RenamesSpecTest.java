package me.phoenixra.multiversion.gradle.stonecutter.tools.renames;

import me.phoenixra.multiversion.gradle.stonecutter.tools.RenamesTool;
import org.gradle.testfixtures.ProjectBuilder;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RenamesSpecTest {
    private final RenamesTool spec = ProjectBuilder.builder().build().getObjects().newInstance(RenamesTool.class);

    @Test
    void theBuildsOwnRenamesComeAfterMinecraftsAndContinueThem() {
        spec.clazz("27.1", "com.mojang.renderpearl.api.pipeline.PrimitiveTopology", "com.example.Topology");
        RenamesList renames = spec.toList();

        assertEquals("com.mojang.blaze3d.vertex.VertexFormat.Mode", renames.apply("com.example.Topology", "1.20.1"));
        assertEquals("com.example.Topology", renames.apply("com.mojang.blaze3d.vertex.VertexFormat.Mode", "27.1"));
    }

    @Test
    void withoutTheBuiltInOnlyTheBuildsOwnAreLeft() {
        spec.getIncludeBuiltIn().set(false);
        spec.text("1.21", "old text", "new text");

        List<RenameRecord> renames = new ArrayList<>();
        spec.toList().forEach(renames::add);
        assertEquals(List.of(new RenameRecord(RenameRecord.Type.TEXT, "1.21", "old text", "new text")), renames);
    }
}