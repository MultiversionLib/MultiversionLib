package me.phoenixra.multiversion.gradle.stonecutter.tools.renames;

import me.phoenixra.multiversion.gradle.McVersionInfo;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertIterableEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class RenamesListTest {

    @Test
    void eachRenameFindsOnlyItsOwnForms() {
        RenamesList renames = new RenamesList();
        renames.clazz("1.21.2", "net.minecraft.world.item.UseAnim", "net.minecraft.world.item.ItemUseAnimation");
        renames.clazz("1.21.11", "net.minecraft.Util", "net.minecraft.util.Util");
        renames.clazz("26.2", "com.mojang.blaze3d.vertex.VertexFormat$Mode", "com.mojang.blaze3d.PrimitiveTopology");
        renames.text("26.2", "drawState().mode()", "drawState().primitiveTopology()");
        String newest = """
                ItemUseAnimation, net.minecraft.world.item.ItemUseAnimation, not ItemUseAnimations or MyItemUseAnimation
                Util, net.minecraft.util.Util, net/minecraft/util/Util, net.minecraft.util.Util.Inner, not net.minecraft.util.UtilX
                PrimitiveTopology, com/mojang/blaze3d/PrimitiveTopology, not a.PrimitiveTopology
                drawState().primitiveTopology()
                """;

        assertEquals(newest, renames.apply(newest, "26.2"));
        assertEquals("""
                UseAnim, net.minecraft.world.item.UseAnim, not ItemUseAnimations or MyItemUseAnimation
                Util, net.minecraft.Util, net/minecraft/Util, net.minecraft.Util.Inner, not net.minecraft.util.UtilX
                VertexFormat.Mode, com/mojang/blaze3d/vertex/VertexFormat$Mode, not a.PrimitiveTopology
                drawState().mode()
                """, renames.apply(newest, "1.20.1"));
    }

    @Test
    void aClassThatMovedTwiceGoesStraightToTheVersionsName() {
        RenamesList renames = new RenamesList();
        renames.clazz("26.2", "a.Mode", "b.Topology");
        renames.clazz("26.3", "b.Topology", "c.Topology");

        assertEquals("a.Mode a/Mode", renames.apply("c.Topology c/Topology", "1.21.1"));
        assertEquals("b.Topology b/Topology", renames.apply("c.Topology c/Topology", "26.2"));
        assertEquals("c.Topology c/Topology", renames.apply("a.Mode a/Mode", "26.3"));
        assertEquals("""
                CLASS b.Topology > a.Mode
                CLASS c.Topology > a.Mode""", renames.signature("1.21.1"));
    }

    @Test
    void theOldModeBecomesTheNewTopologyNotAMovedVertexFormat() {
        // Mode's full name starts with VertexFormat's, so Mode's move must come first in the table
        assertEquals("com.mojang.renderpearl.api.pipeline.PrimitiveTopology com/mojang/renderpearl/api/pipeline/PrimitiveTopology",
                RenamesList.minecraft().apply("com.mojang.blaze3d.vertex.VertexFormat.Mode com/mojang/blaze3d/vertex/VertexFormat$Mode", "26.3"));
    }

    @Test
    void theBuiltInRenamesComeBackFromEveryVersion() {
        RenamesList renames = RenamesList.minecraft();
        List<McVersionInfo> known = List.copyOf(McVersionInfo.known());
        assertNotEquals(namesIn(renames, known.get(0)), namesIn(renames, known.get(known.size() - 1)));

        for (McVersionInfo from : known) {
            String text = namesIn(renames, from);
            for (McVersionInfo to : known) {
                String back = renames.apply(renames.apply(text, to.version()), from.version());
                assertIterableEquals(text.lines().toList(), back.lines().toList(), from + " to " + to + " and back");
            }
        }
    }

    private static String namesIn(RenamesList renames, McVersionInfo minecraft) {
        StringBuilder text = new StringBuilder();
        for (RenameRecord rename : renames) {
            for (RenameRecord.Replacement replacement : rename.replacements(renames.nameIn(rename, minecraft.version()))) {
                text.append(replacement.name()).append('\n');
            }
        }
        return text.toString();
    }
}
