package me.phoenixra.multiversion.gradle.stonecutter.tools.renames;

import me.phoenixra.multiversion.gradle.common.framework.version.McVersionInfo;
import org.gradle.api.GradleException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RenamesListTest {

    @Test
    void eachRenameFindsOnlyItsOwnForms() {
        RenamesList renames = new RenamesList();
        renames.clazz("1.21.2", "net.minecraft.world.item.UseAnim", "net.minecraft.world.item.ItemUseAnimation");
        renames.clazz("1.21.11", "net.minecraft.Util", "net.minecraft.util.Util");
        renames.clazz("26.2", "com.mojang.blaze3d.vertex.VertexFormat$Mode", "com.mojang.blaze3d.PrimitiveTopology");
        renames.text("26.2", "drawState().mode()", "drawState().primitiveTopology()");
        String newest = """
                import net.minecraft.world.item.ItemUseAnimation;
                import net.minecraft.util.Util;
                import com.mojang.blaze3d.PrimitiveTopology;
                ItemUseAnimation, net.minecraft.world.item.ItemUseAnimation, not ItemUseAnimations or MyItemUseAnimation
                Util, net.minecraft.util.Util, net/minecraft/util/Util, net.minecraft.util.Util.Inner, not net.minecraft.util.UtilX
                PrimitiveTopology, com/mojang/blaze3d/PrimitiveTopology, not a.PrimitiveTopology
                drawState().primitiveTopology()
                """;

        assertEquals(newest, renames.apply(newest, "26.2"));
        assertEquals("""
                import net.minecraft.world.item.UseAnim;
                import net.minecraft.Util;
                import com.mojang.blaze3d.vertex.VertexFormat.Mode;
                UseAnim, net.minecraft.world.item.UseAnim, not ItemUseAnimations or MyItemUseAnimation
                Util, net.minecraft.Util, net/minecraft/Util, net.minecraft.Util.Inner, not net.minecraft.util.UtilX
                Mode, com/mojang/blaze3d/vertex/VertexFormat$Mode, not a.PrimitiveTopology
                drawState().mode()
                """, renames.apply(newest, "1.20.1"));
    }

    @Test
    void aShortNameIsRenamedOnlyWhereItsClassIsImported() {
        RenamesList renames = clientInput();
        String facade = """
                import net.minecraft.client.player.ClientInput;

                class Facade {
                    // the keys are a net.minecraft.world.entity.player.Input
                    ClientInput input;
                }
                """;
        String before = """
                import net.minecraft.client.player.Input;

                class Facade {
                    // the keys are a net.minecraft.world.entity.player.Input
                    Input input;
                }
                """;
        assertEquals(before, renames.apply(facade, "1.21.1"));
        assertEquals(facade, renames.apply(before, "1.21.2"));

        // 1.21.2 also added a record named Input: a source that imports only the record keeps the name
        String keys = """
                import net.minecraft.world.entity.player.Input;

                class Keys {
                    Input keys;
                }
                """;
        assertEquals(keys, renames.apply(keys, "1.21.1"));
        assertEquals(keys, renames.apply(keys, "1.21.2"));
    }

    @Test
    void aShortNameIsFoundHoweverItIsUsed() {
        String newest = """
                import net.minecraft.client.player.ClientInput;
                import java.util.List;

                /** Uses {@link ClientInput#tick()}. @see ClientInput */
                class Shapes<T extends ClientInput> {
                    ClientInput[] array;
                    List<ClientInput> list;
                    Class<?> type = ClientInput.class;
                    Object cast = (ClientInput) array[0];
                    java.util.function.Supplier<ClientInput> make = ClientInput::new;
                    ClientInput.Inner nested;
                    void varargs(@Deprecated ClientInput... inputs) { }
                    // other words: MyClientInput ClientInputs clientInput ClientInput2 other.ClientInput a/ClientInput
                }
                """;
        String before = """
                import net.minecraft.client.player.Input;
                import java.util.List;

                /** Uses {@link ClientInput#tick()}. @see ClientInput */
                class Shapes<T extends Input> {
                    Input[] array;
                    List<Input> list;
                    Class<?> type = Input.class;
                    Object cast = (Input) array[0];
                    java.util.function.Supplier<Input> make = Input::new;
                    Input.Inner nested;
                    void varargs(@Deprecated Input... inputs) { }
                    // other words: MyClientInput ClientInputs clientInput ClientInput2 other.ClientInput a/ClientInput
                }
                """;

        assertEquals(before, clientInput().apply(newest, "1.21.1"));
        assertEquals(newest, clientInput().apply(before, "1.21.2"));
    }

    // Kotlin, Groovy and Scala sources: their imports end with the line, not with a semicolon
    @Test
    void aSourceWithoutSemicolonsFollowsItsImportsToo() {
        String newest = """
                package mod

                import net.minecraft.client.player.ClientInput

                class Keys(val input: ClientInput)
                """;
        String before = """
                package mod

                import net.minecraft.client.player.Input

                class Keys(val input: Input)
                """;

        assertEquals(before, clientInput().apply(newest, "1.21.1"));
        assertEquals(newest, clientInput().apply(before, "1.21.2"));
    }

    // an empty text would be found between any two characters, and so rewrite every source
    @Test
    void aRenameWithAnEmptyNameIsRefused() {
        RenamesList renames = new RenamesList();

        assertEquals("text(\"1.21\", \"gone\", \"\"): a rename needs both names. An empty one would be found between"
                        + " any two characters of every source.",
                assertThrows(GradleException.class, () -> renames.text("1.21", "gone", "")).getMessage());
        assertThrows(GradleException.class, () -> renames.text("1.21", "", "new"));
        assertThrows(GradleException.class, () -> renames.clazz("1.21", "", "a.New"));
        assertThrows(GradleException.class, () -> renames.clazz("1.21", "a.Old", ""));
        assertEquals("", renames.signature("26.3"));
    }

    // a class is written with dots and a nested one with $: in another form only some of its names would be found
    @Test
    void aClassInAnotherFormIsRefused() {
        RenamesList renames = new RenamesList();

        assertEquals("clazz(\"1.21\", \"a/b/Old\", \"a/b/New\"): a class is written with dots, and a nested class"
                        + " with $, as in a.b.Outer$Inner.",
                assertThrows(GradleException.class, () -> renames.clazz("1.21", "a/b/Old", "a/b/New")).getMessage());
        for (String name : new String[]{"La/b/Old;", "a.b.Old.", ".a.b.Old", "a..Old", "a b.Old", "a.b.Old<T>"}) {
            assertThrows(GradleException.class, () -> renames.clazz("1.21", name, "a.b.New"), name);
            assertThrows(GradleException.class, () -> renames.clazz("1.21", "a.b.Old", name), name);
        }
        renames.clazz("1.21", "Old", "a.b.Outer$Inner$Deeper");
        renames.text("1.21", "a/b (any text)", "c<d>");
    }

    // api.Thing is no tail of myapi.Thing, my.api.Thing or my/api/Thing. A descriptor's L may stand before it
    @Test
    void aFullNameIsNotFoundInsideALongerOne() {
        RenamesList renames = new RenamesList();
        renames.clazz("1.21", "api.Thing", "api.NewThing");
        String oldest = """
                api.Thing api/Thing Lapi/Thing; (ILapi/Thing;)V "/api/Thing.class" <api.Thing>
                myapi.Thing my.api.Thing my/api/Thing org.api.Thing$Part
                """;
        String newest = """
                api.NewThing api/NewThing Lapi/NewThing; (ILapi/NewThing;)V "/api/NewThing.class" <api.NewThing>
                myapi.Thing my.api.Thing my/api/Thing org.api.Thing$Part
                """;

        assertEquals(newest, renames.apply(oldest, "26.3"));
        assertEquals(oldest, renames.apply(newest, "1.20.1"));
    }

    // the longer name is looked for first, wherever the build declares it
    @Test
    void aNestedClassMayBeDeclaredAfterItsOuterClass() {
        RenamesList renames = new RenamesList();
        renames.clazz("1.21", "old.pkg.Thing", "newer.pkg.Thing");
        renames.clazz("1.21", "old.pkg.Thing$Part", "newer.pkg.Thing$Piece");
        String newest = "import newer.pkg.Thing;\nclass A { Thing t; Thing.Piece p; newer.pkg.Thing.Piece q;"
                + " Lnewer/pkg/Thing$Piece; }\n";
        String oldest = "import old.pkg.Thing;\nclass A { Thing t; Thing.Part p; old.pkg.Thing.Part q;"
                + " Lold/pkg/Thing$Part; }\n";

        assertEquals(oldest, renames.apply(newest, "1.20.1"));
        assertEquals(newest, renames.apply(oldest, "26.3"));
    }

    @Test
    void aRenameSinceWhatIsNoReleaseIsRefused() {
        String message = assertThrows(GradleException.class, () -> new RenamesList().clazz("soon", "a.Old", "a.New"))
                .getMessage();
        assertTrue(message.startsWith("clazz(\"soon\", \"a.Old\", \"a.New\"): \"soon\" is not a release version of"
                + " Minecraft."), message);
    }

    @Test
    void aTextWithoutImportsKeepsEveryShortName() {
        String json = "{\"key\": \"Capture Input\", \"class\": \"net.minecraft.client.player.Input\"}";

        assertEquals("{\"key\": \"Capture Input\", \"class\": \"net.minecraft.client.player.ClientInput\"}",
                clientInput().apply(json, "1.21.2"));
    }

    // the two other ways a source has a class by its short name
    @ParameterizedTest
    @ValueSource(strings = {"import net.minecraft.client.player.*;", "package net.minecraft.client.player;"})
    void aWholePackageBringsTheShortNameToo(String line) {
        assertEquals(line + "\nInput input;\n", clientInput().apply(line + "\nClientInput input;\n", "1.21.1"));
    }

    @Test
    void anImportOfTheOuterClassBringsANestedOne() {
        RenamesList renames = new RenamesList();
        renames.clazz("26.2", "a.Outer$Mode", "b.Topology");

        assertEquals("import a.Outer;\nTopology mode;\n", renames.apply("import a.Outer;\nOuter.Mode mode;\n", "26.2"));
    }

    @Test
    void aNestedClassImportedWithoutItsOuterClassGoesByItsOwnName() {
        RenamesList renames = RenamesList.builtInList();
        String newest = """
                import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;

                class Floor {
                    PrimitiveTopology mode = PrimitiveTopology.QUADS;
                }
                """;
        String oldest = """
                import com.mojang.blaze3d.vertex.VertexFormat.Mode;

                class Floor {
                    Mode mode = Mode.QUADS;
                }
                """;

        assertEquals(oldest, renames.apply(newest, "1.20.1"));
        assertEquals(newest, renames.apply(oldest, "26.3"));
        assertEquals(newest.replace("renderpearl.api.pipeline", "blaze3d"), renames.apply(oldest, "26.2"));
        assertEquals("import a.Outer.Mode;\nMode mode;\n",
                clazz("26.2", "a.Outer$Mode", "b.Topology").apply("import b.Topology;\nTopology mode;\n", "1.21.1"));
        assertEquals("import b.Topology;\nTopology mode;\n",
                clazz("26.2", "a.Outer$Mode", "b.Topology").apply("import a.Outer.Mode;\nMode mode;\n", "26.2"));

        // a wildcard import of the outer class's package brings Outer.Inner
        String packageNewest = "import com.mojang.blaze3d.vertex.*;\n" + newest;
        String packageOldest = "import com.mojang.blaze3d.vertex.*;\n"
                + oldest.replace("Mode mode = Mode.QUADS", "VertexFormat.Mode mode = VertexFormat.Mode.QUADS");
        assertEquals(packageOldest, renames.apply(packageNewest, "1.20.1"));
        assertEquals(packageNewest, renames.apply(packageOldest, "26.3"));
    }

    @Test
    void aTypeTheSourceDeclaresKeepsItsShortName() {
        RenamesList renames = RenamesList.builtInList();
        String newest = """
                import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
                import com.mojang.renderpearl.api.vertex.VertexFormat;

                class Floor {
                    enum Mode { ON }
                    Mode on = Mode.ON;
                    PrimitiveTopology mode = PrimitiveTopology.QUADS;
                }
                """;
        String oldest = """
                import com.mojang.blaze3d.vertex.VertexFormat.Mode;
                import com.mojang.blaze3d.vertex.VertexFormat;

                class Floor {
                    enum Mode { ON }
                    Mode on = Mode.ON;
                    VertexFormat.Mode mode = VertexFormat.Mode.QUADS;
                }
                """;

        assertEquals(oldest, renames.apply(newest, "1.20.1"));
        assertEquals(newest, renames.apply(oldest, "26.3"));
        String alone = newest.replace("import com.mojang.renderpearl.api.vertex.VertexFormat;\n", "");
        assertEquals(oldest.replace("import com.mojang.blaze3d.vertex.VertexFormat;\n", ""),
                renames.apply(alone, "1.20.1"));
    }

    // a shape from Visor: Mode's old outer class has moved too, by a rename of its own, and is no second VertexFormat
    @Test
    void aNestedClassComesBackWhenItsOuterClassMovedToo() {
        RenamesList renames = RenamesList.builtInList();
        String newest = """
                import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
                import com.mojang.renderpearl.api.vertex.VertexFormat;

                class Draw {
                    VertexFormat format;
                    PrimitiveTopology mode = PrimitiveTopology.QUADS;
                }
                """;
        String middle = """
                import com.mojang.blaze3d.PrimitiveTopology;
                import com.mojang.blaze3d.vertex.VertexFormat;

                class Draw {
                    VertexFormat format;
                    PrimitiveTopology mode = PrimitiveTopology.QUADS;
                }
                """;
        String oldest = """
                import com.mojang.blaze3d.vertex.VertexFormat.Mode;
                import com.mojang.blaze3d.vertex.VertexFormat;

                class Draw {
                    VertexFormat format;
                    VertexFormat.Mode mode = VertexFormat.Mode.QUADS;
                }
                """;

        assertEquals(oldest, renames.apply(newest, "1.20.1"));
        assertEquals(middle, renames.apply(newest, "26.2"));
        assertEquals(newest, renames.apply(oldest, "26.3"));
        assertEquals(newest, renames.apply(middle, "26.3"));
        assertEquals(middle, renames.apply(oldest, "26.2"));
        assertEquals(oldest, renames.apply(middle, "1.20.1"));
        // the outer class alone brings the nested one, under the name this version has for the outer class
        assertEquals("import com.mojang.renderpearl.api.vertex.VertexFormat;\nPrimitiveTopology mode;\n",
                renames.apply("import com.mojang.blaze3d.vertex.VertexFormat;\nVertexFormat.Mode mode;\n", "26.3"));
    }

    @Test
    void twoImportedClassesOfOneShortNameStopTheRename() {
        String both = """
                import net.minecraft.client.player.ClientInput;
                import net.minecraft.world.entity.player.Input;

                class Both {
                    ClientInput input;
                }
                """;

        IllegalStateException clash = assertThrows(IllegalStateException.class,
                () -> clientInput().apply(both, "1.21.1"));
        assertEquals("This source imports two classes that share a short name: net.minecraft.client.player.ClientInput"
                + " (net.minecraft.client.player.Input before 1.21.2) and net.minecraft.world.entity.player.Input."
                + " A rename can't tell them apart: write one of them with its full name, without an import.",
                clash.getMessage());
        // 1.21.2 has the text's names already: nothing to rename, so nothing to stop for
        assertEquals(both, clientInput().apply(both, "1.21.2"));
    }

    // the mod's own Input, in the package of the source: no import shows it, the build tells the rule which classes
    // the package has
    @Test
    void aClassOfTheSourcesOwnPackageWithThatShortNameStopsTheRename() {
        String both = """
                package mod;

                import net.minecraft.client.player.ClientInput;

                class Both {
                    Input mine;
                    ClientInput theirs;
                }
                """;
        Set<String> ownPackage = Set.of("mod.Both", "mod.Input");

        // before the rename the two would be one name, and after it "Input mine" would be read as the old name
        for (String version : new String[]{"1.21.1", "1.21.4"}) {
            IllegalStateException clash = assertThrows(IllegalStateException.class,
                    () -> clientInput().apply(both, version, ownPackage), version);
            assertEquals("This source uses two classes that share a short name: net.minecraft.client.player.ClientInput"
                    + " (net.minecraft.client.player.Input before 1.21.2) and mod.Input, a class of its own package."
                    + " A rename can't tell them apart: write the first with its full name here, without an import.",
                    clash.getMessage());
        }
        // a source of that package that doesn't use its Input is renamed as ever
        String one = both.replace("    Input mine;\n", "");
        assertEquals(one.replace("ClientInput", "Input"), clientInput().apply(one, "1.21.1", ownPackage));
        assertEquals(one, clientInput().apply(one, "1.21.4", ownPackage));
    }

    @Test
    void aCommentKeepsItsNames() {
        String newest = """
                import net.minecraft.client.player.ClientInput;

                /** Uses {@link ClientInput#tick()}. Was an Input before 1.21.2. */
                class Notes {
                    ClientInput input; // no Input any more
                    //? if <1.21.2 {
                    /*Input old = new net.minecraft.client.player.Input();
                    *///?}
                }
                """;
        String before = newest.replace("import net.minecraft.client.player.ClientInput;",
                "import net.minecraft.client.player.Input;").replace("    ClientInput input;", "    Input input;");

        assertEquals(before, clientInput().apply(newest, "1.21.1"));
        assertEquals(newest, clientInput().apply(before, "1.21.2"));
    }

    @Test
    void anImportInACommentBringsNoShortName() {
        String text = """
                //? if <1.21.2 {
                /*import net.minecraft.client.player.Input;
                *///?}

                class Keys {
                    Input keys;
                }
                """;

        assertEquals(text, clientInput().apply(text, "26.3"));
    }

    @Test
    void aFilesKindSaysWhatAComment() {
        String widener = "#accessible class net/minecraft/client/player/Input\n"
                + "accessible class net/minecraft/client/player/Input\n";

        assertEquals("#accessible class net/minecraft/client/player/Input\n"
                        + "accessible class net/minecraft/client/player/ClientInput\n",
                clientInput().apply(widener, "26.3", Set.of(), CommentStyle.HASH));
        assertEquals(widener.replace("Input", "ClientInput"),
                clientInput().apply(widener, "26.3", Set.of(), CommentStyle.NONE));
    }

    @Test
    void codeInTheNamesOfTwoVersionsAllGetsTheVersionsNames() {
        String mixed = "import net.minecraft.client.player.ClientInput;\n\nclass Mixed {\n    ClientInput now;\n"
                + "    Input before = new net.minecraft.client.player.Input();\n}\n";

        assertEquals(mixed.replace("Input before = new net.minecraft.client.player.Input()",
                "ClientInput before = new net.minecraft.client.player.ClientInput()"), clientInput().apply(mixed, "26.3"));
    }

    @Test
    void aSwitchThereAndBackShowsWhatItWouldChange() {
        String sound = "import net.minecraft.client.player.ClientInput;\n\nclass Sound {\n    ClientInput input;\n}\n";
        assertEquals(sound, clientInput().thereAndBack(sound, "1.21.1", "26.3", CommentStyle.SLASHES));

        String note = sound.replace("class Sound {", "class Sound {\n    // Input before 1.21.2");
        assertEquals(note, clientInput().thereAndBack(note, "1.21.1", "26.3", CommentStyle.SLASHES));

        String mixed = sound.replace("class Sound {", "class Sound {\n    Input before;");
        assertEquals(mixed.replace("Input before;", "ClientInput before;"),
                clientInput().thereAndBack(mixed, "1.21.1", "26.3", CommentStyle.SLASHES));
        assertEquals("Object was = net.minecraft.client.player.ClientInput.class;\n", clientInput().thereAndBack(
                "Object was = net.minecraft.client.player.Input.class;\n", "1.21.1", "26.3", CommentStyle.SLASHES));
    }

    // a source may be in the names of any one version: a branch without the version switched to stays behind
    @Test
    void aSourceComesBackWhenItsCodeIsInTheNamesOfOneVersion() {
        List<String> versions = List.of("1.21.1", "26.3");
        String newest = "import net.minecraft.client.player.ClientInput;\n\nclass Sound {\n    ClientInput input;\n}\n";
        String oldest = newest.replace("ClientInput", "Input");
        String note = newest.replace("class Sound {", "class Sound {\n    // Input before 1.21.2");
        String mixed = newest.replace("class Sound {", "class Sound {\n    Input before;");

        assertTrue(clientInput().comesBack(newest, "1.21.1", versions, CommentStyle.SLASHES));
        assertTrue(clientInput().comesBack(newest, "26.3", versions, CommentStyle.SLASHES));
        assertTrue(clientInput().comesBack(oldest, "26.3", versions, CommentStyle.SLASHES));
        assertTrue(clientInput().comesBack(note, "1.21.1", versions, CommentStyle.SLASHES));
        assertTrue(clientInput().comesBack(note, "26.3", versions, CommentStyle.SLASHES));
        assertFalse(clientInput().comesBack(mixed, "1.21.1", versions, CommentStyle.SLASHES));
        assertFalse(clientInput().comesBack(mixed, "26.3", versions, CommentStyle.SLASHES));
    }

    @Test
    void aClassThatMovedTwiceGoesStraightToTheVersionsName() {
        RenamesList renames = new RenamesList();
        renames.clazz("26.2", "a.Mode", "b.Topology");
        renames.clazz("26.3", "b.Topology", "c.Topology");

        assertEquals("a.Mode a/Mode", renames.apply("c.Topology c/Topology", "1.21.1"));
        assertEquals("b.Topology b/Topology", renames.apply("c.Topology c/Topology", "26.2"));
        assertEquals("c.Topology c/Topology", renames.apply("a.Mode a/Mode", "26.3"));
        assertEquals("import a.Mode;\nMode mode;\n", renames.apply("import c.Topology;\nTopology mode;\n", "1.21.1"));
        assertEquals("import c.Topology;\nTopology mode;\n", renames.apply("import a.Mode;\nMode mode;\n", "26.3"));
        assertEquals("""
                CLASS b.Topology > a.Mode
                CLASS c.Topology > a.Mode""", renames.signature("1.21.1"));
    }

    // 26.3 moved RenderPipeline to renderpearl, 26.4 moved it back
    @Test
    void aClassThatMovedBackHasItsNameOfEachVersion() {
        RenamesList renames = new RenamesList();
        renames.clazz("26.3", "a.Pipeline", "b.Pipeline");
        renames.clazz("26.4", "b.Pipeline", "a.Pipeline");

        for (String written : List.of("a.Pipeline a/Pipeline$Builder", "b.Pipeline b/Pipeline$Builder")) {
            assertEquals("a.Pipeline a/Pipeline$Builder", renames.apply(written, "26.2"), written);
            assertEquals("b.Pipeline b/Pipeline$Builder", renames.apply(written, "26.3"), written);
            assertEquals("a.Pipeline a/Pipeline$Builder", renames.apply(written, "26.4"), written);
        }
        assertEquals("import b.Pipeline;\nPipeline pipeline;\n", renames.apply("import a.Pipeline;\nPipeline pipeline;\n", "26.3"));
        assertEquals("import a.Pipeline;\nPipeline pipeline;\n", renames.apply("import b.Pipeline;\nPipeline pipeline;\n", "26.4"));
    }

    // the rename this version of the plugin was made for: 1.21.2 also has a record named Input
    @Test
    void theBuiltInListRenamesTheClientsInputAndLeavesTheRecord() {
        RenamesList renames = RenamesList.builtInList();
        String newest = """
                import net.minecraft.client.player.ClientInput;

                class Facade {
                    ClientInput input;
                    Object keys = new net.minecraft.world.entity.player.Input(true);
                }
                """;
        String before = """
                import net.minecraft.client.player.Input;

                class Facade {
                    Input input;
                    Object keys = new net.minecraft.world.entity.player.Input(true);
                }
                """;

        assertEquals(before, renames.apply(newest, "1.21.1"));
        assertEquals(newest, renames.apply(newest, "1.21.3"));
        assertEquals(newest, renames.apply(before, "1.21.3"));
    }

    @Test
    void theOldModeBecomesTheNewTopologyNotAMovedVertexFormat() {
        // Mode's full name starts with VertexFormat's, so Mode's move is looked for first
        assertEquals("com.mojang.renderpearl.api.pipeline.PrimitiveTopology com/mojang/renderpearl/api/pipeline/PrimitiveTopology",
                RenamesList.builtInList().apply("com.mojang.blaze3d.vertex.VertexFormat.Mode com/mojang/blaze3d/vertex/VertexFormat$Mode", "26.3"));
    }

    @Test
    void theBuiltInRenamesComeBackFromEveryVersion() {
        RenamesList renames = RenamesList.builtInList();
        List<McVersionInfo> known = List.copyOf(McVersionInfo.known());
        RenameRecord any = renames.iterator().next();
        assertNotEquals(namesIn(renames, any, known.get(0)), namesIn(renames, any, known.get(known.size() - 1)));

        for (RenameRecord rename : renames) {
            for (McVersionInfo from : known) {
                String text = namesIn(renames, rename, from);
                for (McVersionInfo to : known) {
                    assertEquals(text, renames.apply(renames.apply(text, to.version()), from.version()),
                            rename + " from " + from.version() + " to " + to.version() + " and back");
                }
            }
        }
    }

    // one source with every class of the list: a rename must not take another rename's class for a rival of its own
    @Test
    void aSourceWithEveryBuiltInClassComesBackFromEveryVersion() {
        RenamesList renames = RenamesList.builtInList();
        List<McVersionInfo> known = List.copyOf(McVersionInfo.known());

        for (McVersionInfo from : known) {
            StringBuilder imports = new StringBuilder();
            renames.forEach(rename -> imports.append(importIn(renames, rename, from)));
            SourceImports all = SourceImports.of(imports.toString());
            StringBuilder source = new StringBuilder();
            renames.forEach(rename -> source.append(namesIn(renames, rename, from, all)));
            String text = source.toString();
            for (McVersionInfo to : known) {
                assertEquals(text, renames.apply(renames.apply(text, to.version()), from.version()),
                        "from " + from.version() + " to " + to.version() + " and back");
            }
        }
    }

    /** A source that imports the rename's class and names it every way, in the names of one version. */
    private static String namesIn(RenamesList renames, RenameRecord rename, McVersionInfo minecraft) {
        return namesIn(renames, rename, minecraft, SourceImports.of(importIn(renames, rename, minecraft)));
    }

    private static String namesIn(RenamesList renames, RenameRecord rename, McVersionInfo minecraft,
                                  SourceImports imports) {
        String name = renames.nameIn(rename, minecraft.version());
        StringBuilder text = new StringBuilder(importIn(renames, rename, minecraft));
        rename.replacements(name).forEach(replacement -> text.append(replacement.name()).append('\n'));
        if (rename.hasShortName()) {
            text.append(rename.shortName(name, imports)).append('\n');
        }
        return text.toString();
    }

    private static String importIn(RenamesList renames, RenameRecord rename, McVersionInfo minecraft) {
        String name = renames.nameIn(rename, minecraft.version());
        return rename.type() == RenameRecord.Type.CLASS
                ? "import " + rename.replacements(name).get(0).name() + ";\n" : "";
    }

    private static RenamesList clientInput() {
        return clazz("1.21.2", "net.minecraft.client.player.Input", "net.minecraft.client.player.ClientInput");
    }

    private static RenamesList clazz(String since, String oldName, String newName) {
        RenamesList renames = new RenamesList();
        renames.clazz(since, oldName, newName);
        return renames;
    }
}
