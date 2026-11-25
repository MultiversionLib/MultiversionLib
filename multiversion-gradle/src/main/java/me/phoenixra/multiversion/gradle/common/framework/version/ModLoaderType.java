package me.phoenixra.multiversion.gradle.common.framework.version;

import org.gradle.api.GradleException;

import java.util.*;


public enum ModLoaderType {
    FABRIC("fabric"),
    FORGE("forge"),
    NEOFORGE("neoforge");

    private final String id;

    ModLoaderType(String id){
        this.id = id;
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
