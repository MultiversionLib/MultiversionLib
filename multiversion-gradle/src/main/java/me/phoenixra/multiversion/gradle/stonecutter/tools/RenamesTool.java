package me.phoenixra.multiversion.gradle.stonecutter.tools;

import me.phoenixra.multiversion.gradle.stonecutter.tools.renames.RenamesList;
import org.gradle.api.provider.Property;
import org.jetbrains.annotations.NotNull;

public abstract class RenamesTool {
    private final RenamesList own = new RenamesList();

    public RenamesTool() {
        getIncludeBuiltIn().convention(true);
    }

    public abstract Property<@NotNull Boolean> getIncludeBuiltIn();

    public void clazz(String since, String oldName, String newName) {
        own.clazz(since, oldName, newName);
    }
    public void text(String since, String oldText, String newText) {
        own.text(since, oldText, newText);
    }

    public RenamesList toList() {
        RenamesList renames = getIncludeBuiltIn().get() ? RenamesList.builtInList() : new RenamesList();
        renames.addAll(own);
        return renames;
    }
}