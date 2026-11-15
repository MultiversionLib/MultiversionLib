package me.phoenixra.multiversion.core.nbt;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class McCompoundTagTest {
    private final CompoundTag tag = new CompoundTag();
    private final CompoundTag compound = new CompoundTag();
    private final ListTag list = new ListTag();

    @BeforeEach
    void fill() {
        tag.putBoolean("boolean", true);
        tag.putByte("byte", (byte) 1);
        tag.putShort("short", (short) 2);
        tag.putInt("int", 3);
        tag.putLong("long", 4);
        tag.putFloat("float", 5.5f);
        tag.putDouble("double", 6.5);
        tag.putString("string", "text");
        tag.put("compound", compound);
        list.add(StringTag.valueOf("element"));
        tag.put("list", list);
    }

    // Each getter: its own type, then another type of number, then a missing key and a tag of another type

    @Test
    void getBoolOrDefault() {
        assertTrue(McCompoundTag.getBoolOrDefault(tag, "boolean", false));
        assertTrue(McCompoundTag.getBoolOrDefault(tag, "int", false));
        assertFalse(McCompoundTag.getBoolOrDefault(tag, "missing", false));
        assertTrue(McCompoundTag.getBoolOrDefault(tag, "string", true));
    }

    @Test
    void getByteOrDefault() {
        assertEquals((byte) 1, McCompoundTag.getByteOrDefault(tag, "byte", (byte) -1));
        assertEquals((byte) 3, McCompoundTag.getByteOrDefault(tag, "int", (byte) -1));
        assertEquals((byte) -1, McCompoundTag.getByteOrDefault(tag, "missing", (byte) -1));
        assertEquals((byte) -1, McCompoundTag.getByteOrDefault(tag, "string", (byte) -1));
    }

    @Test
    void getShortOrDefault() {
        assertEquals((short) 2, McCompoundTag.getShortOrDefault(tag, "short", (short) -1));
        assertEquals((short) 1, McCompoundTag.getShortOrDefault(tag, "byte", (short) -1));
        assertEquals((short) -1, McCompoundTag.getShortOrDefault(tag, "missing", (short) -1));
        assertEquals((short) -1, McCompoundTag.getShortOrDefault(tag, "string", (short) -1));
    }

    @Test
    void getIntOrDefault() {
        assertEquals(3, McCompoundTag.getIntOrDefault(tag, "int", -1));
        assertEquals(6, McCompoundTag.getIntOrDefault(tag, "double", -1));
        assertEquals(-1, McCompoundTag.getIntOrDefault(tag, "missing", -1));
        assertEquals(-1, McCompoundTag.getIntOrDefault(tag, "string", -1));
    }

    @Test
    void getLongOrDefault() {
        assertEquals(4L, McCompoundTag.getLongOrDefault(tag, "long", -1));
        assertEquals(5L, McCompoundTag.getLongOrDefault(tag, "float", -1));
        assertEquals(-1L, McCompoundTag.getLongOrDefault(tag, "missing", -1));
        assertEquals(-1L, McCompoundTag.getLongOrDefault(tag, "string", -1));
    }

    @Test
    void getFloatOrDefault() {
        assertEquals(5.5f, McCompoundTag.getFloatOrDefault(tag, "float", -1));
        assertEquals(3f, McCompoundTag.getFloatOrDefault(tag, "int", -1));
        assertEquals(-1f, McCompoundTag.getFloatOrDefault(tag, "missing", -1));
        assertEquals(-1f, McCompoundTag.getFloatOrDefault(tag, "string", -1));
    }

    @Test
    void getDoubleOrDefault() {
        assertEquals(6.5, McCompoundTag.getDoubleOrDefault(tag, "double", -1));
        assertEquals(5.5, McCompoundTag.getDoubleOrDefault(tag, "float", -1));
        assertEquals(-1.0, McCompoundTag.getDoubleOrDefault(tag, "missing", -1));
        assertEquals(-1.0, McCompoundTag.getDoubleOrDefault(tag, "string", -1));
    }

    @Test
    void getStringOrDefault() {
        assertEquals("text", McCompoundTag.getStringOrDefault(tag, "string", "fallback"));
        assertEquals("fallback", McCompoundTag.getStringOrDefault(tag, "missing", "fallback"));
        assertEquals("fallback", McCompoundTag.getStringOrDefault(tag, "int", "fallback"));
    }

    @Test
    void getCompoundOrEmpty() {
        assertSame(compound, McCompoundTag.getCompoundOrEmpty(tag, "compound"));
        assertTrue(McCompoundTag.getCompoundOrEmpty(tag, "missing").isEmpty());
        assertTrue(McCompoundTag.getCompoundOrEmpty(tag, "int").isEmpty());

        McCompoundTag.getCompoundOrEmpty(tag, "missing").putInt("int", 3);
        assertFalse(tag.contains("missing"));
    }

    @Test
    void getListOrEmpty() {
        assertSame(list, McCompoundTag.getListOrEmpty(tag, "list"));
        assertTrue(McCompoundTag.getListOrEmpty(tag, "missing").isEmpty());
        assertTrue(McCompoundTag.getListOrEmpty(tag, "compound").isEmpty());

        McCompoundTag.getListOrEmpty(tag, "missing").add(StringTag.valueOf("element"));
        assertFalse(tag.contains("missing"));
    }
}
