package me.phoenixra.multiversion.core.resources;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class McIdentifierTest {
    @Test
    void fromNamespaceAndPath() {
        Identifier id = McIdentifier.fromNamespaceAndPath("multiversionlib", "test");

        assertEquals("multiversionlib", id.getNamespace());
        assertEquals("test", id.getPath());
        assertThrows(RuntimeException.class, () -> McIdentifier.fromNamespaceAndPath("multiversionlib", "Not a path"));
    }

    @Test
    void tryBuild() {
        assertEquals("multiversionlib:test", McIdentifier.tryBuild("multiversionlib", "test").toString());
        assertNull(McIdentifier.tryBuild("multiversionlib", "Not a path"));
    }

    @Test
    void parse() {
        assertEquals("multiversionlib:test", McIdentifier.parse("multiversionlib:test").toString());
        assertEquals("minecraft:test", McIdentifier.parse("test").toString());
        assertThrows(RuntimeException.class, () -> McIdentifier.parse("Not:valid"));
    }

    @Test
    void tryParse() {
        assertEquals("multiversionlib:test", McIdentifier.tryParse("multiversionlib:test").toString());
        assertNull(McIdentifier.tryParse("Not:valid"));
    }

    @Test
    void withDefaultNamespace() {
        assertEquals("minecraft:test", McIdentifier.withDefaultNamespace("test").toString());
        // a path can't hold ':', so this is not read as namespace:path
        assertThrows(RuntimeException.class, () -> McIdentifier.withDefaultNamespace("multiversionlib:test"));
    }
}
