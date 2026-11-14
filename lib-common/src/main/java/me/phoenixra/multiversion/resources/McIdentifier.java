package me.phoenixra.multiversion.resources;

import net.minecraft.resources.Identifier;

/**
 * Cross-version facade over {@link Identifier}.
 */
public final class McIdentifier {
    private McIdentifier() {
    }

    /**
     * The identifier {@code namespace:path}.
     */
    public static Identifier fromNamespaceAndPath(String namespace, String path) {
        //? if >=1.21 {
        return Identifier.fromNamespaceAndPath(namespace, path);
        //?} else {
        /*return new Identifier(namespace, path);
        *///?}
    }
}
