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
import org.gradle.api.file.SourceDirectorySet;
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
import java.util.stream.Stream;


public abstract class RangeFilesTool {
    public static final String HEADER = "// #!MC-VERSION::";

    public static final String FOLDER = "multiversion";
    private static final String JAVA = "java";
    private static final String SOURCES = "src/main/";
    private static final String PARKED = "parkedRangeFiles";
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
        Spec<FileTreeElement> leftOut = new LeftOut(version);

        List<String> parking = parkingFolders(sources);
        SourceDirectorySet parked = active ? uncompiledDirectoriesOf(main) : main.getJava();
        parking.forEach(folder -> parked.srcDir(SOURCES + FOLDER + "/" + folder));

        PropertiesFile file = MultiversionSettingsPlugin.propertiesOf(project.getGradle());
        String arrangePath = (project.getPath() + ":arrangeRangeFiles").replace("::", ":");
        TaskProvider<Check> check = project.getTasks().register("checkRangeFiles", Check.class, task -> {
            task.setDescription("Checks the range files against Minecraft " + version);
            task.getMinecraftVersion().set(version);
            task.getSources().set(sources);
            task.getActive().set(active);
            task.getArrangeTask().set(arrangePath);
            task.getParkingFolders().set(parking);
            if (file != null) {
                task.getBuildVersions().set(file.versions());
            }
        });
        TaskProvider<Arrange> arrange = project.getTasks().register("arrangeRangeFiles", Arrange.class, task -> {
            task.setDescription("Moves the range files of Minecraft " + version + " into java and parks the others");
            task.getMinecraftVersion().set(version);
            task.getSources().set(sources);

            task.getDestroyables().register(new File(sources, JAVA), new File(sources, FOLDER));
        });

        project.getTasks().matching(task -> task.getName().equals("stonecutterMerge"))
                .configureEach(merge -> merge.finalizedBy(arrange));

