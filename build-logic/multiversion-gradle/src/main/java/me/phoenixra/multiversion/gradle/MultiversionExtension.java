package me.phoenixra.multiversion.gradle;

import me.phoenixra.multiversion.gradle.common.CommonTools;
import me.phoenixra.multiversion.gradle.modloaders.ModLoaderTools;
import me.phoenixra.multiversion.gradle.stonecutter.StonecutterTools;
import org.gradle.api.Project;
import org.gradle.api.provider.Property;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import javax.inject.Inject;

public abstract class MultiversionExtension {

    private final Project project;
    private CommonTools commonTools;
    private ModLoaderTools modLoaderTools;
    private StonecutterTools stonecutterTools;

    @Inject
    public MultiversionExtension(Project project) {
        this.project = project;
    }

    /**
     * Property for project's Minecraft version
     */
    public abstract Property<@NotNull String> getMinecraftVersion();

    /**
     * Property for project's Mod loader
     */
    public abstract Property<@NonNull ModLoaderType> getModLoader();


    /**
     * Get Info about current project's Minecraft version
     */
    public McVersionInfo getMinecraftInfo() {
        return McVersionInfo.of(getMinecraftVersion().get());
    }

    /**
     * Get Info about specified Minecraft version
     */
    public McVersionInfo getMinecraftInfoOf(String version) {
        return McVersionInfo.of(version);
    }


    /**
     * Get Common tools
     */
    public CommonTools getCommonTools(){
        if(commonTools == null){
            this.commonTools = project.getObjects().newInstance(CommonTools.class);
        }
        return commonTools;
    }

    /**
     * Get Mod Loader tools
     */
    public ModLoaderTools getModLoaderTools(){
        if(modLoaderTools == null){
            this.modLoaderTools = project.getObjects().newInstance(ModLoaderTools.class);
        }
        return modLoaderTools;
    }

    /**
     * Get Stonecutter tools
     */
    public StonecutterTools getStonecutterTools(){
        if(stonecutterTools == null){
            this.stonecutterTools = project.getObjects().newInstance(StonecutterTools.class);
        }
        return stonecutterTools;
    }

}
