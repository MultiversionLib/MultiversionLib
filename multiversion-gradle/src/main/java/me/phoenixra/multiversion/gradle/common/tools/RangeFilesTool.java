package me.phoenixra.multiversion.gradle.common.tools;

import me.phoenixra.multiversion.gradle.MultiversionExtension;
import me.phoenixra.multiversion.gradle.MultiversionSettingsPlugin;
import me.phoenixra.multiversion.gradle.common.framework.version.McVersionInfo;
import me.phoenixra.multiversion.gradle.common.framework.PropertiesFile;
import me.phoenixra.multiversion.gradle.common.framework.StonecutterInfo;
import me.phoenixra.multiversion.gradle.common.framework.version.VersionRange;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.Project;
import org.gradle.api.file.FileTreeElement;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.specs.Spec;
import org.gradle.api.tasks.AbstractCopyTask;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.SourceSet;
import org.gradle.api.tasks.SourceSetContainer;
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.TaskProvider;
import org.gradle.api.tasks.compile.JavaCompile;
import org.gradle.work.DisableCachingByDefault;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.inject.Inject;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;


public abstract class RangeFilesTool {
    public static final String FOLDER = "multiversion";
    private static final String CONDITION = "//? if ";
    private static final String OPEN = " {";
    private static final String CLOSE = "//?}";
    private static final String CLOSE_COMMENTED = "*///?}";
    private static final String EXAMPLE = CONDITION + ">=1.20.1 <=1.21.1" + OPEN;
    private static final Pattern BOUND = Pattern.compile("(>=|<=|=)([0-9]+(?:[.][0-9]+)+)");
    private static final String JAVA = "java";
    private static final String SOURCES = "src/main/";
    private static final Comparator<VersionRange> ORDER = Comparator
            .comparing(VersionRange::from, McVersionInfo::compare)
            .thenComparing(VersionRange::to, Comparator.nullsLast(McVersionInfo::compare));
    private final Project project;

    @Inject
    public RangeFilesTool(Project project) {
        this.project = project;
    }

    public void apply() {
        project.getPluginManager().withPlugin("java", java -> register());
    }

    private void register() {
        Property<String> minecraftVersion =
                project.getExtensions().getByType(MultiversionExtension.class).getMinecraftVersion();
        if (!minecraftVersion.isPresent()) {
            throw new GradleException("Project's Minecraft version not found: set"
                    + " multiversion.minecraftVersion above the rangeFiles{ } block.");
        }
        String version = minecraftVersion.get();
        boolean active = StonecutterInfo.isActiveVersion(project);
        File branch = StonecutterInfo.branchDirectory(project);
        if (branch != null && !StonecutterInfo.seesFilesChangeSourceDirectory()) {
            throw new GradleException("rangeFiles { } needs Stonecutter 0.10 or newer, found: "
                    + StonecutterInfo.stonecutterVersion());
        }
        File sources = new File(branch != null ? branch : project.getProjectDir(), SOURCES);

        SourceSet main = project.getExtensions().getByType(SourceSetContainer.class)
                .getByName(SourceSet.MAIN_SOURCE_SET_NAME);
        List<String> folders = foldersIn(sources);
        folders.forEach(folder -> main.getJava().srcDir(SOURCES + FOLDER + "/" + folder));
        Spec<FileTreeElement> leftOut = new LeftOut(version);

        PropertiesFile file = MultiversionSettingsPlugin.propertiesOf(project.getGradle());
        TaskProvider<Check> check = project.getTasks().register("checkRangeFiles", Check.class, task -> {
            task.setDescription("Checks the range files against Minecraft " + version);
            task.getMinecraftVersion().set(version);
            task.getSources().set(sources);
            // under Stonecutter the sources have the active version's form: its copies are code, the others comments
            task.getActiveForm().set(branch != null && active);
            task.getFolders().set(folders);
            if (file != null) {
                task.getBuildVersions().set(file.versions());
            }
        });
        project.getTasks().named("compileJava", JavaCompile.class, task -> {
            task.exclude(leftOut);
            task.dependsOn(check);
        });
        project.getTasks().matching(task -> task.getName().equals("sourcesJar"))
                .configureEach(task -> ((AbstractCopyTask) task).exclude(leftOut));
        project.getTasks().register("rangeFiles", Listing.class, task -> {
            task.setGroup("help");
            task.setDescription("Lists the range files Minecraft " + version + " compiles");
            task.getMinecraftVersion().set(version);
            task.getSources().set(sources);
        });
    }


