package me.phoenixra.multiversion.gradle.modloaders;

import me.phoenixra.multiversion.gradle.common.framework.ResourcesTool;
import me.phoenixra.multiversion.gradle.modloaders.tools.NeoForgeModsTomlTool;
import me.phoenixra.multiversion.gradle.modloaders.tools.PackMcmetaTool;
import org.gradle.api.Action;
import org.gradle.api.Project;

import javax.inject.Inject;

/**
 * API for Mod Loader tools (Intended for usage in mod loader modules)
 */
public class ModLoaderTools {
    private final Project project;
    private PackMcmetaTool packMcmeta;
    private NeoForgeModsTomlTool neoForgeModsToml;

    @Inject
    public ModLoaderTools(Project project) {
        this.project = project;
    }

    /**
     * Writes the mod's pack.mcmeta into processResources.
     */
    public void packMcmeta(Action<? super PackMcmetaTool> action) {
        if (packMcmeta == null) {
            packMcmeta = ResourcesTool.create(project, PackMcmetaTool.class);
        }
        action.execute(packMcmeta);
    }

    /**
     * Writes NeoForge's metadata as each version reads it.
     */
    public void neoForgeModsToml(Action<? super NeoForgeModsTomlTool> action) {
        if (neoForgeModsToml == null) {
            neoForgeModsToml = ResourcesTool.create(project, NeoForgeModsTomlTool.class);
        }
        action.execute(neoForgeModsToml);
    }
}
