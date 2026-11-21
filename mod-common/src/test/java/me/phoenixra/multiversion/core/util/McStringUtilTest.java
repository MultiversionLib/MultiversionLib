package me.phoenixra.multiversion.core.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class McStringUtilTest {
    private static final String TEXT = "a§b\tc\r\nd\u007Fe 😀";

    @Test
    void filterText() {
        assertEquals("abcde 😀", McStringUtil.filterText(TEXT));
    }

    @Test
    void filterTextWithLineBreaks() {
        assertEquals("abc\nde 😀", McStringUtil.filterText(TEXT, true));
        assertEquals("abcde 😀", McStringUtil.filterText(TEXT, false));
    }

    @Test
    void isAllowedChatCharacter() {
        assertTrue(McStringUtil.isAllowedChatCharacter('a'));
        assertTrue(McStringUtil.isAllowedChatCharacter(' '));
        assertFalse(McStringUtil.isAllowedChatCharacter('\n'));
        assertFalse(McStringUtil.isAllowedChatCharacter(0x7F));
        assertFalse(McStringUtil.isAllowedChatCharacter('§'));
        assertTrue(McStringUtil.isAllowedChatCharacter(0x1F600));
        // Code points a char can't hold: cast to a char, the first would turn into § and the second into U+FFFF
        assertTrue(McStringUtil.isAllowedChatCharacter(0x100A7));
        assertFalse(McStringUtil.isAllowedChatCharacter(-1));
    }
}
