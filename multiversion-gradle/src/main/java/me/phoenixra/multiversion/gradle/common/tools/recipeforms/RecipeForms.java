package me.phoenixra.multiversion.gradle.common.tools.recipeforms;

import groovy.json.JsonException;
import groovy.json.JsonOutput;
import groovy.json.JsonSlurper;
import me.phoenixra.multiversion.gradle.common.framework.version.McVersionInfo;
import org.gradle.api.GradleException;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static me.phoenixra.multiversion.gradle.common.tools.recipeforms.RecipeFormChange.INGREDIENT_IDS;
import static me.phoenixra.multiversion.gradle.common.tools.recipeforms.RecipeFormChange.PREDICATE_ITEMS;
import static me.phoenixra.multiversion.gradle.common.tools.recipeforms.RecipeFormChange.RESULT_ID;
import static me.phoenixra.multiversion.gradle.common.tools.recipeforms.RecipeFormChange.RESULT_ID_ALONE;
import static me.phoenixra.multiversion.gradle.common.tools.recipeforms.RecipeFormChange.UNLOCK_RECIPES;


public final class RecipeForms {
    public static final String SHAPED = "minecraft:crafting_shaped";
    public static final String SHAPELESS = "minecraft:crafting_shapeless";
    public static final String RECIPE_UNLOCKED = "minecraft:recipe_unlocked";
    public static final String INVENTORY_CHANGED = "minecraft:inventory_changed";
    private static final String NEWEST = RecipeFormChange.newest();

    private RecipeForms() {
    }

    public enum Kind {
        RECIPE, UNLOCK
    }


    public static @Nullable Kind kindOf(String path) {
        String[] parts = path.split("/");
        if (parts.length < 4 || !parts[0].equals("data") || !path.endsWith(".json")) {
            return null;
        }
        if (parts[2].equals("recipe") || parts[2].equals("recipes")) {
            return Kind.RECIPE;
        }
        boolean advancement = parts[2].equals("advancement") || parts[2].equals("advancements");
        return advancement && parts.length >= 5 && parts[3].equals("recipes") ? Kind.UNLOCK : null;
    }


    public static String formIn(String path, String json, String version) {
        Kind kind = kindOf(path);
        if (kind == null) {
            return json;
        }
        Map<String, Object> file = parse(path, json);
        In in = new In(path, version);
        boolean changed = kind == Kind.RECIPE ? recipeIn(in, file) : unlockIn(in, file);
        return changed ? JsonOutput.prettyPrint(JsonOutput.toJson(file)) + "\n" : json;
    }

    public static String signature(String version) {
        StringBuilder signature = new StringBuilder("Minecraft " + version + ", the sources in the forms of " + NEWEST
                + "\nwrites " + List.of(SHAPED, SHAPELESS, RECIPE_UNLOCKED, INVENTORY_CHANGED));
        for (RecipeFormChange change : RecipeFormChange.values()) {
            if (!change.isIn(version)) {
                signature.append('\n').append(change);
            }
        }
        return signature.toString();
    }

    private static boolean recipeIn(In in, Map<String, Object> recipe) {
        String type = idOf(recipe.get("type"));
        if (!SHAPED.equals(type) && !SHAPELESS.equals(type)) {
            if (isMinecrafts(type) && !in.isNewest()) {
                throw in.unknown("crafting_shaped and crafting_shapeless recipes", type);
            }
            return false;
        }
        boolean changed = false;
        if (recipe.get("key") instanceof Map<?, ?> key) {
            Map<String, Object> symbols = asObject(key);
            for (String symbol : new ArrayList<>(symbols.keySet())) {
                Object ingredient = ingredientIn(in, symbols.get(symbol));
                changed |= ingredient != symbols.get(symbol);
                symbols.put(symbol, ingredient);
            }
        }
        if (recipe.get("ingredients") instanceof List<?> list) {
            List<Object> ingredients = asList(list);
            for (int i = 0; i < ingredients.size(); i++) {
                Object ingredient = ingredientIn(in, ingredients.get(i));
                changed |= ingredient != ingredients.get(i);
                ingredients.set(i, ingredient);
            }
        }
        if (recipe.containsKey("result")) {
            Object result = resultIn(in, recipe.get("result"));
            changed |= result != recipe.get("result");
            recipe.put("result", result);
        }
        return changed;
    }

    private static Object ingredientIn(In in, Object ingredient) {
        if (ingredient instanceof Map<?, ?> || ingredient instanceof List<?> list && list.stream().anyMatch(Map.class::isInstance)) {
            throw in.oldForm(INGREDIENT_IDS, "write an ingredient as an item id, a #tag or a list of ids");
        }
        if (in.has(INGREDIENT_IDS)) {
            return ingredient;
        }
        if (ingredient instanceof List<?> list) {
            return list.stream().map(RecipeForms::ingredientObject).collect(Collectors.toList());
        }
        return ingredientObject(ingredient);
    }

    private static Map<String, Object> ingredientObject(Object id) {
        String text = String.valueOf(id);
        return text.startsWith("#") ? Map.of("tag", text.substring(1)) : Map.of("item", text);
    }

    private static Object resultIn(In in, Object result) {
        if (result instanceof Map<?, ?> map) {
            Map<String, Object> object = asObject(map);
            if (object.containsKey("item")) {
                throw in.oldForm(RESULT_ID, "write the result's item as \"id\"");
            }
            knowsOnly(in, object, Set.of("id", "count"), "a crafting result's \"id\" and \"count\"");
            return in.has(RESULT_ID) ? result : renamed(object, "id", "item", object.get("id"));
        }
        if (in.has(RESULT_ID_ALONE)) {
            return result;
        }
        Map<String, Object> object = new LinkedHashMap<>();
        object.put(in.has(RESULT_ID) ? "id" : "item", result);
        return object;
    }

