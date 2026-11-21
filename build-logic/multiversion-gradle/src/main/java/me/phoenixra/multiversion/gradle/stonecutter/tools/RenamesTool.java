package me.phoenixra.multiversion.gradle.stonecutter.tools;

import me.phoenixra.multiversion.gradle.stonecutter.tools.renames.RenamesList;
import org.gradle.api.provider.Property;
import org.jetbrains.annotations.NotNull;

/**
 * The renames { } block: the build's own renames, after Minecraft's unless {@code includeBuiltIn = false}.
 */
public abstract class RenamesTool {
    private final RenamesList own = new RenamesList();

    public RenamesTool() {
        getIncludeBuiltIn().convention(true);
    }

    /** Whether Minecraft's renames come first. True unless set. */
    public abstract Property<@NotNull Boolean> getIncludeBuiltIn();

    public void clazz(String since, String oldName, String newName) {
        own.clazz(since, oldName, newName);
    }
    public void text(String since, String oldText, String newText) {
        own.text(since, oldText, newText);
    }

    /** Minecraft's renames unless turned off, then the build's own. */
    public RenamesList toList() {
        RenamesList renames = getIncludeBuiltIn().get() ? RenamesList.minecraft() : new RenamesList();
        renames.addAll(own);
        return renames;
    }
}