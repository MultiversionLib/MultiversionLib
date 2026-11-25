package me.phoenixra.multiversion.core.resources;

import me.phoenixra.multiversion.framework.Facade;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

/**
 * Cross-version facade over {@link Identifier}.
 */
@Facade
public final class McIdentifier {
    private McIdentifier() {
    }

    /**
     * The identifier {@code namespace:path}.
     * Throws an exception when pattern is incorrect
     */
    public static Identifier fromNamespaceAndPath(String namespace, String path) {
        //? if >=1.21 {
        return Identifier.fromNamespaceAndPath(namespace, path);
        //?} else {
        /*return new ResourceLocation(namespace, path);
        *///?}
    }

    /**
     * Same as {@link #fromNamespaceAndPath(String, String)}, but null instead of throwing.
     */
    @Nullable
    public static Identifier tryBuild(String namespace, String path) {
        return Identifier.tryBuild(namespace, path);
    }

    /**
     * The identifier written as {@code namespace:path}, or as {@code path} for the {@code minecraft} namespace.
     * Throws an exception when pattern is incorrect
     */
    public static Identifier parse(String location) {
        //? if >=1.21 {
        return Identifier.parse(location);
        //?} else {
        /*return new ResourceLocation(location);
        *///?}
    }

    /**
     * Same as {@link #parse(String)}, but null instead of throwing.
     */
    @Nullable
    public static Identifier tryParse(String location) {
        return Identifier.tryParse(location);
    }

    /**
     * The identifier {@code minecraft:path}.
     * Throws when the path has a character paths don't allow.
     */
    public static Identifier withDefaultNamespace(String path) {
        //? if >=1.21 {
        return Identifier.withDefaultNamespace(path);
        //?} else {
        /*return new ResourceLocation(ResourceLocation.DEFAULT_NAMESPACE, path);
        *///?}
    }
}
