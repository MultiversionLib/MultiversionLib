package me.phoenixra.multiversion.gradle;

import org.gradle.api.GradleException;

import java.util.*;


public enum ModLoaderType {
    FABRIC("fabric", false),
    FORGE("forge", true),
    NEOFORGE("neoforge", true);

    private String id;
    private boolean requirePackMcmeta;

    ModLoaderType(String id, boolean requirePackMcmeta){
        this.id = id;
        this.requirePackMcmeta = requirePackMcmeta;
    }

    public static ModLoaderType of(String loaderId) {
        try {
            return valueOf(loaderId.toUpperCase());
        } catch(Exception e) {
            throw new GradleException("The multiversion plugin doesn't know mod loader with id " + loaderId + " yet. It knows "
                    + Arrays.toString(values()) + ".");
        }
    }


    @Override
    public String toString() {
        return "Mod Loader: " + id;
    }
}
