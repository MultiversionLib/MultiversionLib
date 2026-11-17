package me.phoenixra.multiversion.gradle;


public class MultiversionExtension {
    /**
     * The facts about Minecraft {@code version}.
     */
    public MinecraftVersion minecraft(String version) {
        return MinecraftVersion.of(version);
    }
}
