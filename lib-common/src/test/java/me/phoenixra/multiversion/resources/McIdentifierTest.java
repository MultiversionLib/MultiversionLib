package me.phoenixra.multiversion.resources;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class McIdentifierTest {
    @Test
    void fromNamespaceAndPath() {
        Identifier id = McIdentifier.fromNamespaceAndPath("multiversionlib", "test");

        assertEquals("multiversionlib", id.getNamespace());
        assertEquals("test", id.getPath());
    }
}