        check.configure(task -> task.mustRunAfter(arrange));
        project.getTasks().named("compileJava", JavaCompile.class, task -> {
            task.exclude(leftOut);
            task.dependsOn(check);
            task.mustRunAfter(arrange);
        });
        project.getTasks().matching(task -> task.getName().equals("sourcesJar")).configureEach(task -> {
            ((AbstractCopyTask) task).exclude(leftOut);
            task.mustRunAfter(arrange);
        });
        project.getTasks().register("rangeFiles", Listing.class, task -> {
            task.setGroup("help");
            task.setDescription("Lists the range files Minecraft " + version + " compiles");
            task.getMinecraftVersion().set(version);
            task.getSources().set(sources);
        });
    }


    private SourceDirectorySet uncompiledDirectoriesOf(SourceSet main) {
        SourceDirectorySet parked = project.getObjects().sourceDirectorySet(PARKED, "Parked range files");
        main.getExtensions().add(PARKED, parked);
        return parked;
    }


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
        if (first == null || !first.startsWith(HEADER)) {
            return null;
        }
        try {
            return VersionRange.parse(first.substring(HEADER.length()).trim());
        } catch (GradleException e) {
            throw new GradleException(file + ": " + e.getMessage());
        }
    }


    static List<String> parkingFolders(File sources) {
        File[] folders = new File(sources, FOLDER).listFiles(File::isDirectory);
        return folders == null ? List.of() : Stream.of(folders).map(File::getName).sorted().toList();
    }


    static List<Copy> copiesIn(File sources) {
        List<Copy> copies = new ArrayList<>();
        collect(copies, JAVA, new File(sources, JAVA).toPath(), false);
        for (String folder : parkingFolders(sources)) {
            collect(copies, FOLDER + "/" + folder, new File(sources, FOLDER + "/" + folder).toPath(), true);
        }
        copies.sort(Comparator.comparing(Copy::path).thenComparing(Copy::range, ORDER));
        return copies;
    }

    private static void collect(List<Copy> copies, String name, Path folder, boolean parked) {
        if (!Files.isDirectory(folder)) {
            return;
        }
        try (Stream<Path> files = Files.walk(folder)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).sorted().toList()) {
                VersionRange range = rangeOf(file);
                if (range == null && parked) {
                    throw new GradleException(file + ": a parked file starts with its range, as in " + HEADER
                            + " 1.20.1-1.21.1");
                }
                if (range != null) {
                    copies.add(new Copy(name, folder.relativize(file).toString().replace(File.separatorChar, '/'),
                            range));
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }


    static List<Move> arrangement(List<Copy> copies, String version) {
        Map<String, Copy> places = new LinkedHashMap<>();
        List<Move> moves = new ArrayList<>();
        for (Copy copy : copies) {
            String home = copy.homeFor(version);
            Copy other = places.put(home + "/" + copy.path(), copy);
            if (other != null) {
                throw new GradleException(other + " and " + copy + " would both be " + home + "/" + copy.path()
                        + (home.equals(JAVA) ? ": Minecraft " + version + " is inside both ranges."
                        : ": both ranges start at " + copy.range().from() + "."));
            }
            if (!copy.folder().equals(home)) {
                moves.add(new Move(copy.path(), copy.folder(), home));
            }
        }
        moves.sort(Comparator.comparing(move -> !move.from().equals(JAVA)));
        return moves;
    }


    static List<String> problems(List<Copy> copies, String version, boolean active, @Nullable List<String> build) {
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
        if (active && problems.isEmpty()) {
            arrangement(copies, version).forEach(move -> problems.add(move.from() + "/" + move.path()
                    + " belongs in " + move.to() + " while Minecraft " + version + " is active."));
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


    record Copy(String folder, String path, VersionRange range) {
        String homeFor(String version) {
            return range.contains(version) ? JAVA : FOLDER + "/" + range.from();
        }

        @Override
        public String toString() {
            return folder + "/" + path + " (" + range + ")";
        }
    }

    record Move(String path, String from, String to) { }

    public abstract static class RangeTask extends DefaultTask {
        @Internal
        public abstract Property<@NotNull String> getMinecraftVersion();


        @Internal
        public abstract Property<@NotNull File> getSources();
    }


    @DisableCachingByDefault(because = "Only reads the first line of the source files")
    public abstract static class Check extends RangeTask {
        @Internal
        public abstract Property<@NotNull Boolean> getActive();

        @Internal
        public abstract Property<@NotNull String> getArrangeTask();


        @Internal
        public abstract ListProperty<@NotNull String> getBuildVersions();


        @Internal
        public abstract ListProperty<@NotNull String> getParkingFolders();

        @TaskAction
        public void check() {
            List<String> build = getBuildVersions().get();
            List<Copy> copies = copiesIn(getSources().get());
            List<String> problems = problems(copies, getMinecraftVersion().get(), getActive().get(),
                    build.isEmpty() ? null : build);
            if (!getActive().get()) {
                problems.addAll(lateFolders(copies, getParkingFolders().get()));
            }
            if (!problems.isEmpty()) {
                boolean misplaced = problems.stream().anyMatch(problem -> problem.contains(" belongs in "));
                throw new GradleException("Range files:\n  " + String.join("\n  ", problems)
                        + (misplaced ? "\nRun gradlew " + getArrangeTask().get() + " to move them." : ""));
            }
        }
    }


    @DisableCachingByDefault(because = "Moves source files")
    public abstract static class Arrange extends RangeTask {
        @TaskAction
        public void arrange() throws IOException {
            Path sources = getSources().get().toPath();
            for (Move move : arrangement(copiesIn(sources.toFile()), getMinecraftVersion().get())) {
                Path from = sources.resolve(move.from()).resolve(move.path());
                Path to = sources.resolve(move.to()).resolve(move.path());
                if (Files.exists(to)) {
                    throw new GradleException(move.to() + "/" + move.path() + " exists already: " + move.from() + "/"
                            + move.path() + " can't move there.");
                }
                Files.createDirectories(to.getParent());
                Files.move(from, to);

                for (Path folder = from.getParent(); !folder.equals(sources.resolve(JAVA)) && isEmpty(folder);
                     folder = folder.getParent()) {
                    Files.delete(folder);
                }
                getLogger().lifecycle("range files: " + move.from() + "/" + move.path() + " -> " + move.to());
            }
        }

        private static boolean isEmpty(Path folder) throws IOException {
            try (Stream<Path> files = Files.list(folder)) {
                return files.findAny().isEmpty();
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
