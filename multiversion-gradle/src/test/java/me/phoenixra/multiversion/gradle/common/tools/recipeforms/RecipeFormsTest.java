package me.phoenixra.multiversion.gradle.common.tools.recipeforms;

import groovy.json.JsonSlurper;
import org.gradle.api.GradleException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RecipeFormsTest {
    private static final String RECIPE = "data/test/recipe/a.json";
    private static final String UNLOCK = "data/test/advancement/recipes/a.json";

    private static final String SHAPED = """
            {
                "type": "minecraft:crafting_shaped",
                "category": "equipment",
                "pattern": [
                    "T",
                    "S"
                ],
                "key": {
                    "T": "minecraft:string",
                    "S": "#minecraft:wooden_slabs"
                },
                "result": {
                    "id": "test:brush",
                    "count": 1
                }
            }
            """;

    private static final String HAS_STICKS = "{\"items\": [{\"items\": [\"minecraft:stick\"]}]}";
    private static final String HAS_THE_BRUSH = "{\"recipes\": \"test:brush\"}";

    private static String unlock(String hasTheIngredient, String hasTheRecipe) {
        return """
                {
                    "parent": "minecraft:recipes/root",
                    "criteria": {
                        "has_the_ingredient": {"trigger": "minecraft:inventory_changed", "conditions": %s},
                        "has_the_recipe": {"trigger": "minecraft:recipe_unlocked", "conditions": %s}
                    },
                    "requirements": [["has_the_ingredient", "has_the_recipe"]],
                    "rewards": {"recipes": ["test:brush"]}
                }
                """.formatted(hasTheIngredient, hasTheRecipe);
    }

    @Test
    void aShapedRecipeTakesTheFormOfEachVersion() {
        for (String version : List.of("1.21.3", "26.1.2", "26.3", "26.4")) {
            assertSame(SHAPED, RecipeForms.formIn(RECIPE, SHAPED, version));
        }
        String objects = SHAPED.replace("\"minecraft:string\"", "{\"item\": \"minecraft:string\"}")
                .replace("\"#minecraft:wooden_slabs\"", "{\"tag\": \"minecraft:wooden_slabs\"}");
        assertForm(objects, RECIPE, SHAPED, "1.21.1");
        assertForm(objects, RECIPE, SHAPED, "1.20.6");
        assertForm(objects.replace("\"id\"", "\"item\""), RECIPE, SHAPED, "1.20.4");
        assertForm(objects.replace("\"id\"", "\"item\""), RECIPE, SHAPED, "1.20.1");
    }

    @Test
    void aShapelessRecipesIngredientsBecomeObjectsBefore1_21_2() {
        String shapeless = """
                {"type": "crafting_shapeless", "ingredients": ["#c:ingots/iron", ["minecraft:red_dye", "minecraft:blue_dye"]],
                 "result": {"id": "test:palette"}}
                """;
        assertSame(shapeless, RecipeForms.formIn(RECIPE, shapeless, "1.21.3"));
        assertForm("""
                {"type": "crafting_shapeless", "ingredients": [{"tag": "c:ingots/iron"},
                 [{"item": "minecraft:red_dye"}, {"item": "minecraft:blue_dye"}]], "result": {"id": "test:palette"}}
                """, RECIPE, shapeless, "1.21.1");
    }

    @Test
    void aConvertedFileIsWrittenAsJsonWithItsKeysInOrder() {
        String converted = RecipeForms.formIn(RECIPE, SHAPED, "1.20.1");
        assertTrue(converted.contains("""
                    "result": {
                        "item": "test:brush",
                        "count": 1
                    }
                """), converted);
        assertTrue(converted.endsWith("}\n"), converted);
        assertTrue(RecipeForms.formIn(RECIPE, SHAPED.replace("minecraft:wooden_slabs", "c:planks/oak"), "1.20.1")
                .contains("\"c:planks/oak\""));
    }

    @Test
    void aResultAsItsIdAloneBecomesAnObjectBefore26_1() {
        String idAlone = "{\"type\": \"minecraft:crafting_shapeless\", \"ingredients\": [], \"result\": \"test:a\"}";
        assertSame(idAlone, RecipeForms.formIn(RECIPE, idAlone, "26.1.2"));
        assertForm(idAlone.replace("\"test:a\"", "{\"id\": \"test:a\"}"), RECIPE, idAlone, "1.21.11");
        assertForm(idAlone.replace("\"test:a\"", "{\"item\": \"test:a\"}"), RECIPE, idAlone, "1.20.4");
    }

    @Test
    void anUnlockNamesItsOneRecipeInRecipeBefore26_3() {
        String unlock = unlock(HAS_STICKS, HAS_THE_BRUSH);
        assertSame(unlock, RecipeForms.formIn(UNLOCK, unlock, "26.3"));
        String old = unlock(HAS_STICKS, "{\"recipe\": \"test:brush\"}");
        assertForm(old, UNLOCK, unlock, "26.2");
        assertForm(old, UNLOCK, unlock, "1.20.1");
        assertForm(old, UNLOCK, unlock(HAS_STICKS, "{\"recipes\": [\"test:brush\"]}"), "26.2");
    }

    @Test
    void beforeOneRecipeACriterionManyStopTheBuild() {
        for (String recipes : List.of("[\"test:a\", \"test:b\"]", "\"#test:brushes\"", "[]")) {
            String unlock = unlock(HAS_STICKS, "{\"recipes\": " + recipes + "}");
            assertSame(unlock, RecipeForms.formIn(UNLOCK, unlock, "26.3"));
            assertMessage(UNLOCK + ": Minecraft 26.2 unlocks by one recipe, so it can't name ",
                    () -> RecipeForms.formIn(UNLOCK, unlock, "26.2"));
        }
    }

    @Test
    void anItemPredicatesOneIdOrTagBecomesAListOrATagBefore1_20_5() {
        String hasItems = """
                {"criteria": {"has": {"trigger": "inventory_changed", "conditions": {"items": [
                    {"items": "#minecraft:wool"}, {"items": "minecraft:stick"}, {"items": ["minecraft:paper"]}]}}}}
                """;
        assertSame(hasItems, RecipeForms.formIn(UNLOCK, hasItems, "1.20.6"));
        assertForm("""
                {"criteria": {"has": {"trigger": "inventory_changed", "conditions": {"items": [
                    {"tag": "minecraft:wool"}, {"items": ["minecraft:stick"]}, {"items": ["minecraft:paper"]}]}}}}
                """, UNLOCK, hasItems, "1.20.4");
    }

    @Test
    void anOldFormInTheSourcesStopsTheBuild() {
        for (String version : List.of("1.20.1", "26.3")) {
            assertMessage(RECIPE + ": write the result's item as \"id\", as Minecraft 1.20.5 does. The plugin writes"
                    + " the old form for older versions.",
                    () -> RecipeForms.formIn(RECIPE, SHAPED.replace("\"id\"", "\"item\""), version));
            assertMessage("write an ingredient as an item id, a #tag or a list of ids, as Minecraft 1.21.2 does.",
                    () -> RecipeForms.formIn(RECIPE, SHAPED.replace("\"minecraft:string\"",
                            "{\"item\": \"minecraft:string\"}"), version));
            assertMessage("write an ingredient as an item id, a #tag or a list of ids, as Minecraft 1.21.2 does.",
                    () -> RecipeForms.formIn(RECIPE, SHAPED.replace("\"minecraft:string\"",
                            "[{\"tag\": \"minecraft:wool\"}]"), version));
            assertMessage(UNLOCK + ": name the recipe in \"recipes\", as Minecraft 26.3 does.",
                    () -> RecipeForms.formIn(UNLOCK, unlock(HAS_STICKS, "{\"recipe\": \"test:brush\"}"), version));
            assertMessage("write a tag as \"items\": \"#<tag>\", as Minecraft 1.20.5 does.",
                    () -> RecipeForms.formIn(UNLOCK, unlock("{\"items\": [{\"tag\": \"minecraft:wool\"}]}",
                            HAS_THE_BRUSH), version));
        }
    }

    // its form may have changed too, and the plugin can't tell how
    @Test
    void beforeTheNewestFormsWhatThePluginDoesNotKnowStopsTheBuild() {
        String smelting = "{\"type\": \"minecraft:smelting\", \"ingredient\": \"minecraft:beef\", \"result\": "
                + "{\"id\": \"minecraft:cooked_beef\"}}";
        String components = SHAPED.replace("\"count\": 1", "\"count\": 1, \"components\": {}");
        String tick = "{\"criteria\": {\"t\": {\"trigger\": \"minecraft:tick\", \"conditions\": {}}}}";
        String player = unlock(HAS_STICKS, "{\"recipes\": \"test:brush\", \"player\": []}");
        String slots = unlock("{\"slots\": {}, \"items\": [{\"items\": [\"minecraft:stick\"]}]}", HAS_THE_BRUSH);
        String count = unlock("{\"items\": [{\"items\": [\"minecraft:stick\"], \"count\": 2}]}", HAS_THE_BRUSH);
        for (String[] file : List.of(
                new String[]{RECIPE, smelting, "crafting_shaped and crafting_shapeless recipes only, so it can't write"
                        + " minecraft:smelting for Minecraft 26.2."},
                new String[]{RECIPE, components, "a crafting result's \"id\" and \"count\" only, so it can't write"
                        + " \"components\" for Minecraft 26.2."},
                new String[]{UNLOCK, tick, "the recipe_unlocked and inventory_changed criteria only, so it can't write"
                        + " minecraft:tick for Minecraft 26.2."},
                new String[]{UNLOCK, player, "a recipe_unlocked criterion's \"recipes\" only, so it can't write"
                        + " \"player\" for Minecraft 26.2."},
                new String[]{UNLOCK, slots, "an inventory_changed criterion's \"items\" only, so it can't write"
                        + " \"slots\" for Minecraft 26.2."},
                new String[]{UNLOCK, count, "an item predicate's \"items\" only, so it can't write \"count\" for"
                        + " Minecraft 26.2."})) {
            assertSame(file[1], RecipeForms.formIn(file[0], file[1], "26.3"));
            assertMessage(file[0] + ": the plugin knows the older forms of " + file[2],
                    () -> RecipeForms.formIn(file[0], file[1], "26.2"));
        }
    }

    @Test
    void typesAndTriggersOfOtherNamespacesStayAsWritten() {
        String recipe = "{\"type\": \"test:mixing\", \"key\": {\"a\": {\"item\": \"x\"}}, \"result\": {\"item\": \"y\"}}";
        String unlock = "{\"criteria\": {\"p\": {\"trigger\": \"test:painted\", \"conditions\": {\"recipe\": \"x\"}}}}";
        assertSame(recipe, RecipeForms.formIn(RECIPE, recipe, "1.20.1"));
        assertSame(unlock, RecipeForms.formIn(UNLOCK, unlock, "1.20.1"));
    }

    @Test
    void otherFilesStayAsWritten() {
        for (String path : List.of("data/test/loot_table/a.json", "data/test/advancement/story/a.json",
                "data/test/advancement/a.json", "assets/test/recipe/a.json", "data/test/recipe/a.txt",
                "data/recipe/a.json")) {
            assertNull(RecipeForms.kindOf(path), path);
            assertSame("no json", RecipeForms.formIn(path, "no json", "1.20.1"));
        }
    }

    @Test
    void recipesAndUnlocksAreFoundByTheirFolders() {
        for (String path : List.of(RECIPE, "data/test/recipes/a.json", "data/test/recipe/tools/a.json")) {
            assertEquals(RecipeForms.Kind.RECIPE, RecipeForms.kindOf(path), path);
        }
        for (String path : List.of(UNLOCK, "data/test/advancements/recipes/a.json",
                "data/test/advancement/recipes/tools/a.json")) {
            assertEquals(RecipeForms.Kind.UNLOCK, RecipeForms.kindOf(path), path);
        }
    }

    @Test
    void aFileThatIsNoJsonObjectStopsTheBuild() {
        assertMessage(RECIPE + ": ", () -> RecipeForms.formIn(RECIPE, "{\"type\": ", "26.3"));
        assertMessage(RECIPE + ": a recipe or an advancement is a JSON object.",
                () -> RecipeForms.formIn(RECIPE, "[]", "26.3"));
    }

    @Test
    void theSourcesUseTheFormsOf26_3() {
        assertEquals("26.3", RecipeFormChange.newest());
        for (RecipeFormChange change : RecipeFormChange.values()) {
            assertTrue(change.isIn("26.3"), change.toString());
            assertFalse(change.isIn("1.20.1"), change.toString());
        }
    }

    @Test
    void theSignatureChangesWithTheVersion() {
        assertNotEquals(RecipeForms.signature("26.2"), RecipeForms.signature("26.3"));
        for (RecipeFormChange change : RecipeFormChange.values()) {
            assertTrue(RecipeForms.signature("1.20.1").contains(change.toString()), change.toString());
            assertFalse(RecipeForms.signature("26.3").contains(change.toString()), change.toString());
        }
    }

    private static void assertForm(String expected, String path, String source, String version) {
        assertEquals(json(expected), json(RecipeForms.formIn(path, source, version)), version);
    }

    private static Object json(String text) {
        return new JsonSlurper().parseText(text);
    }

    private static void assertMessage(String part, Executable executable) {
        GradleException e = assertThrows(GradleException.class, executable);
        assertTrue(e.getMessage().contains(part), e.getMessage());
    }
}
