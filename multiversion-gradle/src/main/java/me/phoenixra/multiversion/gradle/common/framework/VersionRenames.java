package me.phoenixra.multiversion.gradle.common.framework;


@FunctionalInterface
public interface VersionRenames {
    String apply(String fileName, String text);
}