    /**
     * The copies outside a version: commented out under Stonecutter, and left out of the compile and the sources jar
     * anywhere, where two copies of a class would collide
     */
    private record LeftOut(String version) implements Spec<FileTreeElement> {
        @Override
        public boolean isSatisfiedBy(FileTreeElement element) {
            if (element.isDirectory() || !element.getName().endsWith(".java")) {
                return false;
            }
            VersionRange range = rangeOf(element.getFile().toPath());
            return range != null && !range.contains(version);
        }
    }


    static @Nullable VersionRange rangeOf(Path file) {
        String first;
        try (BufferedReader reader = Files.newBufferedReader(file)) {
            first = reader.readLine();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        try {
            return first == null ? null : rangeIn(first);
        } catch (GradleException e) {
            throw new GradleException(file + ": " + e.getMessage());
        }
    }

    /**
     * The range of a Stonecutter condition, when it is one: {@code >=A <=B}, {@code >=A} or {@code =A}
     */
    static @Nullable VersionRange rangeIn(String line) {
        String text = line.strip();
        if (!text.startsWith(CONDITION) || !text.endsWith("{")) {
            return null;
        }
        String from = null;
        String to = null;
        for (String bound : text.substring(CONDITION.length(), text.length() - 1).trim().split("\\s+")) {
            Matcher matcher = BOUND.matcher(bound);
            if (!matcher.matches()) {
                return null;
            }
            String version = matcher.group(2);
            switch (matcher.group(1)) {
                case ">=" -> {
                    if (from != null) {
                        return null;
                    }
                    from = version;
                }
                case "<=" -> {
                    if (to != null) {
                        return null;
                    }
                    to = version;
                }
                default -> {
                    if (from != null || to != null) {
                        return null;
                    }
                    from = version;
                    to = version;
                }
            }
        }
        if (from == null) {
            return null;
        }
        return VersionRange.parse(to == null ? from + "+" : from.equals(to) ? from : from + "-" + to);
    }


    static List<String> foldersIn(File sources) {
        File[] folders = new File(sources, FOLDER).listFiles(File::isDirectory);
        return folders == null ? List.of() : Stream.of(folders).map(File::getName).sorted().toList();
    }


    static List<Copy> copiesIn(File sources) {
        List<Copy> copies = new ArrayList<>();
        collect(copies, JAVA, new File(sources, JAVA).toPath(), false);
        for (String folder : foldersIn(sources)) {
            collect(copies, FOLDER + "/" + folder, new File(sources, FOLDER + "/" + folder).toPath(), true);
        }
        copies.sort(Comparator.comparing(Copy::path).thenComparing(Copy::range, ORDER));
        return copies;
    }

    private static void collect(List<Copy> copies, String name, Path folder, boolean onlyCopies) {
        if (!Files.isDirectory(folder)) {
            return;
        }
        try (Stream<Path> files = Files.walk(folder)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).sorted().toList()) {
                VersionRange range = rangeOf(file);
                if (range == null && onlyCopies) {
                    throw new GradleException(file + ": a file of " + FOLDER + " is a copy, and starts with its range"
                            + " as in " + EXAMPLE);
                }
                if (range != null) {
                    copies.add(new Copy(name, folder.relativize(file).toString().replace(File.separatorChar, '/'),
                            range, isCommented(file)));
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Whether Stonecutter has commented a copy out: its last line then ends the comment and the block in one. The
     * block has to reach from the first line to the last, or the copy would have code outside its range
     */
    static boolean isCommented(Path file) throws IOException {
        List<String> lines = Files.readAllLines(file).stream().map(String::strip).filter(line -> !line.isEmpty())
                .toList();
        int depth = 0;
        for (int i = 0; i < lines.size(); i++) {
            int at = lines.get(i).indexOf("//?");
            if (at < 0) {
                continue;
            }
            String marker = lines.get(i).substring(at + 3).strip();
            if (marker.startsWith("}")) {
                depth--;
                if (depth == 0 && (marker.endsWith("{") || i < lines.size() - 1)) {
                    throw new GradleException(file + ": a copy is one Stonecutter block, from its range on the first"
                            + " line to " + CLOSE + " on the last, without an else.");
                }
            }
            if (marker.endsWith("{")) {
                depth++;
            }
        }
        String last = lines.get(lines.size() - 1);
        if (depth != 0 || !(last.equals(CLOSE) || last.equals(CLOSE_COMMENTED))) {
            throw new GradleException(file + ": a copy ends with " + CLOSE + ", the line that closes its range.");
        }
        return last.equals(CLOSE_COMMENTED);
    }


    static List<String> problems(List<Copy> copies, String version, @Nullable List<String> build) {
        List<String> problems = new ArrayList<>();
        Map<String, Copy> compiled = new LinkedHashMap<>();
        for (Copy copy : copies) {
            for (String bound : copy.range().bounds()) {
                if (build != null && !build.contains(bound)) {
                    problems.add(copy + ": the build has no Minecraft " + bound + ". Its versions are "
                            + String.join(", ", build) + ".");
                }
            }
            Copy other = copy.range().contains(version) ? compiled.put(copy.path(), copy) : null;
            if (other != null) {
                problems.add("Minecraft " + version + " would compile two copies: " + other + " and " + copy + ".");
            }
        }
        return problems;
    }

    /**
     * The copies not in the active version's form: its own commented out, or another's not
     */
    static List<String> wrongForms(List<Copy> copies, String version) {
        List<String> problems = new ArrayList<>();
        for (Copy copy : copies) {
            if (copy.commented() == copy.range().contains(version)) {
                problems.add(copy + (copy.commented() ? " is for Minecraft " + version + " but commented out."
                        : " is outside Minecraft " + version + " but not commented out."));
            }
        }
        return problems;
    }


    static List<String> lateFolders(List<Copy> copies, List<String> known) {
        return copies.stream().map(Copy::folder)
                .filter(folder -> folder.startsWith(FOLDER + "/")
                        && !known.contains(folder.substring(FOLDER.length() + 1)))
                .distinct()
                .map(folder -> folder + " appeared after the build set up its source directories, so its copies"
                        + " would be left out. Run the build again.")
                .toList();
    }

    static String describe(List<Copy> copies, String version) {
        List<Copy> compiled = copies.stream().filter(copy -> copy.range().contains(version)).toList();
        StringBuilder text = new StringBuilder("Minecraft " + version + " compiles " + compiled.size() + " of the "
                + copies.size() + " range files:");
        compiled.forEach(copy -> text.append("\n  ").append(copy));
        return text.toString();
    }


    record Copy(String folder, String path, VersionRange range, boolean commented) {
        @Override
        public String toString() {
            return folder + "/" + path + " (" + range + ")";
        }
    }

    public abstract static class RangeTask extends DefaultTask {
        @Internal
        public abstract Property<@NotNull String> getMinecraftVersion();


        @Internal
        public abstract Property<@NotNull File> getSources();
    }


    @DisableCachingByDefault(because = "Only reads the source files")
    public abstract static class Check extends RangeTask {
        /**
         * Whether the sources should have this version's form: under Stonecutter, in the active version's project
         */
        @Internal
        public abstract Property<@NotNull Boolean> getActiveForm();


        @Internal
        public abstract ListProperty<@NotNull String> getBuildVersions();


        @Internal
        public abstract ListProperty<@NotNull String> getFolders();

        @TaskAction
        public void check() {
            List<String> build = getBuildVersions().get();
            String version = getMinecraftVersion().get();
            List<Copy> copies = copiesIn(getSources().get());
            List<String> problems = problems(copies, version, build.isEmpty() ? null : build);
            problems.addAll(lateFolders(copies, getFolders().get()));
            List<String> forms = getActiveForm().get() ? wrongForms(copies, version) : List.of();
            problems.addAll(forms);
            if (!problems.isEmpty()) {
                throw new GradleException("Range files:\n  " + String.join("\n  ", problems)
                        + (forms.isEmpty() ? "" : "\nRun gradlew \"Refresh active project\" to give them the form of"
                        + " Minecraft " + version + "."));
            }
        }
    }


    @DisableCachingByDefault(because = "Only prints")
    public abstract static class Listing extends RangeTask {
        @TaskAction
        public void list() {
            getLogger().lifecycle(describe(copiesIn(getSources().get()), getMinecraftVersion().get()));
        }
    }
}
