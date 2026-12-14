package me.phoenixra.multiversion.gradle.common.tools.recipeforms;

import me.phoenixra.multiversion.gradle.common.framework.version.McVersionInfo;

import java.util.Arrays;


public enum RecipeFormChange {
    RESULT_ID("1.20.5", "a crafting result names its item \"id\", before it \"item\""),
    PREDICATE_ITEMS("1.20.5", "an item predicate's \"items\" takes one id or a #tag, before it a list of ids,"
            + " and a tag was \"tag\""),
    INGREDIENT_IDS("1.21.2", "an ingredient is an item id, a #tag or a list of ids, before it an object"),
    RESULT_ID_ALONE("26.1", "a crafting result may be its item id alone, before it an object"),
    UNLOCK_RECIPES("26.3", "recipe_unlocked names \"recipes\", before it one \"recipe\"");

    private final String since;
    private final String description;

    RecipeFormChange(String since, String description) {
        this.since = since;
        this.description = description;
    }

    public String since() {
        return since;
    }

    public boolean isIn(String version) {
        return McVersionInfo.compare(version, since) >= 0;
    }

    /**
     * The version of the newest change: the forms the sources use
     */
    public static String newest() {
        return Arrays.stream(values()).map(RecipeFormChange::since).max(McVersionInfo::compare).orElseThrow();
    }

    @Override
    public String toString() {
        return since + ": " + description;
    }
}
