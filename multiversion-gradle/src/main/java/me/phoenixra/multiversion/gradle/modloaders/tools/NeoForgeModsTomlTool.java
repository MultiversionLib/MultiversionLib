package me.phoenixra.multiversion.gradle.modloaders.tools;

import me.phoenixra.multiversion.gradle.common.framework.version.McVersionInfo;
import me.phoenixra.multiversion.gradle.common.framework.ResourcesTool;
import org.gradle.api.GradleException;
import org.gradle.api.Project;
import org.gradle.api.provider.Provider;
import org.gradle.api.tasks.AbstractCopyTask;

import javax.inject.Inject;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


public abstract class NeoForgeModsTomlTool extends ResourcesTool {
    public static final String FILE_SINCE = "1.20.5";
    public static final String TYPE_SINCE = "1.20.4";
    private static final Pattern TYPE = Pattern.compile("(\\s*)type\\s*=\\s*([\"'])(\\w+)\\2(.*)");
    private static final Pattern MANDATORY = Pattern.compile("\\s*mandatory\\s*=.*");

    @Inject
    public NeoForgeModsTomlTool(Project project) {
        super(project);
    }

    @Override
    protected void configureCopy(AbstractCopyTask copy, Provider<String> minecraftVersion) {
        copy.getInputs().property("multiversion.neoForgeModsToml",
                minecraftVersion.map(NeoForgeModsTomlTool::signature));
        copy.filesMatching("META-INF/mods.toml", file -> {
            throw new GradleException(file.getPath() + ": name it neoforge.mods.toml, as NeoForge does since "
                    + FILE_SINCE + ". The plugin will handle renames for older versions.");
        });
        copy.filesMatching("META-INF/neoforge.mods.toml", file -> {
            String version = minecraftVersion.get();
            file.filter(line -> lineIn(line, version));
            file.setName(fileNameIn(version));
        });
    }


    public static String fileNameIn(String version) {
        return McVersionInfo.compare(version, FILE_SINCE) < 0 ? "mods.toml" : "neoforge.mods.toml";
    }


    public static String lineIn(String line, String version) {
        if (MANDATORY.matcher(line).matches()) {
            throw new GradleException("neoforge.mods.toml: write type = \"required\" or \"optional\", as NeoForge does"
                    + " since " + TYPE_SINCE + ". The plugin writes mandatory for older versions.\n  " + line);
        }
        Matcher type = TYPE.matcher(line);
        if (!type.matches() || McVersionInfo.compare(version, TYPE_SINCE) >= 0) {
            return line;
        }
        return switch (type.group(3)) {
            case "required" -> type.group(1) + "mandatory = true" + type.group(4);
            case "optional" -> type.group(1) + "mandatory = false" + type.group(4);
            default -> throw new GradleException("neoforge.mods.toml: NeoForge before " + TYPE_SINCE
                    + " has no dependency type " + type.group(3) + ".\n  " + line);
        };
    }

    private static String signature(String version) {
        return fileNameIn(version) + (McVersionInfo.compare(version, TYPE_SINCE) < 0 ? ", mandatory" : ", type");
    }
}