    private static boolean unlockIn(In in, Map<String, Object> advancement) {
        if (!(advancement.get("criteria") instanceof Map<?, ?> criteria)) {
            return false;
        }
        boolean changed = false;
        for (Object value : criteria.values()) {
            if (!(value instanceof Map<?, ?> map)) {
                continue;
            }
            Map<String, Object> criterion = asObject(map);
            String trigger = idOf(criterion.get("trigger"));
            if (!(criterion.get("conditions") instanceof Map<?, ?> conditions)) {
                continue;
            }
            if (RECIPE_UNLOCKED.equals(trigger)) {
                changed |= recipeUnlockedIn(in, criterion, asObject(conditions));
            } else if (INVENTORY_CHANGED.equals(trigger)) {
                changed |= inventoryChangedIn(in, asObject(conditions));
            } else if (isMinecrafts(trigger) && !in.isNewest()) {
                throw in.unknown("the recipe_unlocked and inventory_changed criteria", trigger);
            }
        }
        return changed;
    }

    private static boolean recipeUnlockedIn(In in, Map<String, Object> criterion, Map<String, Object> conditions) {
        if (conditions.containsKey("recipe")) {
            throw in.oldForm(UNLOCK_RECIPES, "name the recipe in \"recipes\"");
        }
        knowsOnly(in, conditions, Set.of("recipes"), "a recipe_unlocked criterion's \"recipes\"");
        if (in.has(UNLOCK_RECIPES) || !conditions.containsKey("recipes")) {
            return false;
        }
        Object recipes = conditions.get("recipes");
        Object recipe = recipes instanceof List<?> list && list.size() == 1 ? list.get(0) : recipes;
        if (!(recipe instanceof String id) || id.startsWith("#")) {
            throw new GradleException(in.path() + ": Minecraft " + in.version() + " unlocks by one recipe, so it can't"
                    + " name " + JsonOutput.toJson(recipes) + ": give each recipe a criterion of its own.");
        }
        criterion.put("conditions", renamed(conditions, "recipes", "recipe", id));
        return true;
    }

    private static boolean inventoryChangedIn(In in, Map<String, Object> conditions) {
        knowsOnly(in, conditions, Set.of("items"), "an inventory_changed criterion's \"items\"");
        if (!(conditions.get("items") instanceof List<?> list)) {
            return false;
        }
        List<Object> predicates = asList(list);
        boolean changed = false;
        for (int i = 0; i < predicates.size(); i++) {
            if (!(predicates.get(i) instanceof Map<?, ?> map)) {
                continue;
            }
            Map<String, Object> predicate = asObject(map);
            if (predicate.containsKey("tag")) {
                throw in.oldForm(PREDICATE_ITEMS, "write a tag as \"items\": \"#<tag>\"");
            }
            knowsOnly(in, predicate, Set.of("items"), "an item predicate's \"items\"");
            if (!in.has(PREDICATE_ITEMS) && predicate.get("items") instanceof String id) {
                predicates.set(i, id.startsWith("#") ? Map.of("tag", id.substring(1)) : Map.of("items", List.of(id)));
                changed = true;
            }
        }
        return changed;
    }

    private static void knowsOnly(In in, Map<String, Object> object, Set<String> known, String what) {
        if (in.isNewest()) {
            return;
        }
        for (String key : object.keySet()) {
            if (!known.contains(key)) {
                throw in.unknown(what, "\"" + key + "\"");
            }
        }
    }

    /**
     * The object with one key renamed in its place, holding {@code value}
     */
    private static Map<String, Object> renamed(Map<String, Object> object, String key, String newKey, Object value) {
        Map<String, Object> renamed = new LinkedHashMap<>();
        object.forEach((name, old) -> {
            if (name.equals(key)) {
                renamed.put(newKey, value);
            } else {
                renamed.put(name, old);
            }
        });
        return renamed;
    }

    /**
     * A type's or a trigger's full id: without a namespace it is Minecraft's
     */
    private static @Nullable String idOf(Object value) {
        if (!(value instanceof String id)) {
            return null;
        }
        return id.contains(":") ? id : "minecraft:" + id;
    }

    private static boolean isMinecrafts(@Nullable String id) {
        return id != null && id.startsWith("minecraft:");
    }

    private static Map<String, Object> parse(String path, String json) {
        Object parsed;
        try {
            parsed = new JsonSlurper().parseText(json);
        } catch (JsonException | IllegalArgumentException e) {
            throw new GradleException(path + ": " + e.getMessage(), e);
        }
        if (parsed instanceof Map<?, ?> map) {
            return asObject(map);
        }
        throw new GradleException(path + ": a recipe or an advancement is a JSON object.");
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asObject(Map<?, ?> map) {
        return (Map<String, Object>) map;
    }

    @SuppressWarnings("unchecked")
    private static List<Object> asList(List<?> list) {
        return (List<Object>) list;
    }

    /**
     * A file of the sources, read for a version
     */
    private record In(String path, String version) {

        boolean has(RecipeFormChange change) {
            return change.isIn(version);
        }

        boolean isNewest() {
            return McVersionInfo.compare(version, NEWEST) >= 0;
        }

        GradleException oldForm(RecipeFormChange change, String newForm) {
            return new GradleException(path + ": " + newForm + ", as Minecraft " + change.since() + " does. The plugin"
                    + " writes the old form for older versions.");
        }

        GradleException unknown(String known, String what) {
            return new GradleException(path + ": the plugin knows the older forms of " + known + " only, so it can't"
                    + " write " + what + " for Minecraft " + version + ".");
        }
    }
}
