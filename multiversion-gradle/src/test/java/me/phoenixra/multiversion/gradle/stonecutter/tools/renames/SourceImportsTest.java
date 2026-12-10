package me.phoenixra.multiversion.gradle.stonecutter.tools.renames;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SourceImportsTest {

    @Test
    void readsTheClassesAndThePackagesASourceHas() {
        SourceImports imports = SourceImports.of("""
                package p.own;

                import a.b.One;
                import a.b.Outer.Inner;
                import c.d.*;
                import static e.f.Helpers.help;
                //? if >=1.21.2 {
                /*import g.Late;
                *///?}

                class Source {
                }
                """);

        assertEquals(Set.of("a.b.One", "a.b.Outer.Inner", "g.Late"), imports.classes());
        assertEquals(Set.of("p.own", "c.d"), imports.packages());
    }

    @Test
    void findsAnImportHoweverItIsSpaced() {
        SourceImports imports = SourceImports.of(
                "import   a.b.One ;\nimport\tc.Two;\nimport java.util.List; import d.Three; // a note\n");

        assertEquals(Set.of("a.b.One", "c.Two", "java.util.List", "d.Three"), imports.classes());
    }

    // Kotlin, Groovy and Scala end an import with the line. A class imported under another name brings no short name
    @Test
    void readsImportsWithoutASemicolon() {
        SourceImports imports = SourceImports.of("""
                package p.own

                import a.b.One
                import c.d.*
                import e.f._
                import g.Renamed as Alias
                import static h.Helpers.help

                class Source
                """);

        assertEquals(Set.of("a.b.One"), imports.classes());
        assertEquals(Set.of("p.own", "c.d", "e.f"), imports.packages());
        assertEquals(Set.of("a.b.One", "c.Two"), SourceImports.of("import a.b.One\r\nimport c.Two\r\n").classes());
    }

    @Test
    void readsTheTypesASourceDeclares() {
        SourceImports imports = SourceImports.of("""
                class Source {
                    enum Mode { ON }
                    record Pair(int first) { }
                    @interface Marker { }
                    Class<?> type = Source.class;
                }
                interface Shape { }
                """);

        assertEquals(Set.of("Source", "Mode", "Pair", "Marker", "Shape"), imports.declared());
    }

    // some editors start a file with a byte order mark
    @Test
    void aByteOrderMarkDoesNotHideThePackage() {
        assertEquals(Set.of("p.own"), SourceImports.of("﻿package p.own;\n\nclass Source {\n}\n").packages());
    }

    @Test
    void aTextThatIsNoJavaSourceHasNone() {
        SourceImports imports = SourceImports.of("{\"text\": \"an important package of notes\"}\n");

        assertEquals(Set.of(), imports.classes());
        assertEquals(Set.of(), imports.packages());
    }
}
