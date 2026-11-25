package me.phoenixra.multiversion.gradle.stonecutter.tools.renames;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommentStyleTest {
    @Test
    void aFilesEndingGivesItsStyle() {
        assertEquals(CommentStyle.SLASHES, CommentStyle.of("Names.java"));
        assertEquals(CommentStyle.SLASHES, CommentStyle.of("NAMES.JAVA"));
        assertEquals(CommentStyle.SLASHES, CommentStyle.of("build.gradle"));
        assertEquals(CommentStyle.NESTED_SLASHES, CommentStyle.of("Names.kt"));
        assertEquals(CommentStyle.NESTED_SLASHES, CommentStyle.of("Names.scala"));
        assertEquals(CommentStyle.HASH, CommentStyle.of("mod.accesswidener"));
        assertEquals(CommentStyle.HASH, CommentStyle.of("neoforge.mods.toml"));
        assertEquals(CommentStyle.XML, CommentStyle.of("pom.xml"));
        assertEquals(CommentStyle.NONE, CommentStyle.of("lang.json"));
        assertEquals(CommentStyle.NONE, CommentStyle.of("LICENSE"));
    }

    @Test
    void aNoteAJavadocAndABlockAreCutAndComeBack() {
        String text = """
                /** Uses {@link Old}. */
                class User {
                    Old first; // was Old
                    /* Old again
                       and Old once more */
                    Old second;
                }
                """;
        CommentStyle.Code source = CommentStyle.SLASHES.codeOf(text);

        assertEquals(3, source.comments().size());
        assertEquals(2, count(source.code(), "Old"));
        assertEquals(text, source.withComments(source.code()));
    }

    @Test
    void aBlockStonecutterTurnedOffIsAComment() {
        String text = """
                //? if <1.21 {
                /*Old old;
                old.use();
                *///?} else {
                New now;
                //?}
                """;
        CommentStyle.Code source = CommentStyle.SLASHES.codeOf(text);

        assertFalse(source.code().contains("Old"), source.code());
        assertTrue(source.code().contains("New now;"), source.code());
        assertEquals(text, source.withComments(source.code()));
    }

    @Test
    void aTextInQuotesIsNoComment() {
        String text = """
                String url = "http://old/*x*/"; // a note
                char quote = '"'; String escaped = "a\\"//b";
                String block = \"\"\"
                    // not a note
                    /* nor this */
                    \"\"\";
                String single = 'http://groovy';
                """;
        CommentStyle.Code source = CommentStyle.SLASHES.codeOf(text);

        assertEquals(1, source.comments().size(), source.comments().toString());
        assertEquals("// a note", source.comments().get(0));
        assertEquals(text, source.withComments(source.code()));
    }

    @Test
    void aBlockCommentHoldsAnotherOneOnlyWhereTheLanguageSaysSo() {
        String text = "/* a /* b */ c */ code";

        assertEquals(" code", withoutMarks(CommentStyle.NESTED_SLASHES.codeOf(text)));
        assertEquals(" c */ code", withoutMarks(CommentStyle.SLASHES.codeOf(text)));
    }

    @Test
    void aLineThatStartsWithAHashIsAComment() {
        String text = """
                accessWidener\tv1\tofficial
                #? if <1.20.2 {
                #accessible field a/Gui ICONS La/Old;
                #?}
                  # a note
                accessible class a/New # the rest of a line is no comment
                """;
        CommentStyle.Code source = CommentStyle.HASH.codeOf(text);

        assertEquals(4, source.comments().size());
        assertFalse(source.code().contains("a/Old"), source.code());
        assertTrue(source.code().contains("accessible class a/New # the rest"), source.code());
        assertEquals(text, source.withComments(source.code()));
    }

    @Test
    void anXmlCommentIsCut() {
        String text = "<a><!-- Old\n here --><b name=\"Old\"/></a>\n";
        CommentStyle.Code source = CommentStyle.XML.codeOf(text);

        assertEquals(1, count(source.code(), "Old"));
        assertEquals(text, source.withComments(source.code()));
    }

    @Test
    void aFileWithoutCommentsIsAllCode() {
        String text = "{\"name\": \"// no comment in a json\"}\n";

        assertEquals(text, CommentStyle.NONE.codeOf(text).code());
        assertEquals(text, CommentStyle.SLASHES.codeOf("class A {\n}\n").code().replace("class A {\n}\n", text));
    }

    @Test
    void renamedCodeGetsItsCommentsBack() {
        String text = "Old a; // Old\nOld b; /* Old */ Old c;\n";
        CommentStyle.Code source = CommentStyle.SLASHES.codeOf(text);

        assertEquals("MuchLonger a; // Old\nMuchLonger b; /* Old */ MuchLonger c;\n",
                source.withComments(source.code().replace("Old", "MuchLonger")));
        assertEquals("X a; // Old\nX b; /* Old */ X c;\n", source.withComments(source.code().replace("Old", "X")));
    }

    @Test
    void aNoteEndsBeforeAWindowsLineEnd() {
        String text = "Old a; // note\r\nOld b;\r\n# no hash comment here\r\n";
        CommentStyle.Code slashes = CommentStyle.SLASHES.codeOf(text);
        CommentStyle.Code hash = CommentStyle.HASH.codeOf(text);

        assertEquals("// note", slashes.comments().get(0));
        assertEquals("# no hash comment here", hash.comments().get(0));
        assertEquals(text, slashes.withComments(slashes.code()));
        assertEquals(text, hash.withComments(hash.code()));
    }

    @Test
    void aTextThatUsesAMarksCharacterGetsOtherMarks() {
        String text = "String odd = \"" + (char) 0xE000 + (char) 0xE001 + "\"; // note\n";
        CommentStyle.Code source = CommentStyle.SLASHES.codeOf(text);

        assertEquals((char) 0xE002, source.open());
        assertEquals(text, source.withComments(source.code()));
    }

    private static String withoutMarks(CommentStyle.Code source) {
        return source.code().replaceAll(source.open() + "\\d+" + source.close(), "");
    }

    private static int count(String text, String word) {
        return text.split(word, -1).length - 1;
    }
}
